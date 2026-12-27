# Wakt: project handoff

Native Android app for salah habits: wakt reminders, a GitHub-style prayer heatmap, a Hasanah (points) and rank economy, and private squads. Kotlin, Jetpack Compose, Material 3 Expressive. Offline-first, with Supabase for squads.

Package `app.wakt`, at `/mnt/storage/code/islamicapp`. This folder is not a git repository.

## Status

All four planned phases are done, plus several rounds of UI polish. Everything below has been built and checked on a real phone (Samsung SM-M356B, Android 17) unless the "Not yet verified" section says otherwise.

| Area | State |
|---|---|
| Phase 1: theme, Room, XP/rank/streak engine | Done, unit and on-device tests |
| Phase 2: prayer times, alarms, notifications, live wakt pill | Done, tested on device |
| Phase 3: Today, Squads, Deeds screens, deed sheet, settings | Done |
| Phase 4: Supabase schema + RLS, sync, squads, nudges, Glance widget | Done, tested against local Supabase |
| Brand palette, encouragement pop-ups, after-midnight pills, widget preview | Done |
| Backdrop depth, Islamic pattern, light theme + theme picker | Done |
| Languages: English and Bangla, with an in-app picker | Done |
| Night watch: phased sleep reminders, red night tint, Tahajjud prompt | Done, tested on device (Bangla, dark, last third) |
| Quran tab: reader, translation, recitation, background playback | Done, tested on device (English and Bangla) |
| Quran downloads: per surah, download all, progress notification | Done, tested on device |
| Fix: squad goal card and season label stuck in the old language | Done, tested on device |
| Dhikr tab: tasbih counter with haptics, duas library | Done, tested on device (English, dark) |
| Jumu'ah: Friday phases, reminders, Today card, Jumu'ah duas, settings | Done; eve phase, links and settings tested on device (English, dark) |
| Google sign-in (links the anonymous account), own-history restore and merge, `.env` config | Done; merge and restore tested on device against local Supabase (sandbox build). Real Google sign-in verified against the hosted project (2026-12-12) |
| Day card: occasions, sunnah of the day, day deeds earning Hasanah, Hijri adjustment | Done, tested on device (17 day previews, English/Bangla, dark/light) |

Tests: 80 JVM unit tests (`./gradlew :app:testDebugUnitTest`) and 9 instrumented tests (`IbadahRepositoryTest`). All pass.

## Build and run

- Toolchain:
  - AGP 8.13.0, Kotlin 2.2.20, KSP, Gradle 8.14.3
  - JDK 21 (jvmTarget 17)
  - compileSdk/targetSdk 36, minSdk 26
- Key libraries:
  - Compose BOM 2025.10.00, with material3 pinned to `1.5.0-alpha04` for the Expressive APIs
  - Hilt 2.57.2, Room 2.8.1 (DB version 4), DataStore, WorkManager 2.10.5
  - Glance 1.1.1, adhan2 0.0.6
  - Media3 1.8.0 (`media3-exoplayer`, `media3-session`) for Quran recitation
  - supabase-kt 3.2.6 (auth + postgrest), ktor 3.3.1
- Build and install:
  ```
  ./gradlew :app:testDebugUnitTest :app:assembleDebug
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
- `./gradlew connectedDebugAndroidTest` **uninstalls the app afterwards**. That deletes the anonymous Supabase account and its squad memberships, so avoid it on the main test phone or reinstall after.

## Local Supabase (squads backend)

- Runs in Docker via the Supabase CLI:
  ```
  npx supabase start -x studio,imgproxy,storage-api,edge-runtime,logflare,vector,supavisor,mailpit,postgres-meta,realtime
  ```
  Stop it with `npx supabase stop`. Anonymous sign-ins are enabled in `supabase/config.jsonc`.
- `local.properties` holds `supabase.url=http://127.0.0.1:54321` and `supabase.publishableKey=sb_publishable_...` (the local demo key). Never commit this file.
- The phone reaches the server through `adb reverse tcp:54321 tcp:54321`. Run it again whenever the phone reconnects.
- Debug builds allow cleartext HTTP to 127.0.0.1 only (`app/src/debug/res/xml/network_security_config.xml`).
- Schema: `supabase/migrations/20261211000000_init.sql`.
  - Tables: `profiles`, `daily_logs`, `squads`, `squad_members`, `nudges`.
  - The server recomputes XP and levels in triggers, so clients only send raw statuses and deed counts.
  - RPCs: `create_squad`, `join_squad`.
  - Squads are capped at 15 members.
  - RLS lets squadmates see only the last 7 days of each other's logs.
- RLS tests: `supabase/tests/run_local.sh`, which runs them against a throwaway postgres:17 container.
- Setup for a hosted project: `supabase/README.md`.
- Test data still on the local server:
  - the squad "Masjid Friends" (code C6DBD134), with a fake member "Rafi" driven by a script;
  - a "Smoke" squad and a user named "Friend".

## Code map (`app/src/main/java/app/wakt/`)

- `core/designsystem/theme/`: palette (`Color.kt`, `WaktPalette`), shapes, type, `WaktTheme`.
- `core/i18n/L10n.kt`: strings, times, dates and Hijri dates in the chosen app language, for code outside Compose (notifications, widget, names).
- `domain/engine/`: pure Kotlin, unit-tested.
  - `XpEngine` recomputes a whole day each time; the 1.5x multiplier applies once all 5 fard are done.
  - `RankEngine`: 6 tiers × 3 divisions: Salik 0–1,499, Murabit 1,500–4,499, Musalli 4,500–9,999, Muhsin 10,000–19,999, Sabiqun 20,000–34,999, Muttaqi 35,000+ (`RankTier`).
  - `StreakCalculator`: Fard and Ibadah streaks, with excused days freezing them.
  - `ContributionLevel`.
  - `LunarSeason`: a season is one Hijri month.
- `domain/night/NightWatch.kt`: pure, unit-tested. `NightWatchEngine.night()` builds a `Night` (Maghrib → next Fajr) with phase boundaries; `phaseAt()`, `intensityAt()` (0..1 red tint), `sleepIfAt()`.
- `data/repository/NightWatchRepository.kt`: the current night as a `NightWatchState` flow (30 s tick), plus "going to sleep", "still up", log Tahajjud.
- `reminders/NightWatchScheduler.kt`: one exact alarm per phase (`wakt://night/<PHASE>`), rolled forward by each alarm; the `ACTION_SLEEP` notification action.
- `ui/home/NightWatchCard.kt`: Today card with the draggable night track, hold-to-sleep button, Tahajjud flow and the "Sleep well" state.
- Jumu'ah (`domain/friday/`, `data/repository/JumuahRepository.kt`, `reminders/JumuahScheduler.kt`, `ui/home/JumuahCard.kt`), built like Night watch:
  - `Jumuah.kt`: pure, unit-tested. `FridayPhase` (CALM, EVE from Thursday Maghrib, MORNING from sunrise, PREPARE an hour before the khutbah, KHUTBAH from 10 min before, AFTER from khutbah + 45 min, LAST_HOUR from Maghrib − 60, back to CALM at Maghrib). `JumuahEngine.friday()` clamps the khutbah into Dhuhr (leaving 45 min before Asr) and keeps phases in order. `fridayDateFor()` picks the current or coming Friday. `FridaySunnah`: GHUSL, KAHF, EARLY, SALAWAT, DUA (ghusl and early only for someone attending).
  - `JumuahRepository`: `JumuahState` flow (30 s tick), `jumuahWindow()` (Friday's Dhuhr). Without a location it uses stand-in times.
  - `JumuahScheduler`: one exact alarm per phase (`wakt://friday/<PHASE>`), rolled week to week; skips go-early/khutbah/after reminders for non-attenders and excused mode, the after reminder once Jumu'ah is logged, and the last-hour one once the dua chip is ticked. Notification id 7 on channel `wakt_friday_v1`; actions: Read Al-Kahf / Salawat / Duas (open the app via `MainActivity.ACTION_OPEN_FRIDAY`), Ghusl done (`ACTION_FRIDAY_DONE`), Prayed Jumu'ah (the normal ON_TIME check-in on Friday's Dhuhr).
  - Jumu'ah is logged in Friday's Dhuhr slot, so XP, streaks and the server schema are unchanged. `WaktWindow.displayName` / `.arabicName` (الجمعة) rename Friday's Dhuhr in pills, hero, notifications and widget while the setting is on (`JumuahNaming`, kept in sync by `WaktApp`).
  - Links: `FridayLink` (KAHF, SALAWAT, DUAS) → `WaktNavigation` holds a pending link; `QuranScreen(openSurah = 18)`, `DhikrScreen(link)` selects the salawat tasbih or the `jumuah` dua category. Cold starts wait for `currentBackStackEntryFlow` before navigating.
  - Prefs: `jumuahEnabled`, `jumuahAttend`, `khutbahMinutes` (default 13:00, slider 11:30–2:30), and the per-Friday checklist (`jumuahDay` + `jumuahDone`).
  - Debug: Settings → Developer → "Friday: <PHASE>" posts each Friday reminder in turn.
- Day card (`domain/day/DayGuide.kt`, `ui/home/DayCard.kt`, `HomeViewModel.day`):
  - `DayGuide` is pure and unit-tested (`DayGuideTest`). `occasions(date, offset)` lists the date's `Occasion`s in priority order: Eids, Arafah, Tashriq, Ramadan (last ten separate), first ten of Dhu al-Hijjah, Ashura/Tasu'a, white days (13–15), Shawwal, Muharram, Sha'ban, sacred months (Rajab, Dhu al-Qadah), Monday, Thursday, Friday. Weekday and white-day fasts are dropped in Ramadan and on days fasting is forbidden.
  - `plan()` builds a `DayPlan` with a `main` headline. Month-long seasons (`Occasion.season`: Shawwal, Muharram, Sha'ban, sacred months) headline only on their first day; otherwise the "sunnah of the day" from `ROTATION` (11 deeds, by epoch day) leads and the season shows as "Also today" with its fast in the list. Headline days list the headline's deeds first, then the others', up to 4, topped up from the rotation to at least 3. Excused mode drops deeds with `needsPurity`. `tonight()` covers the night ahead (after Maghrib: tomorrow; before Fajr: today): Eid eves, odd last-ten nights (Laylat al-Qadr), Ramadan nights, and "fast ahead" for sunnah fasts. `comingUp()` finds the next headline occasion within 45 days.
  - Hasanah: ticking a deed logs it. Deeds that match a category log that category (fast → `VOLUNTARY_FAST`, sadaqah, adhkar, night prayer → `TAHAJJUD_WITR`); the rest log the new `DeedCategory.DAY_DEED` (code 8, 40 Hasanah, cap 4/day) with the `DayDeed` key as label, translated at display (`DeedLogEntity.displayLabel`). Unticking removes that log. Rows show the exact next Hasanah via `XpEngine.marginalXp`. `DAY_DEED` is not `manual`, so it's not in the Deeds screen or sheet.
  - Server: `supabase/migrations/20261212000000_day_deeds.sql` adds code 8 to `day_xp` (applied to the local stack).
  - Friday is dropped from the plan while Jumu'ah is enabled (its own card covers it) and after Maghrib on any Friday.
  - Debug: Settings → Developer → "Day card: <sample>" cycles 17 sample days (ordinary, Monday, Sunday night, white day, Sha'ban, Ramadan, Ramadan night, Qadr night, Eid eve, Eid al-Fitr, Shawwal, Dhu al-Hijjah, Arafah, Arafah excused, Eid al-Adha, Tashriq, Ashura) via `ui/home/DayPreview`. Ticking is off in a preview, and previews don't hide Friday. It's in memory only and clears on restart.
  - Links: `FridayLink` gained MULK (surah 67), TASBIH, ISTIGHFAR, TAHLIL, TAKBIR, QADR (the `afuwwun` dua counter), ADHKAR (morning/evening duas). `surah` links open the Quran reader.
  - Hijri adjustment: Settings → Prayer times → Hijri date, −2..+2 days (`hijriOffset`). Applies to the header, Hijri dates (`L10n.hijriOffset`, synced by `WaktApp`) and the day card. Not to `LunarSeason` ids, which squads share.
- `domain/prayer/`:
  - `PrayerTimeEngine`: adhan2 times. `salahDay()` keeps the previous day's pills on screen until Fajr.
  - `WaktEventPlanner`.
- `domain/model/`: `Prayer`, `Deed` (daily caps), `Rank`, `PrayerSettings`, and `Encouragement` (verse, hadith or dua held as string resource ids).
- `data/`:
  - Room entities and DAOs.
  - `UserPreferencesRepository` (DataStore): location, calculation method, madhab, nudge minutes, excused mode, `dynamicColor`, `themeMode`, `displayName`.
  - `IbadahRepository`, `DeedLogger`, `XpEvents` (emits `XpEvent(result, encouragement)`).
  - `remote/SquadSync` handles push and pull, nudges and friendly error messages.
- `reminders/`: `AdhanScheduler` (exact alarms), receivers, `WaktNotifier` (channels, the actions Prayed / On time / Snooze, and the live Updates pill), `PrayerCheckIn`.
- `data/quran/`: the Quran tab's data layer.
  - `QuranText`: reads the surah list, Arabic text, translations and notes from `assets/quran`. Pure (takes an opener), so `QuranTextTest` compares every ayah with `content/`. Strips the basmala from ayah 1 at display (not for surahs 1 and 9) and builds each recitation address from the ayah's number, 1 to 6236.
  - `QuranRepository`: serves that text off the main thread, saves the last reading position in DataStore, downloads recitation files, and deletes the text JSON that older versions fetched. `SurahInfo.localized()` gives Bangla names from `R.array.surah_names` / `surah_meanings`.
  - `QuranFiles`: on-disk layout of downloads: `files/quran/audio/<surah>/<ayah>.mp3`. A `.complete` marker means a surah finished downloading.
- Bundled texts (`content/`, `tools/content/`): the publishers' files stay untouched in `content/`; `build.py` turns them into assets and fails on any difference. Never edit a text by hand: report errors to the publisher and take their next version. See `content/README.md`.
- Hadith (`domain/hadith/`, `data/hadith/`, `ui/hadith/`):
  - `HadithGuide`: pure, unit-tested. Builds the day's deck of 12: one hadith for the occasion (`DayGuide.occasions`), up to three for what was logged in the last 7 days, then everyday ones from the source's "Virtues and Manners". Which hadith fits what is HadeethEnc's own category numbers. Only hadiths the source grades sahih or hasan, and short enough (450 letters) to show whole.
  - `HadithText` / `HadithRepository`: `assets/hadith`, split over 64 files by id. With no files, everything about hadith stays hidden; debug builds use `src/debug/assets/hadith_sample` (placeholder text).
  - `HadithSearch` (pure, unit-tested against the real texts): an index over title, text, lessons and topic names. `HadithWords` holds everyday synonyms in English, Bangla and borrowed Arabic; it is vocabulary only, never a judgement on what a hadith is about. Built in the background on the first search, then kept.
  - Topics: `content/hadeethenc/categories.json` is the publisher's whole tree. `tools/content/fetch.py --topics` refreshes it (some 900 requests, so builds do it once a month).
  - `HadithCard` on Today (pager plus arrow buttons), `HadithSection` (beside the Quran: search, common topics, all topics, results, reader) and `HadithScreen` (`HadithRoute(open)`: one hadith from Today or the notification).
  - `reminders/DailyHadith.kt`: optional notification about 10 AM through WorkManager (`dailyHadith`, off by default), channel `daily_hadith_v1`.
- Settings → Help → Sources lists every bundled text with its publisher and version.
  - `RecitationPlayer`: a `@Singleton` MediaController client for `RecitationService`. It exposes a `PlaybackState` flow (surah, ayah index, playing, buffering, failed) and plays local files when they exist, else streams.
  - `QuranDownloads` + `QuranDownloadWorker`: a download queue persisted in `files/quran/download_queue.txt`. One unique WorkManager job (`quran_downloads`, `APPEND_OR_REPLACE`) works through it one surah at a time, 4 ayahs in parallel, as a foreground `dataSync` job.
- `playback/RecitationService.kt`: Media3 `MediaSessionService` with ExoPlayer, speech audio focus, pause on headphone unplug, network wake lock. Media3 posts the media notification. Tapping it sends `ACTION_OPEN_QURAN`, which opens the Quran tab.
- Dhikr tab (`domain/dhikr/`, `data/dhikr/`, `ui/dhikr/`):
  - `Tasbih.kt`: pure, unit-tested. `Dhikr` presets (Arabic in code; transliteration and meaning in strings as `dhikr_tr_*` / `dhikr_meaning_*`), `TasbihRoutine` (After salah 33/33/33/+1 per Muslim 597; Before sleep 33/33/34 per Bukhari 3113), `TasbihMode` (persisted by key: `d:`, `r:`, `u:<duaId>`, `free`), and `TasbihEngine` (tap, undo, fraction, `TasbihPulse`).
  - `TasbihRepository`: count, step, rounds, target override, haptics mode, today and all-time totals in DataStore. Writes are conflated through a StateFlow, with a final flush on `onCleared` via `@ApplicationScope`.
  - `TasbihHaptics`: Vibrator effects per pulse. Prefers primitives (TICK, CLICK, QUICK_FALL), then predefined effects, then one-shots. A tick that lands while a STEP/DONE pattern plays is skipped, so the pattern isn't cancelled. Modes: every bead / milestones only / off. Needs `VIBRATE`.
  - `assets/duas/duas.json`: 64 duas in 13 categories. Each has Arabic, Latin transliteration (`tr`), Bangla pronunciation (`tr_bn`, shown in Bangla via `Dua.transliteration(language)`), `en`/`bn` meaning and title, optional note, `repeat`, `routine`, and sources as `{book, ref}`. Book names are `dua_src_*` strings; refs get Bengali digits in Bangla.
  - `DuaRepository`: loads and caches the JSON, saved duas (`dua_favorites` string set), and a diacritic-insensitive search over both languages, transliteration and Arabic.
  - `ui/dhikr/`: `DhikrScreen` (Tasbih | Duas segmented), `TasbihPane` (mode chips, dhikr card, bead ring, undo/target/vibration/reset, keeps the screen on), `DuasPane` (search, category chips and grid, saved, dua cards with copy/share/"Count n×"). The Morning & evening category shows a card that logs the Adhkar deed.
- `sync/SyncWorker.kt`: periodic sync every 15 minutes, plus an expedited sync after check-ins.
- `widget/WaktWidget.kt`: Glance widget. Shows the current wakt with check-in pills and a 14-week heatmap bitmap. Uses the brand colours unless wallpaper colours are on.
- `ui/`:
  - `home/`: `SkyPanel` with `SkyDial` and the running wakt's two buttons on top, `PrayerList`, then the night, Friday, day and hadith cards. `domain/sky/Sky.kt` works out where the sun or moon stands.
  - `progress/`: streaks, heatmap and day details, as a tab of Journey.
  - `read/`: the Quran and Hadith tabs under one icon.
  - `squads/`: rank banner, squad switcher, co-op goal, member cards with nudge, create/join sheet.
  - `quran/`: `QuranScreen` (surah list with search, Continue reading card, download controls, reader, player bar) and `QuranViewModel`.
  - `deeds/`: deeds screen and bottom sheet.
  - `settings/`.
  - `navigation/WaktNavigation.kt`: floating toolbar, FAB and backdrop.
  - `components/`:
    - `Backdrop.kt`: the page colour and the late-night glow, `rimBorder()`, `sheetElevation()`.
    - `IslamicMotifs.kt`: Arabic prayer names, eight-point star, mihrab arch, moon phase, sun-path glyph.
    - `XpCelebration.kt`: XP chip, rank-up card, encouragement card.
    - Also the heatmap, rank crest and `TitleTabs`, the headings that switch a screen's sections.
- `MainActivity` is an `AppCompatActivity` so the per-app language works back to API 26. It also handles `wakt://join/<code>` invite links.

## Design decisions

- **Hasanah and tiers:** users see "Hasanah" wherever the app used to say "XP" (`Hasanah` in English, `হাসানাহ` in Bangla). Code, Room and Supabase still say `xp` (`XpEngine`, `xp_*` string ids), on purpose, so no migration is needed. Each tier has a name (`tier_*`), an English meaning (`tier_meaning_*`, e.g. Salik = Seeker) and a one-line description (`tier_desc_*`). The Squads rank banner shows all three. Badges (`RankCrest`, drawn on a Canvas) carry one Islamic motif per tier: Salik a disc with the new crescent, Murabit the plan of a ribat (octagon with four round towers), Musalli a mihrab arch with a hanging lamp, Muhsin the Rub el Hizb, Sabiqun a 12-point shamsa with rays, Muttaqi a 16-point khatam. Each has a metal gradient, a darker rim and engraved detail; the silhouette alone separates tiers at 22dp, and engraving appears only from 36dp. Muttaqi is the Prestige tier (`RankTier.isPrestige`): gold sweep, a light centre medallion with deep-brown numeral, a ring of 16 beads and a glow. Debug: Settings → Developer → "Rank badges" shows every tier at 72/48/28/22dp (Muttaqi at 96dp). The Bangla tier names and descriptions need a native speaker's review.

- **Brand palette**, from the user:

  | Colour | Hex | Used for |
  |---|---|---|
  | Night | #182B2D | dark background |
  | Teal | #75BFC0 | primary |
  | White | #FFFFFF | |
  | Slate | #474747 | |
  | Gold | #FDD661 | XP, Ibadah streak |
  | Ember | #FF8505 | Fard streak flame |

  Light theme uses the deep variants: TealDeep #2F7F81, GoldDeep #7A5C00, EmberDeep #A24F00.
- Wallpaper (Material You) colours are off by default.
- **Theme:** `ThemeMode.SUN` is the default: light from sunrise, dark from Maghrib by the person's own prayer times (6 to 18 before a location is set). System, Light and Dark stay in Settings → Appearance, and an earlier choice is kept.
- **Staying signed in** (`data/remote/Backend.kt`): supabase-kt reports no user while a session is loading or can't be renewed, so "no user" never means "new phone". `userId()` creates an anonymous account only when nothing is stored and no Google sign-in is remembered (`googleAccount` in DataStore); otherwise it throws and the sync tries again. `AccountRepository.account` shows the stored account meanwhile, and `ended` when the server has really refused it. Until this fix a slow connection an hour after signing in replaced the Google session with a new anonymous one.
- **Moon:** `domain/sky/Moon.kt` works out the real phase (Meeus, about an hour's accuracy), so it matches the sky whatever the Hijri adjustment is.
- **Calm surfaces:** Today shows the sky, the prayers and one card at a time below them. One plain page colour, flat cards that stand out by colour, no patterns or shadows. The sky's colours (`SkyColors`) change with the hour and keep white text at 4.5:1 or better.
- **Islamic touches** are kept subtle:
  - Arabic prayer names, moon phase by Hijri day, sun-path glyphs;
  - the An-Nisa 4:103 verse at the end of Journey → Progress;
  - the mihrab arch on the empty Squads screen.
- **Encouragements:** after a prayer or deed, a card shows the XP and a sourced line for about 4.5s. Tap to dismiss. The same text goes in the check-in notification. The fifth prayer of a day gets a whole-day line.
- **Night watch:**
  - Phases: wind down (bedtime − 30 min), bedtime, late (+60 min), last third of the night (Maghrib→Fajr split in three), back to calm at Fajr. Bedtime defaults to 10:30 PM; Settings → Night watch has the switch and an 8 PM–2 AM slider. Later boundaries are clamped so phases stay in order.
  - The whole colour scheme lerps teal → ember red by `intensityAt()` (`ColorScheme.nightTinted`, `NightPalette`), animated over 1.6 s in `MainActivity`. The backdrop gains a red glow at the top.
  - "Going to sleep" (hold the button for 1.1 s, or the notification action) stores `restedEvening`: no more reminders that night, tint capped at 0.15. "I'm still up" undoes it. Logging Tahajjud caps the tint at 0.55.
  - In excused mode the last third says "sleep" only, with no Tahajjud offer.
  - Without a location it falls back to 18:00 Maghrib / 05:00 Fajr.
  - Debug: Settings → Developer → "Night reminder" posts the current phase's notification.
- **Languages:**
  - Strings live in `res/values/strings.xml` and `res/values-bn/strings.xml`.
  - The picker (Settings → Language: System / English / বাংলা) calls `AppCompatDelegate.setApplicationLocales`.
  - `res/xml/locales_config.xml` is declared in the manifest, with `AppLocalesMetadataHolderService` storing the choice on Android 12 and older.
  - Bangla shows Bengali digits.
  - To add a language: create `values-xx/strings.xml` and add a line to `locales_config.xml`.
- **Rule:** `L10n.str()` only formats when it is given arguments, because strings may contain a literal "%".
- **Rule:** never store translated text in Room or in long-lived view-model state. Store the code or id, and translate when showing it. Two bugs came from this:
  - The squad goal card stayed in Bangla. The cause was that `SquadSync` cached a translated `goal_title`. Fix: a new `goal_kind` column (Room auto-migration 3 → 4); `CoopGoalCard` builds the title from it. `goal_title` is kept only as a fallback for rows not yet re-synced.
  - The squad season label stayed in Bangla, because `SquadsViewModel` survives the locale change. Fix: the state now holds `seasonId`, and the screen formats it.
- **Quran tab** (bottom bar: Today, Quran, Squads, Deeds):
  - Text and translations are bundled. Recitation is Mishary Alafasy at 128 kbps, verse by verse, from `cdn.islamic.network`.
  - The translation follows the app language: Noor International Center in English, Rowwad in Bangla, credited under the surah name. Switching language while reading reloads the open surah.
  - Bangla mode also shows Bangla surah names and meanings (typed by hand; see open items) and Bengali digits. Search accepts Bangla names and Bengali digits.
  - The reader highlights and auto-scrolls to the ayah being recited. Scroll position is saved, so the Continue reading card resumes at the last ayah in view.
  - Arabic uses `TextAlign.Right` + RTL text direction. `TextAlign.End` resolved to the left.
  - Playback lives in the service, not the screen. Leaving the reader keeps it playing, and the list shows a player bar that reopens the playing surah. Stop with the bar's ×, or from the notification.
- **Quran downloads:**
  - Each surah row and the reader header have a button that cycles: download, queued (clock), downloading (progress ring), downloaded (tick).
  - Tap a queued or downloading surah to cancel it. Tap a tick to delete, after a confirm.
  - "Download all" under the search box asks first, then queues every unsaved surah in order. While the queue runs it turns into "Cancel downloads".
  - Downloads are for recitation only; the text always reads offline.
  - Notification channel `quran_download_v1`, LOW importance, public visibility:
    - progress notification, id 40: surah name, percent, how many surahs remain, and a Cancel action (WorkManager cancel intent);
    - "finished" notification, id 41.
  - Cancelling (from the notification or the app) empties the queue. Losing the connection keeps the queue, and the job resumes later. Files already on disk are skipped, so retries resume.
  - Notification permission is requested on the first download, on Android 13+. Downloads run without it.
  - Deleting the files of the surah being played stops playback.
- **Dhikr tab** (bottom bar is now Today, Quran, Dhikr, Squads, Deeds; five tabs plus the FAB fit on the 411dp test phone):
  - Tasbih: the whole bead ring is the button. Beads match the current target (up to 100); open-ended counts wrap every 33. Routines auto-advance to the next dhikr. After a completed target the count stays visible, and the next tap starts a new round.
  - Haptics: light tick per bead, firm click every 33 (open-ended) and on each routine step, a double click on completion. The vibration menu plays a sample.
  - A dua with `repeat > 1` offers "Count n×", which switches to the tasbih with that dua; duas with a `routine` open that routine.
  - Language follows the rule above: dua JSON keeps both languages, and `Localized.pick()` chooses at display time.
- **Text fields and the keyboard:** the app is edge-to-edge, so Android doesn't resize it for the keyboard. `WaktNavigation` puts `imePadding()` on the NavHost and hides the floating toolbar while the keyboard is up. Lists use `hideKeyboardOnDrag()` (`ui/components/Keyboard.kt`), which watches the finger, not scroll events, because the automatic scroll that keeps a focused field in view must not close the keyboard. Every field has an IME action (Search / Done / Next / Go). Any `LazyColumn` item whose position can change above a text field must have a stable `key`; otherwise the field is recreated, focus drops, and the keyboard closes (this was the Quran search bug: the Continue card vanished on the first letter). Keep helper text above a field, not below it, so it stays visible over the keyboard.
- **Jumu'ah card:** sits under the prayers from Thursday Maghrib to Friday Maghrib (below the night card when both show). Gold is its accent: a mihrab badge and a day track from Fajr to Maghrib with the khutbah as an eight-point star, an Asr tick and a gold band for the last hour (it glows in that phase). The border firms up in the get-ready and last-hour phases. Every guidance line names its source (Bukhari 880/881/883/929/934, Muslim 881, Abu Dawud 1047/1048, al-Hakim 3392 for Al-Kahf). The `jumuah` dua category adds Salawat Ibrahimiyyah (Bukhari 3370) and reuses five existing duas.
- **Tasbih writes:** `TasbihViewModel` must never persist before `repository.load()` finishes; `commit`, `select`, `setTarget` and `reset` all check `loaded` (a mode picked early is kept in `requested`). An early `select()` once saved the empty default over the real totals.
- **Assumptions to revisit:**
  - Daily deed caps: Rawatib 5, Tahajjud/Witr 1, Quran 10 pages, Adhkar 2, Sadaqah 1, Fast 1, Custom 3.
  - Muttaqi divisions sit every 10k Hasanah (`TOP_TIER_DIVISION_SPAN`).
  - The Islamic Foundation Bangladesh method uses Karachi's angles, so times can differ from the official calendar by 1–2 minutes.

## Not yet verified / open items

- Notifications and the widget in Bangla, the Deeds screen in Bangla, and the language picker on Android 12 or older.
- The light theme was checked on Today and Settings only.
- Widget check-in buttons were never tapped in a test.
- A real reboot (`BOOT_COMPLETED`) was not tested; rescheduling after an app update was.
- Nudges arrive on the next sync, typically within 15 minutes, because there's no push service (that would need FCM).
- The ongoing notification keeps its old language until it next updates.
- Samsung battery settings: the app may need "Unrestricted" for reliable alarms.
- Night watch: the light theme, the English copy on device, and a real alarm-fired night notification (only the debug preview was seen) are untested.
- A native speaker should review the Bangla text (including the new night watch strings), and the hadith wording in both languages should be checked against the sources.
- On first frames Today briefly shows 0 XP and no hero card while loading; there's no loading placeholder.
- Production needs a hosted Supabase project (free tier) so friends can reach the server.
- Quran:
  - The Cancel button on the download notification was never tapped. Samsung's shade grouped the notifications, so the test cancelled from the app instead. Both paths end in `QuranDownloads.cancelAll()`.
  - The 114 Bangla surah names and meanings in `values-bn/strings.xml` were typed by hand and need a native speaker's review.
  - The "over 1 GB" size for downloading the whole Quran is an estimate, not a measured figure.
  - Downloads of the full Quran and long overnight runs (Android 15 limits `dataSync` jobs to about 6 hours a day) are untested.
  - If the foreground job starts while the app is in the background (say, when the connection returns), Android refuses foreground mode. The queue still runs, but without the foreground promise.
  - Squad Quran goal progress still comes only from Deeds logging. Reading in the Quran tab doesn't count pages.
- The test phone now holds 11 downloaded surahs (1–10 and 112, about 641 MB), left over from testing "Download all". Tap a tick in the Quran tab to remove one.

- Jumu'ah:
  - Seen on device: the eve phase card, the day track (shown temporarily in the eve phase to check it), Settings, all three links, the eve notification and its actions (read from `dumpsys notification`), checklist toggling, and the alarm chain in `dumpsys alarm`. Not yet seen: the morning to last-hour cards and notifications firing for real, the "Ghusl done" and "Prayed Jumu'ah" notification buttons, Bangla, the light theme, and the widget on a Friday.
  - The khutbah default (1:00 PM) and the 45-minute prayer length are guesses; most users should set their masjid's time.
  - The Bangla Friday strings and the Salawat Ibrahimiyyah `tr_bn` were typed by hand and need review, as do the hadith references.
  - Ideas: count Al-Kahf automatically when surah 18 is read to the end, give Friday sunnahs Hasanah, and a squad "Jumu'ah together" goal.
- Day card:
  - Seen on device (Dec 11 2026): every preview sample, ticking/unticking with Hasanah, the Deeds log label, the istighfar link, the Hijri setting, light theme and Bangla. Not tapped: the Qadr dua link (`TasbihMode.Dua("afuwwun")`) and the Mulk/Kahf links from this card. TalkBack not tried.
  - All occasion, tip and tonight text, both languages, with hadith references, needs a scholar's review; the Bangla was typed by hand.
  - Bangladesh usually sights the moon a day after Umm al-Qura, so most users there may need −1. Consider defaulting it from the location.
- Dhikr tab:
  - Bangla dua cards checked on device. Not yet checked: the light theme and TalkBack. Haptic primitives were not exercised: the test phone reports none, so it used the predefined TICK / HEAVY_CLICK / DOUBLE_CLICK fallbacks (seen in `dumpsys vibrator_manager`).
  - The Adhkar "+30 XP" button was not tapped in a test, to leave the user's deeds alone. It calls `DeedLogger.log(ADHKAR)`, the same path as the Deeds screen.
  - Dua content (Arabic, transliteration, both translations, notes and hadith numbers) needs a scholar's and a native Bangla speaker's review. The Bangla pronunciation (`tr_bn`) was typed by hand and needs the same review.
  - On Dec 11 2026 a Jumu'ah test (before the fix above) reset the phone's tasbih totals: today and all-time were 254, now 0; the mode became Salawat.
  - Ideas: count with the volume keys (pocket use), a tasbih reminder after each salah, dua audio.

## What to do next

In priority order. The first two groups close gaps in what's already built; the rest is new work.

### 1. Finish verifying what exists
1. Test Bangla on the remaining surfaces:
   - notifications: wakt start, ending soon, squad nudge, check-in confirmation, live pill;
   - the widget;
   - the Deeds screen.
   Fix any text that wraps or gets cut off.
2. Tap the widget's Prayed / On time buttons and confirm the check-in, XP and widget refresh.
3. Go through Squads, Deeds and the sheets in the light theme.
4. Reboot the phone and confirm alarms come back (`BOOT_COMPLETED`). Leave the phone idle for a few hours to check alarms aren't held back by Samsung's battery rules. Consider an in-app prompt to set the battery setting to "Unrestricted".
5. Re-post the ongoing notification and widget right after a language change, so they don't keep the old language.

### 2. Content review
6. Have a native speaker review the Bangla strings, especially the verse and hadith translations.
7. Check every hadith line against its source collection, in both languages.
8. Compare times against the official Islamic Foundation Bangladesh calendar. If they're off, add a per-prayer minute adjustment in Settings.

### 3. Make squads work for real friends
9. Create a hosted Supabase project (free tier) and apply the migration. Enable anonymous sign-ins and put the URL and publishable key in release config, following `supabase/README.md`.
10. Add push for nudges, via FCM or Supabase Realtime, so reminders arrive instantly instead of at the next sync.
11. ~~Link the anonymous account to Google~~ done (`data/remote/AccountRepository.kt`, `ui/components/AccountCard.kt`). Still to do: a hosted project and the Google Cloud OAuth clients.
12. Show friendlier sync status: last synced time, and an offline indicator.

### 3b. Quran
1. Tap Cancel on the download notification (expand the Wakt group in the shade) and confirm the queue empties.
2. Have the Bangla surah names reviewed.
3. Consider a Wi-Fi-only option for "Download all", a "Remove all downloads" button, and showing each surah's size.
4. Consider counting pages read in the Quran tab toward the squad's Quran goal and the Quran deed.
5. Consider more reciters and translations. The API offers many editions; the reciter is the `RECITER` constant in `QuranRepository`.

### 4. Polish
13. Add a loading placeholder on Today, so it doesn't flash 0 XP and no hero card for the first frames.
14. Add a first-run onboarding flow: location, notifications, exact alarms, battery, name.
15. Do an accessibility pass: TalkBack labels on the heatmap tiles and pills, large font sizes, contrast in both themes.
16. Add a heatmap tile tooltip and a streak history view.

### 5. Release
17. Set up a release build: signing, R8/minify rules (Hilt, Room, kotlinx-serialization, supabase-kt), and app version.
18. Prepare Play Store material: privacy policy (location stays on device; squads share name, XP and 7 days of levels), data safety form, screenshots in both languages.
19. Put the folder under git, with `local.properties` and the Supabase keys git-ignored.

## Working notes for the next session

- The user tests on their own phone over wireless adb. If the phone is in use (another app in front), stop sending input and ask.
- The user changed some app data by hand during testing (Isha un-logged on Dec 10, theme set to Dark). Leave the user's own data and settings as they are.
- Screenshots: `adb exec-out screencap -p > file.png`. A small uiautomator helper for find/tap by text was kept in the session scratchpad; recreate it with `uiautomator dump` if needed.

## First-run onboarding + guided tour (2026-12-12)
- `ui/onboarding/`: Welcome (language, Google or guest) → Permissions (location, notifications, exact alarms; handles the phone's location switch being off) → Preferences (name, method, Asr, theme, night watch, Jumu'ah) → Ready (tour or skip).
- Gate: `prefs.onboarded`. `settleOnboarding()` runs once at startup: installs from before onboarding (they already have a location) count as onboarded; they get the tour once (`tourSeen`).
- `ui/tour/Tour.kt`: spotlight tour, 12 steps across Today/Quran/Dhikr/Journey/Settings. Mark elements with `Modifier.tourTarget(TourSpot.X)`; steps whose element isn't on screen (no location yet, daytime) are skipped via `TourState.skipCurrent()`. Replay: Settings → Help → Take the tour.
- Test a fresh first run safely: `./gradlew :app:assembleDebug -Psandbox`, install, `adb shell pm clear app.wakt.sandbox`.

## New logo + in-app updates from GitHub releases (2026-12-12)
- Icon: the Siraq mark (green/gold) on paper `#F6F4EC`. Raster foreground/monochrome in `mipmap-*dpi`, notification icon `drawable-*dpi/ic_stat_wakt.png`, full mark `drawable-nodpi/siraq_mark.png` (onboarding emblem, update dialog). Old vector icons removed.
- Versioning: `-PappVersion=1.2.3` → versionName 1.2.3, versionCode 10203 (default 0.1.0 → 100).
- Release signing: `SIRAQ_KEYSTORE_FILE/_PASSWORD`, `SIRAQ_KEY_ALIAS/_PASSWORD` (env/.env). Keystore lives outside the repo; release SHA-1 46:8E:3F:0F:0C:91:DD:08:86:56:91:77:43:AB:84:2A:E6:53:F3:3D (add it as an Android OAuth client for app.wakt, or Google sign-in fails in release builds).
- Updates: `data/update/UpdateRepository.kt` reads `releases/latest/download/update.json` (not the GitHub API: 60 req/h per IP), downloads the APK with progress, checks SHA-256, installs via PackageInstaller; `UpdateInstallReceiver` gets the result, `UpdatedReceiver` (MY_PACKAGE_REPLACED) posts "updated". UI: `ui/update/UpdateHost.kt` (dialog, auto-check every 6 h, "Later" = 24 h) and Settings → Help → Check for updates. Only release builds check (`UPDATES_ENABLED`); a debug build checks only with `UPDATE_URL` set (local test feed).
- CI: `.github/workflows/release.yml` — publish a release tagged vX.Y.Z → builds, verifies signature, attaches `siraq-X.Y.Z.apk` + `update.json`. Needs the repo secrets listed at the top of the workflow.
- Local test of the whole flow: serve update.json + APK on 127.0.0.1:8765, `adb reverse tcp:8765 tcp:8765`, build sandbox with `UPDATE_URL=http://127.0.0.1:8765/update.json` and different `-PappVersion`s.
