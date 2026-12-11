# Wakt: UI/UX redesign blueprint

Audit date: 2026-12-11. Device: Samsung SM-M356B (1080×2340, 450 dpi, so 1 dp ≈ 2.81 px), dark theme, English.
Package `app.wakt`. Source: `/mnt/storage/code/islamicapp/app/src/main/java/app/wakt`.
Captures (PNG + uiautomator XML) are in this folder: `screen_today`, `today_2`, `today_3`, `quran`, `quran_reader`, `dhikr`, `duas`, `duas_category`, `squads`, `deeds`, `log_deed_sheet`, `settings`, `settings_2…4`.

---

## 1. Executive diagnosis

**What the app is for.** Wakt is a salah companion. The job, in order of frequency:
1. "Which wakt is it, how long is left?" (glance, many times a day)
2. "I prayed, log it." (one tap, five times a day)
3. Read Quran / do dhikr (a few minutes, focused, immersive)
4. Deeds, Hasanah, streaks, squads (motivation layer, occasional)

**UI stack.** 100% Jetpack Compose, Material 3 Expressive (`material3 1.5.0-alpha04`). The uiautomator dumps contain no `RecyclerView`, `ConstraintLayout` or `LinearLayout` app nodes; every screen is one `ComposeView` with semantic nodes. The only XML layout is `res/layout/widget_preview.xml`. `enableEdgeToEdge()` is already on, and screens read `WindowInsets.safeDrawing`. So there is no XML migration. This is a theme, hierarchy and layout-discipline job.

**Top 5 UX bottlenecks**

1. **The core action is below the fold on Today.** On a Friday with an active day card, the Sunnah card (y 440–1650 px) sits above the Wakt hero. The countdown starts at y 1700. The "Prayed / On time" buttons sit at y 2280, under the floating toolbar (`screen_today.png`). The one thing users open the app for needs a scroll.
2. **A neutral grey (`Slate #474747`) is the de facto selection colour.** Dark `secondaryContainer = Slate`, so every selected nav item, segmented button, filter chip and "+40 Hasanah" button is a warm grey slab on a teal-night base. It reads as disabled or muddy, and it is the loudest surface on most screens (Deeds, the Log deed sheet, Settings).
3. **Monospace leaks into body copy.** `JetBrainsMono` (`xpDelta`/`tooltip`) is used for "Today's deed Hasanah: 0", "0/5 prayers", "500 Hasanah to Salik II", "Sunnah +40" and the multiplier "1.5x". Three type voices (Roboto, Roboto Black, JetBrains Mono) plus Arabic on one screen give a debug-console feel.
4. **Reward chips outweigh the content they reward.** On Deeds each quest row has a 389×135 px "+40 Hasanah" button that takes ~40% of the width. Titles wrap to 4 lines ("Quran / reading / 1/10 / pages"). A second unlabeled "+5" button appears beside it. The motivation layer drowns the task.
5. **Chrome never gets out of the way.** The floating toolbar and the "+" Log-deed FAB stay on the Quran reader and in Dua reading, where focus matters most. The toolbar width changes per tab (the FAB moves from x 904 to 923; on Squads it touches the screen edge at x 1080). Dhikr's category view keeps the search field and chips pinned above it, wasting ~650 px.

**Design thesis: "Calm wakt."** The app should feel like a quiet masjid at Fajr. One deep teal-night surface family, one accent (Teal) that means *now / selected / primary*, and Gold kept strictly for *reward* (Hasanah). The current wakt is the hero of every Today visit. Everything else (sunnah, deeds, streaks) is progressively disclosed. Reading surfaces (Quran, Duas) go immersive and chrome-free. Depth comes from tonal surfaces, not borders. Motion is soft springs. Celebrations come only on completion.

---

## 2. Theme and token system

### 2.1 Colour roles: `Color.kt`

Principle: **Teal = accent/state, Gold = reward only, Ember = streak only, red = error only.** Remove `Slate` from every container role. All pairs below were contrast-checked. Values are WCAG ratios.

| Role | Dark | Light | Notes |
|---|---|---|---|
| `background` | `#0F1C1E` | `#F6FAFA` | Deeper than brand Night so cards lift |
| `onBackground` | `#E6EFEF` | `#14262A` | 14.9:1 both; no pure white |
| `surface` | `#0F1C1E` | `#F6FAFA` | |
| `onSurface` | `#E6EFEF` | `#14262A` | |
| `surfaceVariant` | `#263D3F` | `#D9E5E5` | |
| `onSurfaceVariant` | `#A9BDBD` | `#4A5D5F` | 7.5:1 / 6.0:1 on `surfaceContainer` |
| `surfaceContainerLowest` | `#0B1618` | `#FFFFFF` | Reader background |
| `surfaceContainerLow` | `#142426` | `#EFF5F5` | Grouped list sections |
| `surfaceContainer` | `#182B2D` | `#E8F0F0` | Brand Night: default card |
| `surfaceContainerHigh` | `#1F3436` | `#E1EBEB` | Rows inside cards, sheets |
| `surfaceContainerHighest` | `#263D3F` | `#D9E5E5` | Text fields, toolbar |
| `surfaceBright` | `#2E4648` | `#FFFFFF` | |
| `surfaceDim` | `#0B1618` | `#D5E2E2` | |
| `primary` | `#75BFC0` | `#1F6E70` | 8.3:1 / 5.7:1 on bg |
| `onPrimary` | `#0B2A2B` | `#FFFFFF` | 7.2:1 / 6.0:1 |
| `primaryContainer` | `#1E4446` | `#BFE3E3` | Selected states, wakt pill "now" |
| `onPrimaryContainer` | `#BDE9E9` | `#0B2A2B` | |
| `secondary` | `#9CCFCF` | `#2F6B6C` | Teal-family, not gold |
| `onSecondary` | `#0B2A2B` | `#FFFFFF` | |
| `secondaryContainer` | `#234547` | `#CBE6E6` | **Replaces Slate.** Nav indicator, selected segment and chip. 8.4:1 / 10:1 |
| `onSecondaryContainer` | `#CDEDED` | `#0E3637` | |
| `tertiary` | `#FDD661` | `#7A5C00` | **Reward/Hasanah only.** 10.5:1 / 5.7:1 |
| `onTertiary` | `#2B2200` | `#FFFFFF` | |
| `tertiaryContainer` | `#3A3418` | `#FFF0C2` | Hasanah chip background |
| `onTertiaryContainer` | `#FDD661` | `#3D2E00` | 8.9:1 |
| `error` | `#FFB4AB` | `#BA1A1A` | |
| `onError` | `#690005` | `#FFFFFF` | |
| `errorContainer` | `#5C1A16` | `#FFDAD6` | Was `#93000A`, which read as a siren on Squads |
| `onErrorContainer` | `#FFDAD6` | `#410002` | 10:1 |
| `outline` | `#6F8484` | `#768586` | Text-field idle border only |
| `outlineVariant` | `#2C4244` | `#C6D5D5` | Rare hairlines |
| `inverseSurface` / `inverseOnSurface` | `#E6EFEF` / `#182B2D` | `#182B2D` / `#E6EFEF` | Snackbars |
| `scrim` | `#000000` | `#000000` | |

Extended semantic colours (keep them in a `WaktExtendedColors` `CompositionLocal`, not in `ColorScheme`):

| Token | Dark | Light | Use |
|---|---|---|---|
| `streak` | `#FF9A3C` | `#A24F00` | Flame icon and streak count only (7.0:1 / 5.5:1) |
| `success` | `#8FD6A6` | `#1E6B3A` | "Prayed on time", completed quest check |
| `onSuccessContainer` / `successContainer` | `#CFF2DA` / `#1C3B28` | `#0A2E17` / `#CDEFD8` | Completed pill |
| `heatmap0…4` | `#1F3436 → #2D5A5C → #3E8183 → #57A4A5 → #75BFC0` | `#E1EBEB → #B6D8D8 → #86BFC0 → #4F9C9E → #1F6E70` | 5-step teal ramp |

`Theme.kt` rules:
```kotlin
@Composable
fun WaktTheme(themeMode: ThemeMode, dynamic: Boolean, nightTint: Float, content: @Composable () -> Unit) {
    val dark = themeMode.resolveDark()
    val ctx = LocalContext.current
    val base = when {
        dynamic && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> WaktDarkColors
        else -> WaktLightColors
    }
    // Keep reward + streak semantics even under Material You: they carry meaning, not brand.
    val scheme = base.copy(tertiary = WaktDarkColors.tertiary.takeIf { dark } ?: WaktLightColors.tertiary,
                           tertiaryContainer = if (dark) WaktDarkColors.tertiaryContainer else WaktLightColors.tertiaryContainer,
                           onTertiaryContainer = if (dark) WaktDarkColors.onTertiaryContainer else WaktLightColors.onTertiaryContainer)
        .withNightTint(nightTint) // existing NightPalette lerp stays
    CompositionLocalProvider(LocalWaktExtended provides if (dark) DarkExtended else LightExtended) {
        MaterialExpressiveTheme(colorScheme = scheme, typography = WaktTypography, shapes = WaktShapes, motionScheme = MotionScheme.expressive(), content = content)
    }
}
```

### 2.2 Typography: `Type.kt`

Pairing:
- **UI/Latin:** *Plus Jakarta Sans* (variable, bundled `res/font`). It is warmer and rounder than Roboto, holds weights 400–800, and has tabular figures via `tnum`.
- **Bangla:** *Noto Sans Bengali*, set as a fallback in the same `FontFamily` chain so Bangla mode matches weights.
- **Arabic/Quran:** *Amiri Quran* for ayat (Uthmani-friendly). *Noto Naskh Arabic* for UI Arabic labels ("المغرب", "سنة اليوم").
- **Drop JetBrains Mono from all user-facing UI.** Use Plus Jakarta Sans with `fontFeatureSettings = "tnum"` for numbers. Keep mono only for the debug Developer card.

| Style | Size / line | Weight | Tracking | Used for |
|---|---|---|---|---|
| `displayLarge` | 64 / 68 sp | 800 | −0.02 em, `tnum` | Wakt countdown only |
| `displayMedium` | 44 / 52 | 700 | −0.015 em, `tnum` | Tasbih count, streak number |
| `displaySmall` | 36 / 44 | 700 | −0.01 em | Rank name on Squads |
| `headlineLarge` | 30 / 38 | 700 | −0.01 em | Screen titles (in `LargeTopAppBar`) |
| `headlineMedium` | 26 / 34 | 700 | 0 | Surah title in reader |
| `headlineSmall` | 22 / 30 | 600 | 0 | Card hero lines ("Give something") |
| `titleLarge` | 20 / 28 | 600 | 0 | Section headers ("Your year of salah") |
| `titleMedium` | 16 / 24 | 600 | 0.01 em | List-item headline |
| `titleSmall` | 14 / 20 | 600 | 0.01 em | Card eyebrow ("Sunnah of the day") |
| `bodyLarge` | 16 / 26 | 400 | 0.01 em | Translation, descriptions |
| `bodyMedium` | 14 / 22 | 400 | 0.015 em | Supporting text |
| `bodySmall` | 12 / 18 | 400 | 0.02 em | Hadith reference, captions |
| `labelLarge` | 14 / 20 | 600 | 0.01 em | Buttons |
| `labelMedium` | 12 / 16 | 600 | 0.04 em | Chips, Hasanah deltas (`tnum`) |
| `labelSmall` | 11 / 16 | 500 | 0.05 em | Heatmap axis, nav labels |

Custom styles (in a `WaktTextStyles` `CompositionLocal`):
- `quranAyah`: Amiri Quran 30 / 56 sp, `TextAlign.Start`, `textDirection = Rtl`.
- `quranAyahLarge`: 34 / 64 sp, a user setting.
- `arabicLabel`: Noto Naskh Arabic 18 / 28 sp, 500.
- `duaArabic`: Amiri 26 / 50 sp.

Line heights for Arabic must be at least 1.8× the size. The Duas card currently clips diacritics on long lines (`screen_duas_category.png`, Ayat al-Kursi).

### 2.3 Shapes and spacing: `Shape.kt`

```kotlin
val WaktShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),   // chips' inner badge, heatmap cell (4.dp separate)
    small      = RoundedCornerShape(12.dp),  // list rows inside cards, text fields
    medium     = RoundedCornerShape(16.dp),  // wakt pills, quest rows
    large      = RoundedCornerShape(24.dp),  // standard cards
    extraLarge = RoundedCornerShape(28.dp),  // hero card, bottom sheets (top corners)
)
val HeroCardShape = RoundedCornerShape(28.dp)   // drop the asymmetric 12.dp anchor corner
val HeatmapCardShape = RoundedCornerShape(24.dp)
// Grouped-list corners: first item top 24/bottom 6, middle 6/6, last 6/24 (M3 Expressive "segmented list").
```

Spacing tokens (`object Space`): `xxs 2`, `xs 4`, `s 8`, `m 12`, `l 16`, `xl 24`, `xxl 32`, `xxxl 48` (all `dp`).

Rules:
- **Screen margin:** 20.dp horizontal on phones (currently 16, with a 56px/20dp mismatch in the sheet), 24.dp at ≥600dp width.
- **Card inner padding:** 20.dp. Rows inside cards: 16.dp horizontal, 12.dp vertical, min height 56.dp.
- **Vertical rhythm:** 12.dp between cards of one group. 32.dp between sections. Section header to content: 12.dp.
- **Bottom content padding:** `WindowInsets.navigationBars` + toolbar height (64.dp) + 16.dp. Compute it; don't hardcode `132.dp` (`HomeScreen.kt:109`) or `124.dp` (`TasbihPane.kt:106`).
- **Touch targets:** ≥48.dp. Already met for most controls. The Quran ayah play icon is visually 24dp in a 48dp box. Keep it.

---

## 3. Information architecture and navigation

**Current:** 5 tabs (Today, Quran, Dhikr, Squads, Deeds) + a global "+" FAB + Settings via a gear on Today only.

**Problems:** Deeds and the "+" sheet duplicate each other: the sheet even links to "Open Deeds & Quests", and both show the same multiplier card. Squads mixes "my rank" with "my friends". Settings is reachable only from Today's header.

**Proposed: 4 destinations + contextual actions**

| Tab | Contains | Why |
|---|---|---|
| **Today** | Wakt hero, 5 wakt pills, today's sunnah/deeds (collapsed), streaks, heatmap | The glance + log loop |
| **Quran** | Continue-reading card, surah list, reader (immersive) | Unchanged scope |
| **Dhikr** | Tasbih / Duas as two tabs with `PrimaryTabRow` | Unchanged scope |
| **Journey** | Rank crest, Hasanah, quests (old Deeds), squads | Merges Deeds + Squads into one motivation hub |

- **Kill the global FAB.** Logging a deed moves to (a) the Today deed rows, (b) a "Log a deed" `ExtendedFloatingActionButton` that appears only on Journey, (c) quests' own buttons. This removes a 158px object that overlaps content on every screen.
- **Navigation component:** keep `HorizontalFloatingToolbar` (it suits the brand), but give it a **fixed width** with 4 equal `IconButton`s. Show the selected item as an icon with a `secondaryContainer` pill plus a label underneath, so the toolbar never resizes on tab change. On ≥600dp use `NavigationRail`.
- **Hide chrome on reading routes.** The toolbar and status scrim are hidden for `QuranReaderRoute` and `DuaCategoryRoute`. Use `AnimatedVisibility` keyed on `currentBackStackEntry.destination.hasRoute<…>()`.
- **Settings:** add the gear to every top-level `TopAppBar` actions slot (or an avatar/rank button that opens a "You" sheet with Settings).
- **Dua category** becomes a real route (`DuaCategoryRoute(id)`), not an in-pane swap. Predictive back then works and the search and chips go away.

Tap savings: logging "Prayed on time" goes from scroll + tap to 1 tap. Opening a dua category goes from 2 taps + scroll to 1 tap with full-screen content.

---

## 4. Screen-by-screen blueprint

### 4.1 `screen_today` / `today_2` / `today_3`: Today

**Current problems**
- Order is Header → Day card → Hero → Pills → Streaks → Heatmap → Verse (`HomeScreen.kt:123-158`). The hero is pushed to y 1700–2340 and its CTAs sit under the toolbar.
- The header crams a 2-line date, Hijri + district (wraps to 2 lines), a rank coin, a "0 Hasanah" pill (mono font) and a settings gear into 395px. Date at `headlineLarge` competes with the countdown.
- The Day card is 1210px tall when expanded: eyebrow + Arabic eyebrow + title + hadith + reference + "Also today" chip + "0 of 3 done" + 3 rows + "Coming up". That is a wall.
- In the hero, "Prayed +100" (tonal) and "On time +150" (dark solid) look like two equal options. "On time" should be the default, with "Prayed late" secondary.
- "Maghrib wakt … ends at 6:36 PM" while the pill row says Isha 6:36. Correct, but the countdown label "left, ends at" is a sentence fragment below a 64sp number.
- Pills: the selected "Maghrib" uses a gold 3dp border plus gold text. Gold should mean reward, not *now*. Isha (future) is dimmed. Past wakts with no log show no state.
- Streak cards: "0" in 72sp next to a 40sp icon. Two big zero cards say nothing to a new user.
- Heatmap shows only Sep–Dec (17 weeks) but is titled "Your year of salah".
- The status-bar scrim is a hard 94%-opaque band. Content clips sharply under it (`today_2.png`, the ghost "Give sadaqah" text).

**Redesigned composable tree**
```
Scaffold(containerColor = background, contentWindowInsets = WindowInsets(0))
└─ LazyColumn(contentPadding = safeDrawing + bottomToolbarPadding, 20.dp sides)
   ├─ TodayHeader                       // 1 line each, 64.dp tall
   │   Row { Column { Text("Friday · 2 Rajab", titleMedium) ; Text("Jhalakathi", bodySmall, onSurfaceVariant) }
   │         Spacer(weight) ; HasanahBadge(tertiaryContainer, labelMedium tnum) ; IconButton(Settings) }
   ├─ WaktHero (HeroCardShape, primaryContainer→primary vertical gradient 8%, pattern at 6% alpha)
   │   ├─ Row { Icon(phase) ; Text("Maghrib", titleLarge) ; Spacer ; Text("المغرب", arabicLabel) }
   │   ├─ Text(countdown, displayLarge tnum)        // "41:00", drop leading "00:"
   │   ├─ Text("left · Isha at 6:36 PM", bodyMedium)
   │   ├─ LinearWavyProgressIndicator(progress, 6.dp)
   │   └─ Row(spacedBy 12) { Button("Prayed on time", weight 1.6, primary, +150 as trailing labelMedium)
   │                         FilledTonalButton("Late", weight 1) }
   ├─ WaktPillRow  (5 equal pills, medium shape; now = primaryContainer + 2dp primary ring;
   │                done = successContainer + check; missed = error dot; future = surfaceContainerLow)
   ├─ SectionHeader("Today's sunnah")  + TextButton("All")
   ├─ SunnahCard (collapsed by default, surfaceContainer, large shape)
   │   ├─ ListItem(leading = icon in 40.dp tonal circle, headline "Give something",
   │   │           supporting "0 of 3 done · sacred month", trailing = progress ring)
   │   └─ AnimatedVisibility(expanded) { hadith quote (bodyLarge italic-free, bodySmall ref) ;
   │                                      SegmentedListItems(3 deeds) ; "Coming up" assist chip }
   ├─ StreakStrip  (one card, 2 columns, 88.dp tall; number displayMedium tnum + label;
   │                when both are 0 show one line: "Log Maghrib to start your streak")
   ├─ HeatmapCard ("Last 4 months" or real 53-week scroll with initial scroll to end)
   └─ VerseFooter (unchanged, 48.dp top spacing)
```

**De-cluttering cuts**
- Move the Day card **below** the hero and collapse it to a single `ListItem` by default (saves ~900px).
- Remove the Arabic eyebrow "سنة اليوم" from the Day card. Keep Arabic once per screen, in the hero.
- Remove the separate "Also today" row. Merge it into supporting text ("· sacred month").
- Header: one line for the date, Hijri merged ("Friday · 2 Rajab 1448"). District goes to `bodySmall`. Drop the rank coin (it lives on Journey).
- Countdown: drop the hours segment when it is under 1h.
- Replace the hard status scrim with a 24.dp vertical gradient (`background` 100% → 0%) or `TopAppBar` `scrollBehavior = enterAlwaysScrollBehavior` with a tonal container on scroll.

**Motion and tactile polish**
- Check-in: `HapticFeedbackType.Confirm` on press. Pill morph uses the existing `WaktMorphSpring`. The hero CTA row cross-fades to a "Prayed on time ✓ +150" success state with `spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)`.
- Countdown digits: `AnimatedContent` per digit with `slideInVertically { -it/3 } + fadeIn` on a `spring(stiffness = 500f)`.
- Sunnah card expand: `animateContentSize(spring(0.8f, 380f))`, plus a chevron rotation spring.
- Loading: a skeleton hero (same shape, `surfaceContainerHigh` shimmer 1200ms) while prayer times compute on first launch.

### 4.2 `screen_quran`: Surah list

**Current problems**
- Row metadata truncates on every row ("The Opening · Meccan · 7 …"). The Arabic name (≈227px) and the download icon steal width from the English line.
- "Download all" floats alone right-aligned on 135px of empty band.
- A download icon on all 114 rows repeats noise. The number badge is a 100px circle. The search field has a 1dp outline border on a tinted wash.
- No "continue reading" entry. The user scrolls to find their surah.

**Redesigned tree**
```
Scaffold
├─ LargeTopAppBar("The Quran", actions = [IconButton(Search), OverflowMenu{ "Download all", "Reciter", "Text size" }],
│                 scrollBehavior = exitUntilCollapsed)
└─ LazyColumn
   ├─ ContinueReadingCard (primaryContainer, large shape): "Al-Baqara · ayah 142" + FilledButton("Continue")
   ├─ SectionHeader("All surahs")  + FilterChips(Meccan / Medinan / Downloaded)
   └─ items(114) { SurahRow (ListItem, 72.dp):
        leading = Text(number, labelLarge tnum) in 40.dp `surfaceContainerHigh` rounded-12 box
        headline = "Al-Faatiha"         supporting = "The Opening · 7 ayahs"   // drop Meccan/Medinan here
        trailing = Text("الفاتحة", arabicLabel, primary)   // shorter form, no "سورة"
        downloaded? small 16.dp check badge on the number box ; long-press → ModalBottomSheet(Download, Play, Share) }
```
- Search becomes a `SearchBar` that expands from the top bar icon (`SearchBarDefaults.InputField` + `ExpandedFullScreenSearchBar`), not a permanent field.

**Cuts:** the per-row download button goes to long-press / sheet. The "سورة" prefix on every Arabic name goes. "Download all" goes to overflow. The revelation place goes to a filter.

**Motion:** shared element (`SharedTransitionLayout` + `Modifier.sharedBounds`) from row title to reader title. Download progress as a `CircularWavyProgressIndicator` inside the number box.

### 4.3 `screen_quran_reader`: Reader

**Current problems**
- Arabic ayah renders at ~22sp, the same visual weight as the translation (`bodyLarge` ~22sp effective). For a Quran reader the mushaf text must dominate.
- The toolbar and the "+" FAB overlap ayah 3–4. Chrome is persistent in a focus context.
- Ayah number circles (100px) and play icons sit on their own row, so each ayah costs ~530px. The full divider between ayat is an extra line.
- The "Listen" button uses `secondaryContainer` (Slate) and gold text. The header download icon sits beside it.

**Redesigned tree**
```
Scaffold(containerColor = surfaceContainerLowest, bottomBar = { RecitationMiniPlayer() /* only while playing */ })
├─ TopAppBar(navigationIcon = Back, title = { Column { "Al-Faatiha" titleLarge ; "The Opening · 7 ayahs" bodySmall } },
│            actions = [IconButton(Headphones → play surah), Overflow{Download, Text size, Translation on/off}],
│            scrollBehavior = enterAlways)   // hides on scroll down, returns on scroll up
└─ LazyColumn(contentPadding = 24.dp sides)
   ├─ SurahHeader: "سُورَةُ ٱلْفَاتِحَةِ" (quranAyahLarge, primary, centered) + Bismillah ornament + reciter (bodySmall)
   └─ items(ayahs) { AyahBlock (no card, no divider; 32.dp gap):
        Text(ayah + " ﴿١﴾", quranAyah, Rtl)           // end-of-ayah marker inline, replaces the number circle
        Spacer(12.dp)
        Text(translation, bodyLarge, onSurfaceVariant)
        Row(end) { small IconButton(Play) ; IconButton(Bookmark) }   // 40.dp visual, 48.dp target, onSurfaceVariant 60%
        when playing: background = primaryContainer at 30% alpha, small shape, animated }
```
**Cuts:** the global toolbar and FAB on this route, the ayah number circles, the dividers, the header download icon (moves to overflow).
**Motion:** the currently recited ayah auto-scrolls with `animateScrollToItem` and fades its highlight in on a spring. Play/pause icon morph via `AnimatedContent`. `LongPress` haptic on ayah long-press opens a sheet (copy, share, bookmark, tafsir).

### 4.4 `screen_dhikr`: Tasbih

**Current problems**
- Mostly strong: big circular counter, good haptics. But the 33 bead dots plus a ring plus a second ring is decorative noise. The "0 / of 33" centre duplicates the progress the beads already show.
- Preset chips ("After salah", "Before sleep", "SubhanAllah", cut off) mix *sequences* and *single phrases* in one scroll row.
- The bottom controls (undo, vibration toggle, "Today 17 / All time 17", reset) are 4 equal-weight objects. Reset has no confirmation and sits under the thumb at bottom-right.
- The step dots (4) are inside the phrase card. The phrase transliteration is in italic teal: a third style in one card.

**Redesigned tree**
```
Column(fillMaxSize, safeDrawing)
├─ TopAppBar("Dhikr", actions=[Overflow{Vibration, Stats}]) + PrimaryTabRow(Tasbih | Duas)
├─ PresetSelector: SingleChoiceSegmentedButtonRow is too narrow → use an ExposedDropdownMenu chip
│    "After salah ▾" (sequence) that opens a ModalBottomSheet listing sequences + single phrases
├─ PhraseCard (surfaceContainer): Arabic duaArabic centered ; transliteration titleMedium ; meaning bodyMedium
│    + step indicator as "1 of 4" labelMedium (no dots)
├─ Spacer(weight 1)
├─ TasbihDial(300.dp): single CircularWavyProgressIndicator ring (primary) + count displayMedium + "of 33" labelLarge
│    whole lower half of screen is the tap target (Modifier.pointerInput tap), not just the circle
├─ Spacer(weight 1)
└─ Row(SpaceBetween) { IconButton(Undo) ; Text("Today 17", labelMedium onSurfaceVariant) ; IconButton(Reset) }
```
**Cuts:** the bead dots, the duplicate ring, the vibration toggle (moves to overflow), "All time" (moves to a stats sheet).
**Motion:** each tap gives `HapticFeedbackType.SegmentTick` (API 34+) or `KeyboardTap` as fallback, a dial scale pulse via `spring(0.5f, 800f)` to 0.97→1, and digits roll with `AnimatedContent`. At 33: `HapticFeedbackType.Confirm`, the ring fills with success colour, and the phrase card slides left to the next step (`slideIntoContainer(Start, spring)`). Reset uses `HapticFeedbackType.LongPress` and an Undo `Snackbar` instead of a dialog.

### 4.5 `screen_duas` and `screen_duas_category`: Duas

**Current problems**
- The filter chips ("Saved", "Jumu'ah", "Morning & evening") duplicate the category cards directly below.
- Category cards are 478×363px, each mostly empty, with an icon top-left and a title mid-card. 10 categories need 3+ screens of scrolling.
- The category view is an in-pane swap: search and chips stay pinned and the back arrow sits mid-screen at y 720. ~650px is lost before the first dua.
- **Rendering bug:** the "Finished your adhkar?" card shows a darker inner rectangle (x 132–948, y 918–1077) behind the text. A nested `Surface`/`Row` background with a different tone shows through. The text also wraps badly ("Finished your / adhkar?") because the "+30 Hasanah" button takes 390px.
- Dua cards: Ayat al-Kursi Arabic is 22-ish sp with tight leading. Diacritics touch the line above.

**Redesigned tree**
```
DuasPane:
LazyVerticalGrid(GridCells.Adaptive(160.dp))
├─ span(full) SearchBar (collapsed InputField, surfaceContainerHighest, no outline)
├─ span(full) SavedRow: horizontally scrolling saved-dua cards (only if any saved)
└─ items(categories) { CategoryTile (surfaceContainer, large, 120.dp tall):
      Icon in 40.dp tonal circle ; Spacer ; Text(title, titleMedium, maxLines 2) ; Text("10 duas", bodySmall) }

DuaCategoryRoute (own screen, chrome hidden):
Scaffold
├─ LargeTopAppBar("Morning & evening", nav = Back)
├─ LazyColumn
│   ├─ AdhkarLogBanner (only for loggable categories, tertiaryContainer, single Row):
│   │     Text("Done with your adhkar?", titleSmall) ; Spacer ; FilledTonalButton("+30") — or after logging: "Logged · 1 of 2"
│   └─ items(duas) { DuaCard (surfaceContainer, large):
│         Row { title titleMedium ; Spacer ; IconToggleButton(Save) }
│         when bodySmall ; Arabic duaArabic (leading 50 sp) ; translit bodyMedium ; meaning bodyLarge ; source bodySmall
│         Row(end){ IconButton(Copy) ; IconButton(Share) ; if counted: AssistChip("×3") } }
```
**Cuts:** the filter chips (redundant with tiles), the pinned search in category view, the nested background in the log banner (fix in `DuasPane.kt`: one container, no inner `Surface`).
**Motion:** tile → screen `sharedBounds` container transform. The heart toggle scales with `spring(0.4f, 600f)` plus `HapticFeedbackType.ToggleOn/Off`.

### 4.6 `screen_squads`: Squads and Ranks

**Current problems**
- The rank card mixes 4 type voices: "Salik III" 36sp black, "Seeker" gold-grey, "0 Hasanah" mono gold, "Rajab 1448 AH" grey, and "500 Hasanah to Salik II" mono.
- The progress bar at 0% is an empty grey line with a dot. It gives no sense of the goal.
- The error banner is saturated `#93000A` red with teal "Retry" (4.4:1, below AA). It is the loudest element on screen for a background-sync failure.
- The empty state is good copy, but the mihrab icon is a flat teal tombstone shape. "Join with code" (outlined) and "Create squad" (tonal teal) have mismatched weights. The CTA row sits under the toolbar.
- The toolbar FAB touches the screen edge (bounds x 923–1080).

**Redesigned tree (as part of Journey)**
```
Scaffold
├─ LargeTopAppBar("Journey", actions=[Settings])
└─ LazyColumn
   ├─ RankHero (surfaceContainer, extraLarge)
   │   Row { RankCrest(72.dp) ; Column { "Salik III" headlineMedium ; "Seeker" bodyMedium onSurfaceVariant } }
   │   SingleChoiceSegmentedButtonRow(Season | Lifetime)  // moved below identity, smaller
   │   Text("0 / 500 Hasanah", labelLarge tnum, tertiary) ; LinearWavyProgressIndicator(trackColor=surfaceContainerHigh)
   │   Text("Next: Salik II", bodySmall)
   ├─ SectionHeader("Today's quests") → quest list (see 4.7)
   ├─ SectionHeader("Squad")
   ├─ SyncStatus: inline AssistChip(icon=CloudOff, "Offline · Retry") in errorContainer tones,
   │              or a Snackbar(actionLabel="Retry") — never a full-width red slab
   └─ SquadEmptyState (surfaceContainerLow): illustration 96.dp ; title headlineSmall ; body bodyMedium ;
       Row { Button("Create squad") ; OutlinedButton("Join with code") }  // primary first, filled
```
**Cuts:** the rank description sentence moves into a tap-to-expand info sheet. "Rajab 1448 AH" becomes the season chip label. Mono goes everywhere.
**Motion:** rank progress animates from 0 on entry with `spring(0.9f, 200f)`. Rank-up keeps `RankUpBurstSpring` plus `HapticFeedbackType.Confirm`. Squad members' rows get a shimmer skeleton while syncing.

### 4.7 `screen_deeds`: Deeds and Quests

**Current problems**
- The subtitle "Today's deed Hasanah: 0" is mono and gold, and reads like a log line.
- The multiplier card uses a grey bolt, a mono "1.5x" in grey on the right, and a disabled look. It is unclear whether it is a reward or a warning.
- Quest rows: the giant "+40 Hasanah" button is the main object. Titles wrap to 3–4 lines. "Quran reading" has an extra "+5" button with no label (it means "+1 page"?). Progress bars at 0 are a grey line plus a teal dot, which reads as a slider.
- The bottom card is clipped under the toolbar with its content overlapping the toolbar's right edge (`screen_deeds.png`, "ah" ghost text).

**Redesigned tree (quests section of Journey)**
```
Column(spacedBy 2.dp)  // segmented grouped list, shapes first/middle/last
├─ MultiplierRow (tertiaryContainer when unlocked, surfaceContainerHigh when locked):
│    leading Icon(Bolt) ; headline "1.5× boost" ; supporting "Log all 5 fard to unlock · 0 of 5" ;
│    trailing 5 mini dots (one per wakt, filled = done)
└─ items(quests) { QuestRow (ListItem, surfaceContainer, min 72.dp):
      leading = CircularProgressIndicator(progress, 40.dp) with icon centered
      headline = "Quran reading" (titleMedium, 1 line)
      supporting = "1 of 10 pages · +20" (bodyMedium; "+20" in tertiary labelMedium tnum)
      trailing = FilledTonalIconButton(Add)        // one +1 step; long-press → stepper sheet
      completed → leading check (success), row tone shifts to successContainer 40% }
```
**Cuts:** the full-width "+N Hasanah" buttons (the reward becomes inline metadata), the "+5" button (merged into the single "+" step), the linear progress bars (replaced by the leading ring), the subtitle line (it lives in the Journey rank hero).
**Motion:** "+" press gives `HapticFeedbackType.SegmentFrequentTick`, ring progress animates on a spring, and the Hasanah delta flies to the header badge (`XpCelebrationHost` exists; re-target it). Completion gives `Confirm` haptic plus a check morph.

### 4.8 `screen_log_deed_sheet`: Log a good deed sheet

**Current problems**
- It duplicates the Deeds screen (same multiplier card) and links to it, even when opened from Deeds.
- The `FlowRow` of 6 slate pills wraps raggedly (1 / 1 / 2 / 2), all in mono gold.
- The custom-deed field and "+25" are disabled-looking. "0/3 earn Hasanah today" is right-aligned and wraps.
- Sheet side padding is 20dp (56px) vs 16dp (45px) on screens: misaligned.

**Redesigned tree** (opened from Today's sunnah card "Log", from Journey's extended FAB, and from the notification)
```
ModalBottomSheet(sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = surfaceContainerLow)
├─ Text("Log a deed", headlineSmall) + Text("Counts toward today's 1.5× boost", bodySmall)
├─ LazyVerticalGrid(Fixed(3), spacedBy 8.dp)  // 6 equal tiles, 2 rows, no ragged wrap
│    DeedTile (surfaceContainerHigh, medium shape, 88.dp): Icon 24.dp ; "Sadaqah" labelLarge ; "+60" labelMedium tertiary
├─ HorizontalDivider? no → 24.dp space
├─ Text("Something else", titleSmall) ; Row { OutlinedTextField(weight 1, "Visited a sick friend") ; FilledIconButton(Check) }
│    supportingText = "3 custom deeds earn Hasanah each day · 0 used"
└─ (no "Open Deeds & Quests" link)
```
**Motion:** tile press gives a scale spring to 0.96, `Confirm` haptic, a 600ms check overlay, then the sheet auto-dismisses. The XP pop-up shows on the host after dismissal.

### 4.9 `screen_settings` (1–4): Settings

**Current problems**
- Each section is a huge card with every control inline: 3-way method selector, Hanafi/Shafi'i, a 5-way Hijri offset, two sliders, three toggles. It takes 4+ screens of scroll.
- The back arrow sits at x 11–146 while the title starts at x 157: the margin is off-grid vs the 45px screen margin.
- Content clips hard under the pinned title (`settings_2.png`, "Notifications" sliced at y 280).
- The permissions card shows "allowed ×3" in teal: it is information, not a control, and takes a whole card.
- The bedtime and khutbah sliders use a dotted track with no tick labels. Setting a time with a slider is imprecise; a time picker is the norm.
- The Developer card is gated by `BuildConfig.DEBUG` (fine) but uses mono and outlined chips. Keep it out of release builds.

**Redesigned tree**
```
Scaffold
├─ LargeTopAppBar("Settings", navigationIcon=Back, scrollBehavior=exitUntilCollapsed)   // fixes clipping + alignment
└─ LazyColumn(20.dp sides)
   ├─ Group("Prayer times")   // segmented grouped ListItems, surfaceContainer
   │   ListItem("Location", supporting "Jhalakathi District", trailing TextButton("Update"))
   │   ListItem("Calculation method", supporting "Islamic Foundation Bangladesh") → ModalBottomSheet(radio list)
   │   ListItem("Asr", supporting "Hanafi") → sheet
   │   ListItem("Hijri date", supporting "2 Rajab 1448 · no shift") → sheet with -2…+2 segmented row + explanation
   ├─ Group("Reminders")
   │   ListItem("Ending-soon nudge", supporting "20 min before") → sheet with slider
   │   ListItem("Night watch", trailing Switch) ; when on: ListItem("Bedtime", supporting "10:30 PM") → TimePicker dialog
   │   ListItem("Friday reminders", Switch) ; ListItem("Jumu'ah at a masjid", Switch) ; ListItem("Khutbah time", "1:00 PM") → TimePicker
   ├─ Group("Excused / travel") two Switch rows
   ├─ Group("Appearance") ListItem("Theme", "System") → sheet ; ListItem("Wallpaper colors", Switch) ; ListItem("Language", "English") → sheet
   ├─ PermissionsStatus: only render a row when something is NOT allowed (errorContainer row with "Fix" button)
   └─ if (DEBUG) Group("Developer")
```
**Cuts:** all inline segmented selectors move to sheets (current value shown as supporting text), the long explanatory paragraphs move into the sheets, the permissions card hides when all are granted, the sliders for times become `TimePicker`.
**Motion:** sheets use the default M3 spring. `Switch` toggles use `HapticFeedbackType.ToggleOn/ToggleOff`. The large title collapses on scroll.

### 4.10 Global chrome: toolbar, FAB, status bar

- Fix the toolbar width (equal slots; selected label shown below the icon, not inline). This stops the FAB and toolbar from jumping between tabs and stops the FAB from touching the screen edge.
- Remove the global FAB (see §3).
- Status bar: swap the hard scrim for a 24.dp gradient fade, or per-screen `TopAppBar` container colour on scroll.
- Toolbar auto-hide on scroll down: `FloatingToolbarDefaults.ScreenOffset` + `Modifier.floatingToolbarVerticalNestedScroll(expanded, onExpand, onCollapse)`.

---

## 5. Prioritized implementation roadmap

### Phase A: Theme and spacing foundation (1–2 days, low risk, biggest visual win)
1. `Color.kt`: apply §2.1. Key edits: dark `secondaryContainer` `Slate → #234547`. Move Gold from `secondary` to `tertiary`. `errorContainer → #5C1A16`. New `background #0F1C1E`. Add `WaktExtendedColors` (streak, success, heatmap ramp).
2. `Type.kt`: bundle Plus Jakarta Sans + Noto Sans Bengali + Amiri Quran + Noto Naskh Arabic. Set the §2.2 scale. Redefine `xpDelta` as Plus Jakarta Sans 600 `tnum`. Grep for `JetBrainsMono` and `LocalWaktNumerals.current.xpDelta` usages outside the Developer card and replace them.
3. `Shape.kt`: §2.3 radii. Add a `Space` object and `segmentedItemShape(index, count)`.
4. Insets: a shared `rememberBottomContentPadding()` (nav bars + toolbar + 16.dp) replaces the `132.dp`/`124.dp` constants. Swap the status scrim for a gradient.
5. Fix the `DuasPane` adhkar banner nested background bug.
6. Fix the toolbar to equal-width slots.

### Phase B: Core screens and navigation (4–6 days)
1. Today: reorder (hero first), collapse the Sunnah card, one-line header, primary "On time" CTA, pill state colours, streak empty state.
2. Navigation: 4 tabs (merge Deeds + Squads into Journey), remove the global FAB, hide chrome on reader routes, `DuaCategoryRoute` as a real destination, Settings gear in every top bar.
3. Quran: `LargeTopAppBar` + `SearchBar`, continue-reading card, slim rows. Reader at Amiri 30sp, inline ayah markers, no dividers, mini-player.
4. Deeds/Journey: quest `ListItem`s with leading progress ring and inline reward. Log sheet as a 3×2 grid.
5. Settings: grouped `ListItem`s, sheets for choices, `TimePicker` for times.
6. Dhikr: single-ring dial, preset sheet, tap-anywhere counter.

No XML-to-Compose migration is needed; the stack is already 100% Compose.

### Phase C: Micro-interactions and polish (2–3 days)
1. Haptics map: check-in `Confirm`; tasbih `SegmentTick`; toggles `ToggleOn/Off`; destructive `LongPress` + Undo snackbar.
2. Springs: replace `tween` usages with `MotionScheme.expressive()` tokens (`defaultSpatialSpec`, `fastEffectsSpec`). Use `animateItem()` on all lazy rows.
3. Shared elements: surah row → reader title; dua tile → category screen; rank badge in Today header → Journey hero.
4. Skeletons: hero, surah list and squad members shimmer (`surfaceContainerHigh` ↔ `surfaceContainerHighest`, 1200ms) on first load.
5. Empty states: streaks at 0, no squad, no saved duas. Each gets an icon, one title and one helpful sentence.
6. Verify in Light, Dark, Material You (two wallpapers), Bangla, Night-watch tint, and font scale 1.3×.
