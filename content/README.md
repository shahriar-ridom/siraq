# Published texts

These are the publishers' own files, kept exactly as they were served. **Don't edit them.** If a text has a mistake, write to IslamHouse and take their next version.

| Folder | What | From |
|---|---|---|
| `quranenc/` | Bangla (Rowwad) and English (Noor International Center) translations with notes, one API answer per surah | QuranEnc.com |
| `alqurancloud/` | Arabic text and surah list | Al Quran Cloud (text by the Tanzil Project) |
| `hadeethenc/categories.json` | Which hadith numbers belong to which topic | HadeethEnc.com |
| `hadeethenc/*.xlsx` | The hadiths. **Added by hand, see below** | HadeethEnc.com |

`manifest.json` holds each Quran file's publisher, version, date and SHA-256.

## Adding or updating the hadiths

HadeethEnc's page says that downloading its files accepts its terms, so a person does this part.

1. Open <https://hadeethenc.com/en/home#downloads> and read the terms.
2. Download the **Excel** file for **Bengali** and for **English**. Keep the names they come with, like `HadeethEnc.com_bn-v1.59.0.xlsx`.
3. Put both in this folder's `hadeethenc/` on a branch, and delete older ones. On GitHub: open the folder, **Add file → Upload files**, commit.
4. The branch build turns them into the app's files and checks them.

## Commands

```sh
python3 tools/content/fetch.py          # take newer Quran translations, if any
python3 tools/content/fetch.py --check  # is every bundled text the newest version?
python3 tools/content/build.py          # rebuild the app's text files and check them
python3 tools/content/build.py --check  # check only
```

Run the `--check` of `fetch.py` before publishing a release. A workflow also runs it every Monday.
