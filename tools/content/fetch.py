#!/usr/bin/env python3
"""Downloads the published Quran texts into content/ exactly as their publishers serve them.

Nothing here edits a text. content/manifest.json records each file's publisher, version, date
and SHA-256; build.py refuses to run when a file no longer matches it.

    python3 tools/content/fetch.py          # download everything, rewrite the manifest
    python3 tools/content/fetch.py --topics # only refresh HadeethEnc's category lists
    python3 tools/content/fetch.py --check  # say whether a newer version is out (exit 1 if so)

HadeethEnc's texts are not downloaded here: its page says that downloading its files accepts its terms,
so a person does that. See content/README.md.
"""
import hashlib, json, pathlib, re, sys, time, urllib.error, urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
CONTENT = ROOT / "content"
MANIFEST = CONTENT / "manifest.json"
AGENT = {"User-Agent": "content-import/1.0", "Accept": "*/*"}

QURANENC = [
    {"key": "bengali_rwwad", "language": "bn", "publisher": "Rowwad Translation Center"},
    {"key": "english_saheeh", "language": "en", "publisher": "Noor International Center"},
]
QURANCLOUD = "https://api.alquran.cloud/v1"


def get(url: str, tries: int = 4) -> bytes:
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=90) as r:
                return r.read()
        except Exception as e:
            print(f"  {url}: {e}", file=sys.stderr)
            if isinstance(e, urllib.error.HTTPError):
                print(f"  {dict(e.headers)}\n  {e.read(600)!r}", file=sys.stderr)
            if i == tries - 1:
                raise
            time.sleep(3 * (i + 1))


def fingerprint(path: pathlib.Path) -> tuple[int, str]:
    """Size and SHA-256 of a file, or of a folder's files read in name order."""
    parts = sorted(path.iterdir()) if path.is_dir() else [path]
    raw = b"".join(p.read_bytes() for p in parts)
    return len(raw), hashlib.sha256(raw).hexdigest()


def save(path: str, raw: bytes, **about) -> dict:
    target = CONTENT / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(raw)
    print(f"{path}: {len(raw):,} bytes, version {about.get('version')}")
    return {"file": path, "bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(), **about}


def quranenc(key: str) -> dict:
    """Version and date of a translation, from QuranEnc's own list."""
    data = json.loads(get("https://quranenc.com/api/v1/translations/list"))
    return next(t for t in data["translations"] if t["key"] == key)


def topics():
    """HadeethEnc's whole category tree and which hadith ids it files where. Numbers and names only."""
    api = "https://hadeethenc.com/api/v1"
    tree = {l: {int(c["id"]): c for c in json.loads(get(f"{api}/categories/list/?language={l}"))} for l in ("en", "bn")}
    out = []
    for c, about in sorted(tree["en"].items()):
        ids = set()
        for lang in ("en", "bn"):
            if int(tree[lang].get(c, {}).get("hadeeths_count") or 0) == 0:
                continue
            page = 1
            while True:
                r = json.loads(get(f"{api}/hadeeths/list/?language={lang}&category_id={c}&page={page}&per_page=500"))
                ids |= {int(h["id"]) for h in r["data"]}
                if page >= int(r["meta"]["last_page"]):
                    break
                page += 1
            time.sleep(0.2)
        if not ids:
            continue
        # A category the site has no Bangla name for yet comes back under its English one, or empty.
        bn = tree["bn"].get(c, {}).get("title", "").strip()
        out.append({"id": c, "parent": int(about["parent_id"]) if about["parent_id"] else None, "en": about["title"].strip(), "bn": bn if bn != about["title"].strip() else "", "hadiths": sorted(ids)})
        print(f"category {c} {about['title']}: {len(ids)}")
    target = CONTENT / "hadeethenc/categories.json"
    target.parent.mkdir(parents=True, exist_ok=True)
    # One category a line, so a later refresh shows what moved.
    rows = ",\n".join(json.dumps(c, ensure_ascii=False) for c in out)
    target.write_text(f'{{"source": "HadeethEnc.com", "read": "{time.strftime("%Y-%m-%d")}", "categories": [\n{rows}\n]}}\n')


def fetch():
    old = json.loads(MANIFEST.read_text()) if MANIFEST.exists() else {}
    files = [f for f in old.get("files", []) if f["source"] not in ("QuranEnc.com", "Al Quran Cloud")]
    for t in QURANENC:
        about = quranenc(t["key"])
        have = next((f for f in old.get("files", []) if f.get("key") == t["key"]), None)
        if have and have["version"] == str(about["version"]) and (CONTENT / have["file"]).is_dir() and fingerprint(CONTENT / have["file"])[1] == have["sha256"]:
            print(f"{t['key']}: {have['version']} is the newest")
            files.append(have)
            continue
        # One file per surah, each the API's answer byte for byte.
        folder = CONTENT / "quranenc" / t["key"]
        folder.mkdir(parents=True, exist_ok=True)
        url = f"https://quranenc.com/api/v1/translation/sura/{t['key']}/"
        for surah in range(1, 115):
            (folder / f"{surah:03}.json").write_bytes(get(url + str(surah)))
            time.sleep(0.3)
        if str(quranenc(t["key"])["version"]) != str(about["version"]):
            sys.exit(f"{t['key']} changed during the download; run again")
        path = f"quranenc/{t['key']}"
        size, digest = fingerprint(CONTENT / path)
        updated = time.strftime("%Y-%m-%d", time.gmtime(int(about["last_update"])))
        files.append({"file": path, "bytes": size, "sha256": digest, "source": "QuranEnc.com", "url": url, **t, "version": str(about["version"]), "updated": updated})
        print(f"{path}: {size:,} bytes, version {about['version']}")
    # The same Arabic edition the reader has always shown; its text is the Tanzil Project's.
    for name, url in (("arabic.json", f"{QURANCLOUD}/quran/ar.alafasy"), ("surahs.json", f"{QURANCLOUD}/surah")):
        have = next((f for f in old.get("files", []) if f["file"] == f"alqurancloud/{name}"), None)
        if have and (CONTENT / have["file"]).exists() and fingerprint(CONTENT / have["file"])[1] == have["sha256"]:
            files.append(have)
            continue
        files.append(save(f"alqurancloud/{name}", get(url), source="Al Quran Cloud", url=url, publisher="Tanzil Project", version=None, updated=None))
    MANIFEST.write_text(json.dumps({"files": files}, ensure_ascii=False, indent=1) + "\n")


def check() -> int:
    stale = 0
    for f in json.loads(MANIFEST.read_text())["files"]:
        if f["source"] == "QuranEnc.com":
            now = str(quranenc(f["key"])["version"])
            same = now == f["version"]
            print(f"{f['key']}: bundled {f['version']}, newest {now}")
            if not same:
                print(f"::warning::{f['publisher']} has version {now}; the app bundles {f['version']}")
                stale = 1
    for p in (CONTENT / "hadeethenc").glob("*.xlsx"):
        lang, version = re.search(r"_(bn|en)-v([\d.]+)\.xlsx$", p.name).groups()
        page = get(f"https://hadeethenc.com/en/check/{lang}/v{version}").decode("utf-8", "replace")
        newer = re.search(r"new version \(v([\d.]+)\)", page)
        print(f"HadeethEnc {lang}: bundled {version}, " + (f"newest {newer[1]}" if newer else "still the newest"))
        if newer:
            print(f"::warning::HadeethEnc {lang} has version {newer[1]}; the app bundles {version}")
            stale = 1
    return stale


if __name__ == "__main__":
    if "--check" in sys.argv:
        sys.exit(check())
    if "--topics" not in sys.argv:
        fetch()
    # Reading the whole tree takes some nine hundred requests, so a build only does it once a month.
    tree = CONTENT / "hadeethenc/categories.json"
    read = json.loads(tree.read_text())["read"] if tree.exists() else "1970-01-01"
    if "--topics" in sys.argv or time.time() - time.mktime(time.strptime(read, "%Y-%m-%d")) > 30 * 86400:
        topics()
