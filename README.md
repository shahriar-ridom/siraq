<p align="center">
  <img src="docs/mark.png" width="120" alt="Siraq logo">
</p>

<h1 align="center">Siraq</h1>

<p align="center">
  A gentle companion for every wakt.<br>
  Prayer reminders, a quiet record of your salah, and squads to pray together with friends and family.
</p>

<p align="center">
  <a href="https://github.com/shahriar-ridom/siraq/releases/latest"><b>Download for Android</b></a> ·
  <a href="https://shahriar-ridom.github.io/siraq/">Website</a> ·
  <a href="https://shahriar-ridom.github.io/siraq/privacy/">Privacy</a> ·
  <a href="https://shahriar-ridom.github.io/siraq/terms/">Terms</a>
</p>

---

Siraq is a native Android app built with Kotlin and Jetpack Compose (Material 3 Expressive). It works out prayer times on the phone, reminds you when each wakt begins and before it ends, and keeps a private record of your prayers and good deeds. Everything works offline; an optional backend keeps your history safe across phones and powers squads. The app is in English and Bangla, and has no ads, analytics or tracking.

## Contents

- [Features](#features)
- [Install](#install)
- [Build from source](#build-from-source)
- [Configuration](#configuration)
- [Backend (Supabase)](#backend-supabase)
- [Google sign-in](#google-sign-in)
- [Releasing](#releasing)
- [Project structure](#project-structure)
- [How it works](#how-it-works)
- [Testing](#testing)
- [Privacy and security](#privacy-and-security)
- [License](#license)

## Features

**Today**
- A sun dial: the sun moves along its arc from sunrise to Maghrib and tonight's moon through the night, placed by the prayer times of your location, with the current wakt and a live countdown inside.
- The day's five prayers as a list, with one-tap logging: *On time* (+150 Hasanah) or *Prayed* (+100). Any of them can be logged late.
- Day card: special days (Ramadan, Ayyam al-Bid, the Day of Arafah and more), sunnah fasts, and a small sunnah to practise today.

**Reminders**
- A notification when each wakt begins and a nudge before it ends, with a live "time left" notification while a wakt is open.
- Exact alarms, rescheduled after reboot, time change and location change.
- **Night watch**: after Isha the app reminds you to sleep in time for Fajr, gradually turns red as the night gets late, and invites you to Tahajjud in the last third of the night.
- **Jumu'ah**: Friday reminders, a Friday card on Today, and the sunnahs of the day.
- A home-screen widget with the current and next wakt and your prayer heatmap.

**Hasanah and rank**
- Prayers and good deeds earn Hasanah. Logging all five fard prayers multiplies the day's deeds by 1.5×.
- Six ranks, from Salik to Muttaqi; seasons follow the lunar months.
- Streaks for fard prayers and for daily ibadah.

**Journey**
- Progress: your streaks and a year of salah as a heatmap, one square a day, with the details of each day.
- Daily quests beyond the fard: sunnah rawatib, Tahajjud/Witr, Quran pages, morning and evening adhkar, sadaqah, voluntary fasts and custom deeds, each with a daily cap.

**Squads**
- Private groups of up to 15 friends or family, joined with an invite code.
- See each other's week, work on a shared goal, and send a gentle reminder before a wakt ends.

**Quran**
- Every surah with translation (English or Bangla) and the translator's notes, all inside the app, so reading needs no connection.
- Recitation by Mishary Alafasy, streamed or downloaded.
- Background playback with media controls; download single surahs or all of them for offline use.

**Hadith**
- A card on Today with a few hadiths each day, picked by the date (Friday, Ramadan, fasting days…) and by what you logged this week. Swipe or use the arrows for another. The choice is made on the phone.
- Beside the Quran: common topics, all of the publisher's own topics, and a search that works offline, knows everyday words (sabr, ধৈর্য and patience find the same hadiths) and forgives misspellings. Every hadith comes with its grade, reference and explanation.
- An optional daily notification.
- How the texts are kept and updated: [content/README.md](content/README.md).

**Dhikr**
- A tasbih counter with haptic feedback, the adhkar after salah and before sleep, and a library of duas.

**Everything else**
- First-run setup: sign in with Google or continue without an account, grant permissions, and choose preferences.
- A guided spotlight tour of the app, replayable from Settings.
- Calculation methods: Islamic Foundation Bangladesh, Karachi (UIS) and Muslim World League; Hanafi or Shafi'i Asr; adjustable Hijri date.
- The look follows the sun: light from sunrise, dark from Maghrib. Or keep it light, dark, or the same as the phone; English and Bangla, switchable in the app.
- In-app updates: new releases are downloaded, verified and installed without leaving the app.

## Install

Download `siraq-<version>.apk` from the [latest release](https://github.com/shahriar-ridom/siraq/releases/latest) and open it on your phone. Android will ask you to allow installs from your browser or file manager once.

After that, Siraq updates itself: when a new release is published, the app shows what's new and installs it in place.

Requires Android 8.0 (API 26) or newer.

## Build from source

### Requirements

| Tool | Version |
|---|---|
| JDK | 17 or newer (the project targets JVM 17) |
| Android SDK | compileSdk and targetSdk 36, minSdk 26 |
| Gradle | 8.14.3, via the wrapper |
| Android Gradle Plugin | 8.13.0 |
| Kotlin | 2.2.20 |

### Build and install

```sh
git clone https://github.com/shahriar-ridom/siraq.git
cd siraq
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Without any configuration the app runs fully offline: prayer times, reminders, the record, Quran and dhikr all work, and the Squads tab explains what is missing.

### Build variants

| Variant | Command | Use |
|---|---|---|
| `debug` | `./gradlew :app:assembleDebug` | Day-to-day development. Debuggable and slow; don't judge performance on it. |
| `debug` sandbox | `./gradlew :app:assembleDebug -Psandbox` | Installs as `app.wakt.sandbox` next to the real app, with its own data and server account. Use it to test sign-in, restore and updates safely. |
| `preview` | `./gradlew :app:assemblePreview` | Release speed (R8, baseline profile) signed with the debug key. Use it to judge smoothness. |
| `release` | `./gradlew :app:assembleRelease -PappVersion=1.2.0` | What users get. Signed with the release key; the only variant that checks for updates. |

The version comes from `-PappVersion`: `1.2.3` becomes versionName `1.2.3` and versionCode `10203`, so every release installs over the previous one. Minor and patch numbers must stay below 100.

## Configuration

Build settings are read from, in order: environment variables, a `.env` file in the repository root, then `local.properties`. Copy the template to start:

```sh
cp .env.example .env
```

| Variable | Needed for | Notes |
|---|---|---|
| `SUPABASE_URL` | Sync, squads, sign-in | `https://<project-ref>.supabase.co` |
| `SUPABASE_PUBLISHABLE_KEY` | Sync, squads, sign-in | The `sb_publishable_…` key. The legacy anon key still works as a fallback. |
| `GOOGLE_WEB_CLIENT_ID` | Google sign-in | The **Web application** OAuth client ID, not an Android one. |
| `SIRAQ_KEYSTORE_FILE` | Release builds | Path to the release keystore (keep it outside the repository). |
| `SIRAQ_KEYSTORE_PASSWORD`, `SIRAQ_KEY_ALIAS`, `SIRAQ_KEY_PASSWORD` | Release builds | Without them, `assembleRelease` produces an unsigned APK. |
| `UPDATE_URL` | Testing updates | Overrides where the app looks for `update.json`. Setting it also enables update checks in debug builds. |

> [!CAUTION]
> Everything in this configuration except the keystore passwords is compiled into the APK, and anyone can read it from there. **Never** put the Supabase secret key (`sb_secret_…`) or the legacy `service_role` key in it: they bypass all row-level security. The build refuses to compile if it finds one.

`.env`, `.env.*` and `local.properties` are git-ignored. Never commit them, the keystore, or its passwords.

## Backend (Supabase)

Siraq uses [Supabase](https://supabase.com) for an optional backend: Postgres with row-level security, and Supabase Auth.

- On first launch the app creates an **anonymous account**; no email or phone number is asked for.
- **Signing in with Google** links that same account, so nothing is lost.
- The server keeps: the display name, each day's prayer status and deeds, Hasanah totals and streaks, squads, memberships and nudges. Location never leaves the phone.

### Set up a hosted project

1. Create a project at [supabase.com](https://supabase.com).
2. In the **SQL Editor**, run the migrations in `supabase/migrations/` in order.
3. In **Authentication → Sign In / Providers**: turn on **Allow anonymous sign-ins** and **Allow manual linking**.
4. In **Project Settings → API Keys**: copy the project URL and the **publishable** key into `.env`.
5. In **Authentication → Rate Limits**: raise the limits for anonymous sign-ins, sign-ins and token refreshes. The defaults are per IP address and low, and many phones on a mobile network share one IP.

### Run it locally

The Supabase CLI can run the same backend in Docker:

```sh
npx supabase start
adb reverse tcp:54321 tcp:54321   # let the phone reach it; repeat after reconnecting
```

Point `local.properties` (or `.env`) at `http://127.0.0.1:54321` with the local publishable key from `npx supabase status`. Debug builds allow plain HTTP to `127.0.0.1` only.

More detail: [`supabase/README.md`](supabase/README.md).

## Google sign-in

Sign-in uses Android Credential Manager with a nonce, and links the Google identity to the existing anonymous account (`linkIdentityWithIdToken`). If that Google account already belongs to another Siraq account, the app signs into it instead and merges the phone's history into it.

Setup in [Google Cloud Console](https://console.cloud.google.com):

1. **OAuth clients**, all in one project:
   - A **Web application** client. Its ID goes in `.env` (`GOOGLE_WEB_CLIENT_ID`) and in Supabase; its secret goes only in Supabase.
   - An **Android** client for each signing key that ships: package `app.wakt` with the SHA-1 of the release key, plus one with your debug key's SHA-1 for development (`app.wakt.sandbox` too, if you use the sandbox build).
   - Get a key's SHA-1 with `keytool -list -v -keystore <file>`.
2. **Supabase → Authentication → Providers → Google**: enable it with the Web client ID and secret.
3. **Consent screen (Google Auth Platform)**: only the `openid`, `email` and `profile` scopes; home page, privacy policy and terms on an authorized domain you control (this repository's GitHub Pages site); then **Publish app**. Until it is published, only listed test users can sign in.

## Releasing

Releases are built and published by GitHub Actions ([`.github/workflows/release.yml`](.github/workflows/release.yml)).

1. Commit and push to `main`.
2. On GitHub, **Releases → Draft a new release**, create a tag like `v1.2.0`, and write the notes. The notes become the "What's new" text inside the app.
3. **Publish release.**

The workflow then:
1. checks the tag looks like `vMAJOR.MINOR.PATCH`;
2. builds the signed release APK with that version;
3. verifies the signature;
4. attaches `siraq-<version>.apk` and `update.json` to the release.

Pre-releases and drafts are not offered to users.

**Repository secrets** (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `SIRAQ_KEYSTORE_BASE64` | `base64 -w0 <keystore.jks>` |
| `SIRAQ_KEYSTORE_PASSWORD`, `SIRAQ_KEY_ALIAS`, `SIRAQ_KEY_PASSWORD` | as in `.env` |
| `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, `GOOGLE_WEB_CLIENT_ID` | as in `.env` |

> [!WARNING]
> Every update must be signed with the same key as the installed app, or Android refuses to install it. **Back up the keystore and its passwords.** If they are lost, nobody who installed Siraq can update it again.

### How in-app updates work

1. The app reads `https://github.com/shahriar-ridom/siraq/releases/latest/download/update.json`:
   - when it opens, at most every 6 hours;
   - or whenever the user taps **Settings → Help → Check for updates**.
   
   This is a plain file download, not the GitHub API, which allows only 60 requests an hour per IP address.
2. If `versionCode` is newer than the installed one, a dialog shows the release notes. **Later** hides that version for a day.
3. **Update** downloads the APK into the app's cache with progress, and checks its SHA-256 against `update.json`.
4. The app installs it with Android's `PackageInstaller`. The first time, Android asks the user to allow installs from Siraq; after that, only its one-tap confirmation remains.
5. After the update, a notification offers to reopen the app.

**To test the whole flow locally:**
1. Serve an `update.json` and an APK on `127.0.0.1:8765`, then run `adb reverse tcp:8765 tcp:8765`.
2. Install the sandbox build: `UPDATE_URL=http://127.0.0.1:8765/update.json ./gradlew :app:assembleDebug -Psandbox -PappVersion=0.1.0`.
3. Serve a build made with a higher `-PappVersion`.

## Project structure

```
app/src/main/java/app/wakt/
├── core/
│   ├── designsystem/   Theme, colours (incl. the night tint), type, shapes, motion
│   └── i18n/           Locale-aware strings outside composition
├── domain/             Pure Kotlin, unit-tested
│   ├── engine/         XP, ranks, streaks, lunar seasons, heatmap levels
│   ├── prayer/         Prayer time calculation and reminder planning
│   ├── night/          Night watch phases
│   ├── friday/         Jumu'ah phases
│   ├── day/            Special days and the sunnah of the day
│   └── model/          Prayers, deeds, ranks, settings
├── data/
│   ├── local/          Room database (daily logs, deeds, stats, squads, outbox)
│   ├── preferences/    DataStore settings
│   ├── repository/     IbadahRepository: logging, totals, history merge
│   ├── remote/         Supabase client, account (Google sign-in), sync
│   ├── location/       Approximate location and city name
│   ├── quran/          Quran text, translations, downloads
│   ├── dhikr/          Tasbih and duas
│   └── update/         GitHub release check, download, install
├── reminders/          Exact alarms, receivers, notifications
├── sync/               WorkManager sync job
├── playback/           Media3 service for Quran recitation
├── widget/             Glance home-screen widget
└── ui/                 Compose screens
    ├── home/           Today
    ├── read/           Quran and Hadith
    ├── journey/        Deeds, Progress and Squads
    ├── progress/       Streaks and the year of salah
    ├── quran/  dhikr/  settings/  squads/  deeds/
    ├── onboarding/     First-run setup
    ├── tour/           Spotlight tour
    ├── update/         Update dialog
    ├── navigation/     App scaffold, tabs, floating toolbar
    └── components/     Shared components (account card, cards, pop-ups)
supabase/               Migrations, local config
docs/                   Website (GitHub Pages): home, privacy policy, terms
content/                Published Quran and hadith texts, untouched (see content/README.md)
tools/content/          Scripts that fetch them and build the app's text files
.github/workflows/      Branch build, weekly text check and release workflows
```

## How it works

- **Offline first.**
  - Every log is written to Room immediately, and the UI reads only from the local database.
  - A WorkManager job pushes pending days to the server and pulls squad data when online.
  - Nudges to squadmates go through an outbox, so they're never lost offline.
- **Prayer times** are computed on the device with the `adhan` library, from the approximate location and the chosen method and madhab. The location is stored only on the phone.
- **Reminders** are exact alarms, planned a day ahead by `WaktEventPlanner`, rescheduled on boot, time changes and location changes.
- **Hasanah**:
  - A fard prayer earns 100, plus 50 if it's on time.
  - Each deed has its own value and daily cap, for example 20 per Quran page, up to 10 pages.
  - Completing all five fard prayers multiplies that day's deeds by 1.5×.
  - The server recomputes every day's total from the raw log, so totals can't be inflated from a modified client.
- **Ranks**, by lifetime Hasanah:

  | Rank | From |
  |---|---|
  | Salik | 0 |
  | Murabit | 1,500 |
  | Musalli | 4,500 |
  | Muhsin | 10,000 |
  | Sabiqun | 20,000 |
  | Muttaqi | 35,000 |
- **Accounts and restore.**
  - The anonymous account becomes the Google account when the user signs in, so the user id stays the same.
  - On a new phone, the user's own history is pulled once and merged: a prayer already logged on the phone is kept, and remote deeds fill in days that have none.
- **Security.**
  - Every table has row-level security: users can read and write only their own rows.
  - Squad data is visible only to squad members.
  - Squads are created and joined only through security-definer functions.

## Testing

```sh
./gradlew :app:testDebugUnitTest          # JVM unit tests (engine, planner, phases, merge, …)
./gradlew :app:connectedDebugAndroidTest  # instrumented tests on a device
```

> [!NOTE]
> `connectedDebugAndroidTest` uninstalls the app afterwards, which deletes its local data and its anonymous account. Run it on a test device, or use the sandbox build.

To try first-run setup and the tour from scratch without touching your own data:

```sh
./gradlew :app:assembleDebug -Psandbox
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm clear app.wakt.sandbox
```

## Privacy and security

- No ads, no analytics, no tracking SDKs.
- Location is used only on the device, to calculate prayer times.
- What the server keeps, and why, is described in the [privacy policy](https://shahriar-ridom.github.io/siraq/privacy/).
- Downloaded updates are checked against a SHA-256 hash before installing, and Android itself only installs an update signed with the same key.
- Questions, deletion requests and security reports: shahriarridom.info@gmail.com

## License

Siraq is free software, released under the [GNU General Public License v3.0](LICENSE).

You may use, study, share and modify it. If you distribute the app or a modified version of it, you must release your source code under the same licence and keep the copyright notices.

The licence covers Siraq's code. It does not cover the Quran, hadith and dua texts in `content/` and `app/src/main/assets/`, which keep their publishers' conditions: they may be passed on free of charge, unchanged, with the source and version named.

- Bangla translation of the Quran: Rowwad Translation Center. Source: [QuranEnc.com](https://quranenc.com)
- English translation of the Quran: Noor International Center. Source: [QuranEnc.com](https://quranenc.com)
- Arabic text: [Tanzil Project](https://tanzil.net), from [Al Quran Cloud](https://alquran.cloud), which also serves the recitation
- Hadiths, in Bangla and English: [HadeethEnc.com](https://hadeethenc.com)

Versions are in `content/manifest.json` and in the app under Settings → Sources.
