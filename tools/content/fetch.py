#!/usr/bin/env python3
"""Downloads the published Quran texts into content/ exactly as their publishers serve them.

Nothing here edits a text. content/manifest.json records each file's publisher, version, date
and SHA-256; build.py refuses to run when a file no longer matches it.

    python3 tools/content/fetch.py          # download everything, rewrite the manifest
    python3 tools/content/fetch.py --check  # say whether a newer version is out (exit 1 if so)

HadeethEnc is not downloaded here: its page says that downloading its files accepts its terms,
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


def header(raw: bytes) -> dict:
    """The '# Key: value' block QuranEnc puts on top of every file."""
    top = raw[:4000].decode("utf-8-sig", "replace")
    found = re.search(r"\(v?(\d+(?:\.\d+)+)\)|[Vv]ersion:?\s*v?(\d+(?:\.\d+)+)", top)
    updated = re.search(r"[Uu]pdate:?\s*([0-9]{4}-[0-9]{2}-[0-9]{2})", top)
    return {"version": found and (found[1] or found[2]), "updated": updated and updated[1]}


def save(path: str, raw: bytes, **about) -> dict:
    target = CONTENT / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(raw)
    print(f"{path}: {len(raw):,} bytes, version {about.get('version')}")
    return {"file": path, "bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(), **about}


def newest(key: str):
    data = json.loads(get("https://quranenc.com/api/v1/translations/list"))
    row = next(t for t in data["translations"] if t["key"] == key)
    return str(row["version"])


def fetch():
    old = json.loads(MANIFEST.read_text()) if MANIFEST.exists() else {}
    files = [f for f in old.get("files", []) if f["source"] not in ("QuranEnc.com", "Al Quran Cloud")]
    for t in QURANENC:
        url = f"https://quranenc.com/en/home/download/csv/{t['key']}"
        raw = get(url)
        about = header(raw)
        if not about["version"]:
            about["version"] = newest(t["key"])
        files.append(save(f"quranenc/{t['key']}.csv", raw, source="QuranEnc.com", url=url, **t, **about))
    # The same Arabic edition the reader has always shown; its text is the Tanzil Project's.
    for name, url in (("arabic.json", f"{QURANCLOUD}/quran/ar.alafasy"), ("surahs.json", f"{QURANCLOUD}/surah")):
        files.append(save(f"alqurancloud/{name}", get(url), source="Al Quran Cloud", url=url, publisher="Tanzil Project", version=None, updated=None))
    MANIFEST.write_text(json.dumps({"files": files}, ensure_ascii=False, indent=1) + "\n")


def check() -> int:
    stale = 0
    for f in json.loads(MANIFEST.read_text())["files"]:
        if f["source"] == "QuranEnc.com":
            now = newest(f["key"])
            same = now == f["version"]
            print(f"{f['key']}: bundled {f['version']}, newest {now}")
            if not same:
                print(f"::warning::{f['publisher']} has version {now}; the app bundles {f['version']}")
                stale = 1
        elif f["source"] == "HadeethEnc.com":
            page = get(f"https://hadeethenc.com/en/check/{f['language']}/v{f['version']}").decode("utf-8", "replace")
            newer = re.search(r"new version \(v([\d.]+)\)", page)
            print(f"HadeethEnc {f['language']}: bundled {f['version']}, " + (f"newest {newer[1]}" if newer else "still the newest"))
            if newer:
                print(f"::warning::HadeethEnc {f['language']} has version {newer[1]}; the app bundles {f['version']}")
                stale = 1
    return stale


if __name__ == "__main__":
    sys.exit(check() if "--check" in sys.argv else fetch())
