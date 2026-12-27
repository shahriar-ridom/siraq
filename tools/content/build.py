#!/usr/bin/env python3
"""Turns the untouched files in content/ into the app's assets, without changing a letter.

    python3 tools/content/build.py          # check the sources, write the assets, check them
    python3 tools/content/build.py --check  # only check: sources against the manifest, assets
                                            # against the sources (exit 1 on any difference)
"""
import collections, hashlib, json, pathlib, re, shutil, sys, zipfile
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[2]
CONTENT = ROOT / "content"
ASSETS = ROOT / "app/src/main/assets"
MANIFEST = CONTENT / "manifest.json"
AUDIO = "https://cdn.islamic.network/quran/audio/128/ar.alafasy/{}.mp3"
#: Hadiths are split over this many files by id, so opening one doesn't read them all.
SHARDS = 64
XLSX = re.compile(r"HadeethEnc\.com_(bn|en)-v(\d+(?:\.\d+)+)\.xlsx$")


def stop(message: str):
    sys.exit(f"::error::{message}")


def read(path: pathlib.Path):
    return json.loads(path.read_text(encoding="utf-8"))


def write(path: pathlib.Path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")


def fingerprint(path: pathlib.Path) -> str:
    parts = sorted(path.iterdir()) if path.is_dir() else [path]
    return hashlib.sha256(b"".join(p.read_bytes() for p in parts)).hexdigest()


# --- Quran ---------------------------------------------------------------------------------

def quran_sources() -> dict[str, object]:
    """Asset name -> content, taken straight from the sources."""
    files = read(MANIFEST)["files"]
    for f in files:
        if fingerprint(CONTENT / f["file"]) != f["sha256"]:
            stop(f"{f['file']} doesn't match its checksum in content/manifest.json")
    out: dict[str, object] = {}
    surahs = read(CONTENT / "alqurancloud/surahs.json")["data"]
    if len(surahs) != 114 or sum(s["numberOfAyahs"] for s in surahs) != 6236:
        stop("The surah list isn't 114 surahs with 6,236 ayahs")
    out["quran/surahs.json"] = surahs
    number = 0
    for s in read(CONTENT / "alqurancloud/arabic.json")["data"]["surahs"]:
        ayahs = s["ayahs"]
        if [a["numberInSurah"] for a in ayahs] != list(range(1, surahs[s["number"] - 1]["numberOfAyahs"] + 1)):
            stop(f"Arabic surah {s['number']} has missing ayahs")
        for a in ayahs:
            number += 1
            # The app builds the recitation address from the ayah's number, so it must hold for all.
            if a["number"] != number or a["audio"] != AUDIO.format(number):
                stop(f"Unexpected recitation address for ayah {number}")
        out[f"quran/ar/{s['number']}.json"] = [a["text"] for a in ayahs]
    editions = {}
    for f in files:
        if f["source"] != "QuranEnc.com":
            continue
        editions[f["language"]] = {k: f[k] for k in ("key", "publisher", "version", "updated", "source")}
        for n in range(1, 115):
            rows = read(CONTENT / f["file"] / f"{n:03}.json")["result"]
            if [(int(r["sura"]), int(r["aya"])) for r in rows] != [(n, i + 1) for i in range(surahs[n - 1]["numberOfAyahs"])]:
                stop(f"{f['key']} surah {n} has missing ayahs")
            for r in rows:
                if not r["translation"].strip():
                    stop(f"{f['key']} {n}:{r['aya']} is empty")
                if set(re.findall(r"\[\d+\]", r["translation"])) != set(re.findall(r"^\s*(\[\d+\])", r["footnotes"] or "", re.M)):
                    stop(f"{f['key']} {n}:{r['aya']}: note numbers and notes don't match")
            out[f"quran/{f['language']}/{n}.json"] = {"text": [r["translation"] for r in rows], "notes": [r["footnotes"] or "" for r in rows]}
    if set(editions) != {"en", "bn"}:
        stop("An English and a Bangla translation are both needed")
    out["quran/editions.json"] = editions
    return out


# --- Hadith --------------------------------------------------------------------------------

COLUMNS = ["id", "title_ar", "title", "hadith_text_ar", "hadith_text", "explanation_ar", "explanation", "benefits_ar", "benefits", "grade_ar", "takhrij_ar", "grade", "takhrij", "lang", "link"]


def sheet(path: pathlib.Path) -> list[list[str]]:
    """Rows of the first sheet as text. Only what the file holds: no trimming, no fixing."""
    ns = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"
    with zipfile.ZipFile(path) as z:
        shared = ["".join(t.text or "" for t in si.iter(ns + "t")) for si in ET.fromstring(z.read("xl/sharedStrings.xml"))]
        root = ET.fromstring(z.read("xl/worksheets/sheet1.xml"))
    rows = []
    for row in root.iter(ns + "row"):
        cells: dict[int, str] = {}
        for c in row.iter(ns + "c"):
            col = 0
            for ch in re.match(r"[A-Z]+", c.get("r"))[0]:
                col = col * 26 + ord(ch) - 64
            v = c.find(ns + "v")
            if c.get("t") == "inlineStr":
                cells[col - 1] = "".join(t.text or "" for t in c.iter(ns + "t"))
            elif v is not None:
                cells[col - 1] = shared[int(v.text)] if c.get("t") == "s" else v.text or ""
        rows.append([cells.get(i, "") for i in range(max(cells, default=-1) + 1)])
    return rows


def graded(grade_ar: str) -> bool:
    """Whether the source itself calls the hadith authentic or good, and nothing in it weak."""
    return bool(re.search("صحيح|حسن", grade_ar)) and not re.search("ضعيف|موضوع|منكر|لا يصح|شاذ|باطل", grade_ar)


def hadith_files() -> dict[str, tuple[str, pathlib.Path]]:
    found: dict[str, tuple[str, pathlib.Path]] = {}
    for p in sorted((CONTENT / "hadeethenc").glob("*.xlsx")):
        m = XLSX.search(p.name)
        if not m:
            stop(f"{p.name}: keep the name it was downloaded with, like HadeethEnc.com_bn-v1.59.0.xlsx")
        if m[1] in found:
            stop(f"Two HadeethEnc files for '{m[1]}': delete the older one")
        found[m[1]] = (m[2], p)
    return found


def hadith_sources() -> dict[str, object]:
    found = hadith_files()
    if not found:
        return {}
    if set(found) != {"en", "bn"}:
        stop("Both HadeethEnc files are needed: English and Bangla")
    topics = read(CONTENT / "hadeethenc/categories.json")
    by_hadith = collections.defaultdict(list)
    for c in topics["categories"]:
        for h in c["hadiths"]:
            by_hadith[h].append(c["id"])
    out: dict[str, object] = {"hadith/topics.json": [{"id": c["id"], "parent": c.get("parent"), "en": c["en"], "bn": c["bn"]} for c in topics["categories"]]}
    editions = {}
    arabic: dict[int, dict[str, str]] = {}
    for lang, (version, path) in found.items():
        rows = sheet(path)
        info = rows[0][0] if rows else ""
        if f"v{version}" not in info:
            stop(f"{path.name}: the version block on top doesn't say v{version}")
        if [c.strip() for c in rows[1]] != COLUMNS:
            stop(f"{path.name}: unexpected columns {rows[1]}")
        updated = re.search(r"Last update: (\d{4}-\d{2}-\d{2})", info)
        # The publisher asks for its version block to stay with the text, so it ships whole.
        editions[lang] = {"version": version, "updated": updated and updated[1], "source": "HadeethEnc.com", "info": info}
        index, shards = [], collections.defaultdict(dict)
        for r in rows[2:]:
            h = dict(zip(COLUMNS, r + [""] * (len(COLUMNS) - len(r))))
            if not h["id"]:
                continue
            n = int(h["id"])
            for k in ("title", "hadith_text", "hadith_text_ar", "grade", "takhrij"):
                if not h[k].strip():
                    stop(f"{path.name}: hadith {n} has no {k}")
            index.append({"id": n, "title": h["title"], "topics": sorted(by_hadith.get(n, [])), "graded": graded(h["grade_ar"]), "length": len(h["hadith_text"])})
            shards[n % SHARDS][str(n)] = {"text": h["hadith_text"], "grade": h["grade"], "takhrij": h["takhrij"], "explanation": h["explanation"], "benefits": h["benefits"]}
            arabic.setdefault(n, {"text": h["hadith_text_ar"]})
        if len({i["id"] for i in index}) != len(index):
            stop(f"{path.name}: a hadith appears twice")
        out[f"hadith/{lang}/index.json"] = index
        for k in range(SHARDS):
            out[f"hadith/{lang}/{k}.json"] = shards[k]
    for k in range(SHARDS):
        out[f"hadith/ar/{k}.json"] = {str(n): a for n, a in sorted(arabic.items()) if n % SHARDS == k}
    out["hadith/editions.json"] = editions
    return out


def main():
    expected = quran_sources() | hadith_sources()
    if "--check" not in sys.argv:
        for folder in ("quran", "hadith"):
            shutil.rmtree(ASSETS / folder, ignore_errors=True)
        for name, value in expected.items():
            write(ASSETS / name, value)
    present = {str(p.relative_to(ASSETS)) for d in ("quran", "hadith") for p in (ASSETS / d).rglob("*") if p.is_file()}
    if present != set(expected):
        stop(f"Assets and sources differ: {sorted(present ^ set(expected))[:5]}")
    for name, value in expected.items():
        # Through JSON once, so number keys and the like compare as the app will read them.
        if read(ASSETS / name) != json.loads(json.dumps(value)):
            stop(f"{name} differs from its source")
    verses = sum(len(v["text"]) for k, v in expected.items() if re.match(r"quran/(en|bn)/", k))
    hadiths = {l: len(expected[f"hadith/{l}/index.json"]) for l in ("bn", "en") if f"hadith/{l}/index.json" in expected}
    print(f"OK: {verses:,} translated ayahs and {hadiths or 'no'} hadiths match their sources")


if __name__ == "__main__":
    main()
