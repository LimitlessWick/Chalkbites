# Changelog

## Before Antigravity
- Project written in Claude; never compiled. See ANTIGRAVITY.md.
- Added release signing from keystore.properties, .gitignore, docs/REDESIGN.md.

## Phase 2: First successful debug build
- `app/build.gradle.kts`: imported `java.util.Properties` at the top to avoid colliding with Gradle's `java` extension inside `android {}`.
- `app/src/main/res/values/strings.xml`: escaped apostrophe in `widget_description` (`Today\'s`).
- `MacroViewModel.kt` / `ui/LogMealScreen.kt`: renamed `EditItem.setGrams(String)` to `EditItem.updateGrams(String)` to resolve the JVM signature clash with `var grams: String`'s generated setter.
- Verified `./gradlew assembleDebug` succeeds and produces `app/build/outputs/apk/debug/app-debug.apk`.

## Phase 3: Gemini AI migration & 3-tab redesign
- Replaced `ai/ClaudeClient.kt` with `ai/GeminiClient.kt` using Google Gemini `generateContent` API (`gemini-2.5-flash` / `gemini-2.5-pro`) for meal photo estimates, nutrition label reading, suggestions, weekly check-ins, colored-chalk SVG drawings, and live connection testing.
- Updated `data/Settings.kt` (`DEFAULT_MODEL = "gemini-2.5-flash"`, `GEMINI_MODELS`, `lastBackupDate`), `MacroViewModel.kt`, `OnboardingScreen.kt`, `TrendsScreen.kt`, `HomeScreen.kt`, `LogMealScreen.kt`, `SettingsScreen.kt`, `PrivacyActivity.kt`, and `Meal.kt` to remove Claude/Anthropic copy and reference Gemini AI.
- Updated `MainActivity.kt` to the 3-tab layout (**Today**, **Trends**, **Me**) with bottom tab bar on phone and `NavigationRail` on unfolded/wide screens.
- Updated `ui/HomeScreen.kt` with the single `+` **Add a meal** sheet, Gemini AI quick actions, and a non-scrolling unfolded **Today** left pane.
- Added model selector pills and live **Test Gemini connection** button in **Me › Gemini AI**, plus **Last backed up** date under Backup.
- Kept Health Connect workout sync (`HealthSync.kt`, `DayPlan.kt`) unchanged so Chalked workouts automatically switch days to Training goals.

## Phase 4: Signed release APK
- Generated `chalkbites-release.jks` and `keystore.properties` (both gitignored, mode `600`).
- Built and verified signed `app/build/outputs/apk/release/app-release.apk` with `./gradlew assembleRelease` and `apksigner verify`.

## Phase 5: GitHub Releases & in-app updater (v1.0.0)
- Added `data/AppUpdater.kt`, `REQUEST_INSTALL_PACKAGES` permission, and `updates/` FileProvider path.
- Added **App updates** card in **Me** to check `LimitlessWick/Chalkbites` Releases, download newer signed APKs, and launch Android's in-place installer.
- Bumped `versionName` to `1.0.0` and published signed `Chalkbites-v1.0.0.apk` as GitHub Release `v1.0.0`.

## v1.0.1: Gemini API key fix
- `GeminiClient.kt`: switched API key transmission to the standard `x-goog-api-key` HTTP header (supports both new `AQ.` auth keys and restricted `AIza` keys), sanitized whitespace/quotes from pasted keys, bumped `testConnection()` `maxOutputTokens` from `32` to `256`, and set `thinkingBudget = 0` on `2.5-flash` connection tests so thinking models never return empty replies.
- `MacroViewModel.kt` / `SettingsScreen.kt`: **Test & save** now immediately saves working keys/models to DataStore, added a dedicated **Save key** button inside the **Gemini AI** card, updated the placeholder to `AQ.… or AIza…`, and color-coded status feedback (green/red/yellow).
- Bumped `versionCode = 2`, `versionName = "1.0.1"`.

## v1.0.2: Update deprecated Gemini 2.5 models to 3.5 / 3.8
- `Settings.kt` / `SettingsScreen.kt`: switched `DEFAULT_MODEL` to `gemini-3.5-flash-lite` and `GEMINI_MODELS` to `["gemini-3.5-flash-lite", "gemini-3.8-flash"]`, auto-migrating any saved `gemini-2.5-flash` or `gemini-2.5-pro` setting.
- `GeminiClient.kt`: removed deprecated 2.5 `thinkingBudget` override and updated 404 hint to suggest `gemini-3.5-flash-lite` / `gemini-3.8-flash`.
- Bumped `versionCode = 3`, `versionName = "1.0.2"`.

## v1.0.3: Auto-release GitHub Action & launch update check
- Added `.github/workflows/release.yml` to automatically build, sign, verify, and attach `Chalkbites-<tag>.apk` to GitHub Releases on every `v*` tag push (once repo signing secrets are added).
- Added quiet auto-check on launch in `MainActivity.kt` with a dismissible **Update / Later** banner that downloads and launches the in-place installer.
- Bumped `versionCode = 4`, `versionName = "1.0.3"`.

## v1.0.4: 12-hour AM/PM time everywhere
- Added shared `formatTime12h()` helper in `ui/Components.kt`.
- Updated `HomeScreen.kt`, `LogMealScreen.kt`, `SettingsScreen.kt`, and `OnboardingScreen.kt` to display 12-hour AM/PM time (`h:mm a`) and open `TimePickerDialog` in 12-hour mode (internal storage remains `HH:mm` so existing meals, backups, reminders, and Health Connect records stay intact).
- Bumped `versionCode = 5`, `versionName = "1.0.4"`.

## v1.0.5: Direct shortcuts, Quick macros, Copy yesterday, custom chips & Chalked bridge
- **Direct Add sheet actions & app shortcuts:** added `res/xml/shortcuts.xml` for home-screen **Snap meal** and **Scan barcode** shortcuts, and wired `LogMealScreen` `startMode` so Add sheet buttons launch camera, barcode scanner, or describe mode directly.
- **Quick manual macros:** added **+ Quick macros** dialog in the Add sheet for 3-second kcal/protein/carbs/fat logging.
- **Copy yesterday & Copy to today:** added `copyYesterday()` in the Add sheet and `Copy to today` button when editing an existing meal.
- **Moved Today clutter to Trends:** moved goal reason & active calories burned card into **Trends**.
- **Custom quick-context chips:** persisted `contextTags` in DataStore with an editable card (plus Reset) in **Me**.
- **Direct Chalked ↔ Chalkbites schedule sync receiver:** added `DayPlanSyncReceiver` listening for `app.macrolog.SET_DAY_PLAN` broadcasts (`date`, `training`, `clear`) to adjust planned training/rest days ahead of time.
- Bumped `versionCode = 6`, `versionName = "1.0.5"`.

## v1.0.6: Voice logging, meal search, compact Me menu, auto-estimate & shareable summary
- **Voice logging:** added **Speak** button in `LogMealScreen.kt` using Android's `RecognizerIntent.ACTION_RECOGNIZE_SPEECH` (zero extra permissions).
- **Meal search & history:** added `MealDao.search()` and live search bar in **Quick add** (`HomeScreen.kt`) to find and re-log any past meal.
- **Review polish:** auto-runs Gemini estimate right after adding a photo on new meals (when an API key is set) and made the **Items** editor collapsible (collapsed by default on new estimates).
- **Compact Me menu:** refactored `SettingsScreen.kt` into the 6-row summary list (**Gemini AI**, **Goals**, **Gym days**, **Reminders**, **Health Connect**, **Backup & more**) with focused sub-screens on phone and two-pane layout when unfolded.
- **Shareable weekly chalkboard summary card:** added `ui/ShareSummary.kt` and **Share** button in **Trends** to generate and share a `1080×1080` chalkboard PNG.
- **Chalked sender helper:** documented ready-to-drop `ChalkbitesSync.kt` broadcast sender and ADB test commands in `docs/CHALKED_SYNC.md`.
- Bumped `versionCode = 7`, `versionName = "1.0.6"`.

## v1.0.7: New CB Monogram app icon
- Replaced `ic_launcher_foreground.xml` and `ic_launcher_monochrome.xml` with the new **CB Monogram** vector adaptive icon featuring the bite-mark notch on the **B** and three colored P/C/F macro chalk dashes (`#8EC5FF`, `#FFDF7E`, `#FF9C88`) inside the adaptive safe zone.
- Bumped `versionCode = 8`, `versionName = "1.0.7"`.

## iPhone / Web PWA (GitHub Pages)
- Added offline-first **Chalkbites PWA** under `pwa/` (`index.html`, `manifest.json`, `sw.js`, bundled `Cabin Sketch` & `Patrick Hand` fonts, and **CB Monogram** PNG icons including `apple-touch-icon-180.png`).
- Added `.github/workflows/pages.yml` to automatically deploy `pwa/` to `https://limitlesswick.github.io/Chalkbites/`.

## v1.0.8: Android polish pass
- Updated `README.md` and `ANTIGRAVITY.md` to reflect Gemini AI, the 3-tab redesign, CB Monogram icon, GitHub Releases auto-updates, and `DayPlanSyncReceiver`.
- Added **Test & save** Gemini API key button and status feedback on first-run `OnboardingScreen.kt`.
- Added a compact **`+ Snap`** button on the home-screen widget launching the camera directly.
- Added a **What's new** release-notes preview line inside the launch update banner.
- Added light haptic feedback on the **Training day / Rest day** toggle and an **Undo** snackbar after **Copy yesterday**.
- Cleaned up old local APK builds (`v1.0.0`–`v1.0.6`).
- Bumped `versionCode = 9`, `versionName = "1.0.8"`.

## v1.0.9: Lint & bug-fix pass
- Fixed `StateFlowValueCalledInComposition` lint error in `HomeScreen.kt` (collected `vm.settings` reactively so the unfolded Gemini AI status tile updates immediately).
- Fixed double status-bar padding gap when the launch update banner is visible in `MainActivity.kt`, surfaced download errors instead of silently dismissing, and reset `logStartMode` on the rail `+` button.
- Fixed `SwipeMealRow` state staying dismissed after tapping **Undo**.
- Fixed `+ Add item` leaving the items list collapsed on new Gemini estimates in `LogMealScreen.kt`, and guarded camera launches against devices without a camera handler.
- Refreshed `SettingsScreen.kt` form fields after **Restore** backup so a later **Save** cannot overwrite restored goals/reminders with stale values.
- Sanitized downloaded APK filenames in `AppUpdater.kt`, validated imported SVG drawings against active tags/event handlers in `Backup.kt`, verified protected broadcast actions in `RescheduleReceiver`, configured `ignoreUnknownKeys` on `MacroViewModel` JSON parsing, guarded the share chooser intent in `ShareSummary.kt`, and cleaned obsolete SDK checks & unused code in `Reminders.kt` / `GeminiClient.kt`.
- Bumped `versionCode = 10`, `versionName = "1.0.9"`.

## v1.1.0: Chalked style overhaul, 16 themes, OLED Black & Chalk Figures
- Bundled Chalked's exact fonts (`Caveat Brush` + `Schoolbell`) from `LimitlessWick/Chalked`.
- Overhauled `ui/Theme.kt` with **16 Chalked themes** (`Classic Green`, `Midnight`, `Slate`, `Barn`, `Neon`, `Whiteboard`, `Kraft`, `Ironman`, `Thor`, `Hulk`, `Spidey`, `Viking`, `Panther`, `Sovereign`, `Samurai`, `Christmas`), themed radial glow board lighting, and **OLED Black** mode.
- Added `ui/ChalkFigure.kt` with 4 reactive hand-drawn chalk figure styles (**Lifter**, **Buff**, **Buddy**, **Emblem**) that switch poses on Training vs. Rest days.
- Overhauled `ui/Components.kt` with dashed chalk cards, `ChalkLedge`, `ChalkUnderlineTitle`, `MacroPill`, and `HeroSummaryCard` (remaining kcal hero readout + reactive chalk figure + progress bar + 3-column macro pills).
- Defaulted new installs to photo-first meal thumbnails (`illustrate = false`) with the **Photo / Chalk** toggle kept inside **Me**.
- Added **Theme & Figure** picker section in `SettingsScreen.kt` for live board switching, OLED Black, figure style, and meal thumbnail mode.
- Updated `ChalkbitesWidget.kt` and `ShareSummary.kt` to automatically match the active Chalked theme (and OLED Black on the widget).
- Bumped `versionCode = 11`, `versionName = "1.1.0"`.

## v1.1.1: Launch crash hotfix
- Fixed `UnknownFormatConversionException` crash on app launch in `HeroSummaryCard` (`ui/Components.kt`) where `"%,d / %,d kcal · $pct%".format(...)` left an unescaped trailing `%` inside the format string.
- Scanned all other `.format()` calls across the codebase and confirmed no other format-string bugs exist.
- Bumped `versionCode = 12`, `versionName = "1.1.1"`.

## v1.2.0: Interactive upgrades (reactive figure, confetti, streaks, quick-adjust & chart scrubbing)
- **Reactive Chalk Figure (`ui/ChalkFigure.kt`):** added 4 mood states reacting to daily progress (`<30%` ready/hungry, `30–89%` fueling/lifting, `90–105%` celebrating flex with sparkles, `>105%` sweat drop). Tap the figure on **Today** for a haptic tap and smart remaining-protein/kcal tip.
- **Chalk-dust confetti (`ui/ChalkConfetti.kt`):** celebratory burst when crossing 100% of your daily protein target.
- **Animated rolling counter & eased bars (`ui/Components.kt`):** smooth rolling kcal left readout and eased macro pill / progress bar fills.
- **7-day streak dots & Milestone Stamps:** added `StreakDotsRow` on **Today** and live Milestone Stamps (**Streak**, **Protein days**, **Total meals**) in **Trends**.
- **Smarter one-tap logging (`ui/HomeScreen.kt`, `MacroViewModel.kt`):** added **`Fill the gap`** chip launching Gemini suggestions, **`½×` / `1½×`** quick serving scale pills, and **swipe-right to Copy** on meal rows.
- **Interactive Trends day inspector:** tapping any bar in **Trends** shows that day's exact kcal, P/C/F, and Workout/Rest badge with an **Open** button.
- **Haptics & celebrations toggle:** persisted `soundEffects` in DataStore and added the switch in **Me › Theme & Figure**.
- Bumped `versionCode = 13`, `versionName = "1.2.0"`.

## v1.2.1: Solid modal & dialog backgrounds
- Switched **What should I eat?**, **Quick add**, **Quick macros**, **Scan a nutrition label**, and the launch update banner from translucent `p.card` to solid opaque `p.panel` so background content never bleeds through.
- Bumped `versionCode = 14`, `versionName = "1.2.1"`.

## v1.2.2: Remove wood ledge, cleanup, Undo on scaling, PWA parity & unit tests
- **Removed wood chalkboard ledge** on both Android (`MainActivity.kt`, `Components.kt`) and iPhone PWA (`pwa/index.html`), replacing it with a clean subtle `1px`/`1dp` divider.
- **Cleanup:** removed unused `cabin_sketch_bold.ttf` and `patrick_hand.ttf` from both Android and PWA (~940 KB saved), and removed unused `CalorieRing` from `Components.kt`.
- **Undo on `½×` / `1½×`:** scaling a meal from **Today** now shows an **Undo** snackbar that restores the exact previous macros.
- **PWA Share Card & Trends parity:** updated `shareSummary()` to use the active Chalked theme + `Caveat Brush` / `Schoolbell` fonts, and added the interactive **tap-a-bar day inspector** + **Milestone Stamps** in `pwa/index.html` (`chalkbites-pwa-v4`).
- **Unit tests:** added `CoreLogicTest.kt` covering `GoalCalculator`, `DayPlan`, `formatTime12h`, and `AppUpdater.compareVersions`.
- Bumped `versionCode = 15`, `versionName = "1.2.2"`.

## v1.2.3: Share today pill & daily chalkboard card
- Added a **Share today** (or **Share day** when viewing another date) pill next to the **Training day / Rest day** toggle on both Android (`HomeScreen.kt`) and iPhone PWA (`pwa/index.html`).
- Added `shareDailySummary()` (Android, refactored with shared `renderAndShareChalkCard()` in `ShareSummary.kt`) and `shareToday()` (PWA, refactored with shared `drawAndShareChalkCard()` in `pwa/index.html`, cache `chalkbites-pwa-v5`) rendering a themed 1080×1080 daily PNG card with calories, left/over, streak, and protein/carbs/fat vs goals.
- Bumped `versionCode = 16`, `versionName = "1.2.3"`.

## v1.2.4: Exact macro card snapshot share
- **Android (`HomeScreen.kt`, `ShareSummary.kt`):** **Share today** now captures Today's live `HeroSummaryCard` pixel-for-pixel via Compose `rememberGraphicsLayer()` and wraps it in a matching Chalked board frame with a subtle dashed divider and watermark footer (`Today · Dec 26 · Training/Rest · Xd streak` / `Chalkbites`), falling back seamlessly to `shareDailySummary()` if capture fails.
- **iPhone PWA (`pwa/index.html`, `chalkbites-pwa-v6`):** upgraded `shareToday()` to render the cropped **Today macro card snapshot** (mood, big left/over number, Chalk Figure, calorie bar, P/C/F progress pills, and subtle watermark footer) instead of the square text-tile card.
- Bumped `versionCode = 17`, `versionName = "1.2.4"`.

## v1.2.5: Cleaner Today meal cards
- Removed the duplicate inline **↻ Copy** chip (and unused `onCopy` / `onDelete` parameters) from `MealRow` in `HomeScreen.kt` since swipe-right to Copy and swipe-left to Delete (plus Copy/Delete inside the meal editor and accessibility actions) are already built in.
- Bumped `versionCode = 18`, `versionName = "1.2.5"`.

## v1.2.6: Fix Delete swipe background bleeding through meal cards
- Fixed `SwipeMealRow` (`HomeScreen.kt`) where the red/pink `"Delete"` `backgroundContent` stayed visible behind translucent `SoftCard` meal cards even when settled (overlapping `kcal`). It now stays empty when `dismissDirection == Settled`, and `MealRow` gets a solid `p.panel` backing so swipe colors never muddy card text while dragging.
- Bumped `versionCode = 19`, `versionName = "1.2.6"`.

## v1.2.7: Fix Share today crash & frosted blur meal cards
- **Crash fix (`ShareSummary.kt`, `HomeScreen.kt`):** fixed the **Share today** force-close caused by drawing a `HARDWARE`-backed Compose `ImageBitmap` directly onto a software `Canvas`. Now safely copies to `ARGB_8888` before drawing and wraps `shareMacroCardSnapshot()` in `runCatching` with automatic fallback to `shareDailySummary()`.
- **Frosted glass meal cards (`HomeScreen.kt`, `pwa/index.html`):** styled Today's logged meal cards with a frosted blurred surface (blurred sheen layer + translucent `p.panel` tint + crisp rim highlight on Android; `backdrop-filter: blur(14px)` on PWA `chalkbites-pwa-v7`). Kept `SwipeMealRow`'s Delete background hidden when settled so nothing bleeds through.
- Bumped `versionCode = 20`, `versionName = "1.2.7"`.

## v1.2.8: Fix Share today card mismatch
- **Android (`ShareSummary.kt`, `HomeScreen.kt`):** replaced fragile `rememberGraphicsLayer()` capture (which could capture stale/mid-animation frames or silently fall back to the old square text-tile `shareDailySummary()`) with a deterministic software `ARGB_8888` `shareTodayMacroCard()` Canvas renderer matching `HeroSummaryCard` exactly (mood, left/over, kcal/goal, calorie bar, 3 dashed macro pills, and watermark footer).
- **iPhone PWA (`pwa/index.html`, `chalkbites-pwa-v8`):** aligned `shareToday()` mood labels (`READY TO FUEL`, `FUELING UP`, `RECOVERING`, `GOAL NAILED!`, `A BIT OVER`) and over-target accent color with `renderToday()`.
- Bumped `versionCode = 21`, `versionName = "1.2.8"`.

## v1.2.9: Fix cached Share today image in Gemini & share sheet
- Changed `shareTodayMacroCard()` (`ShareSummary.kt`) to save each share to a unique timestamped PNG (`chalkbites-macros-<ts>.png`, auto-cleaning files older than 5 min) instead of reusing a static filename, preventing Gemini and Android's share sheet from serving a cached old screenshot.
- Added `clipData = ClipData.newRawUri(...)` and `FLAG_GRANT_READ_URI_PERMISSION` on the chooser intent for reliable image previews and handoff to targets like Gemini.
- Bumped `versionCode = 22`, `versionName = "1.2.9"`.

## v1.2.10: Auto-retry & model fallback on Gemini 503
- Updated `GeminiClient.call()` to automatically retry once after a short backoff on transient `503` (busy/overloaded) errors, and automatically fall back to the alternate Gemini model (`gemini-3.5-flash-lite` ↔ `gemini-3.8-flash`) if the primary model is still returning `503`.
- Bumped `versionCode = 23`, `versionName = "1.2.10"`.

## v1.3.0: Real Chalk Figure share card, Tweak with Gemini, Repeat by slot & PWA parity
- **Real Chalk Figure on Android `Share today` card (`ShareSummary.kt`, `HomeScreen.kt`):** replaced the `% / TRAINING` badge with a native Canvas mirror of `ChalkFigure` supporting all 4 styles (`lifter`, `buff`, `chef`, `badge`) and mood reactions (`<30%`, `90–105%` sparkles + flex, `>105%` sweat drop).
- **Cleaned up dead code (`ShareSummary.kt`):** removed unused `shareDailySummary()`.
- **Gemini `503` + `429` retry & fallback (`GeminiClient.kt`, `pwa/index.html`):** expanded auto-retry and alternate model fallback to cover transient `429` rate limits as well as `503` on both Android and iPhone PWA.
- **Tweak with Gemini (`GeminiClient.kt`, `MacroViewModel.kt`, `LogMealScreen.kt`, `pwa/index.html`):** added a one-line prompt box on meals (e.g. *"only ate half"*, *"+2 tbsp ranch"*) to adjust items and macros in place without retaking photos.
- **Repeat meal by slot (`MacroViewModel.kt`, `HomeScreen.kt`, `pwa/index.html`):** added one-tap chips in **+ Add a meal** to repeat just yesterday's Breakfast, Lunch, Dinner, or Snack (with Undo snackbar on Android).
- **PWA swipe gestures (`pwa/index.html`, `chalkbites-pwa-v9`):** added touch swipe-left to Delete (with Undo) and swipe-right to Copy on meal cards, removing the inline `✕` and `↻ Copy` buttons.
- Bumped `versionCode = 24`, `versionName = "1.3.0"`.

## v1.4.0: Everyday Micronutrients & Smart Calorie Rebalance
- **Everyday Micronutrients — Totals + Trends (`Meal.kt`, `Backup.kt`, `GeminiClient.kt`, `MacroViewModel.kt`, `HomeScreen.kt`, `TrendsScreen.kt`, `pwa/index.html`):**
  - Tracks **Fiber (g), Sugar (g), Sodium (mg), Sat fat (g), and Potassium (mg)** with a proper Room migration (`v3 → v4`, no destructive fallback) and backward-compatible JSON/CSV backups.
  - Updated Gemini prompts (`estimate`, `readLabel`, `tweakMeal`) to estimate/read all 5 micros.
  - Added a collapsible **Micros (totals)** card on **Today** and a **Micronutrients** daily averages card on **Trends** on both Android and iPhone PWA.
- **Smart Calorie Rebalance (`Settings.kt`, `DayPlan.kt`, `MacroViewModel.kt`, `HomeScreen.kt`, `SettingsScreen.kt`, `pwa/index.html`):**
  - Optional toggle (off by default) under **Me › Goals** with **2-day / 3-day** smoothing window.
  - Smooths yesterday's overage with **`-250 kcal/day` max cap**, **`1,200 kcal` floor**, and **protein protected** (trims carbs/fat proportionally).
  - Shows a subtle dashed banner on **Today** with one-tap **Skip / Re-apply**.
- Bumped `versionCode = 25`, `versionName = "1.4.0"` and PWA cache `chalkbites-pwa-v10`.

## v1.5.0: Photo copy fix, Rolling Smart Rebalance, Micros hints, Meal Combos & PWA parity
- **Fixed copied/repeated meal photo sharing (`MacroViewModel.kt`):** `copyYesterday()`, `copyYesterdaySlot()`, and `duplicateToToday()` now clone `photoPath` and `artPath` via `Photos.copy()` so deleting one copy never wipes the other meal's image.
- **True 2–3 day rolling Smart Rebalance (`DayPlan.kt`, `MacroViewModel.kt`, `HomeScreen.kt`, `pwa/index.html`):** sums overages across the full prior `2–3` day window (`computeRollingRebalance`) so a surplus carries smoothly across the window with `-250/day` cap, `1,200 kcal` floor, and protein protected.
- **Subtle daily reference hints on Micros (`HomeScreen.kt`, `TrendsScreen.kt`, `pwa/index.html`):** added muted reference hints (`~30g` fiber, `<36g` sugar, `<20g` sat fat, `<2,300mg` sodium, `~3,500mg` potassium).
- **Saved Meal Combos (`Settings.kt`, `MacroViewModel.kt`, `HomeScreen.kt`, `pwa/index.html`):** save a named bundle of meals and log the entire combo in one tap (with Undo on Android) right from **+ Add a meal**. No Room DB migration needed (stored in DataStore).
- **PWA photo-estimate Micros parity (`pwa/index.html`, `chalkbites-pwa-v11`):** updated `runEstimateOnReview()` to request and parse all 5 everyday micronutrients.
- Bumped `versionCode = 26`, `versionName = "1.5.0"`.

## v1.6.0: Dedicated Drinks section on Today
- **Separate Drinks section (`MacroViewModel.kt`, `HealthSync.kt`, `LogMealScreen.kt`, `HomeScreen.kt`, `pwa/index.html`):**
  - Added `"Drink"` to meal types (`Breakfast`, `Lunch`, `Dinner`, `Snack`, `Drink`) on both Android and iPhone PWA.
  - Split logged items on **Today** into **Today's meals** (`type != "Drink"`) and a dedicated **Drinks** section right below (`type == "Drink"`) with frosted blur cards, swipe actions, `½×`/`1½×` scaling, and a summary header (`kcal · g P`).
  - Added a quick **`+ Drink`** shortcut inside **+ Add a meal** and included `"Drink"` in **Repeat yesterday's** slot chips.
  - Mapped `"Drink"` to `MealType.MEAL_TYPE_SNACK` in Health Connect sync.
- Bumped `versionCode = 27`, `versionName = "1.6.0"` and PWA cache `chalkbites-pwa-v12`.

## v1.6.1: Contrast & readability overhaul (Android & PWA)
- **Theme contrast tokens (`Theme.kt`, `Components.kt`):**
  - Raised `mute` alpha (`0.66 → 0.78` on light themes, `0.68 → 0.74` on dark themes) so **Kraft** passes WCAG AA (`≥ 4.5:1`) everywhere.
  - Raised card backing alpha slightly (`0.68 → 0.72` light, `0.42 → 0.48` dark) for crisper frosted cards over glowing backgrounds.
  - Added theme-aware `Palette.ok` and `Palette.danger` so status text and "over" calorie indicators stay high-contrast on both light and dark themes.
- **Removed hardcoded default macro colors across Android UI (`HomeScreen.kt`, `LogMealScreen.kt`, `SettingsScreen.kt`, `TrendsScreen.kt`, `OnboardingScreen.kt`, `GoalCalculatorDialog.kt`):** switched `ProteinColor` / `CarbsColor` / `FatColor` / `DangerColor` / `#8BC497` to `p.protein` / `p.carbs` / `p.fat` / `p.danger` / `p.ok` so **Whiteboard**, **Kraft**, and Hero themes stay legible everywhere.
- **Readability bump (`Components.kt`, `HomeScreen.kt`):** raised `10.sp` macro/micro chip labels to `11.sp` and `½×`/`1½×` buttons to `12.sp`.
- **Fixed iPhone PWA frosted cards (`pwa/index.html`, `chalkbites-pwa-v13`):** replaced undefined `--panel` variable in meal/drink cards with `--tab`, aligned `--mute`/`--card` alphas with Android, and made the rebalance banner tint theme-aware.
- Bumped `versionCode = 28`, `versionName = "1.6.1"`.

## v1.7.0: Grouped meal sections & tap-to-expand cards (Android & PWA)
- **Distinct meal slot sections (`HomeScreen.kt`, `pwa/index.html`):**
  - Separated **Breakfast**, **Lunch**, **Dinner**, **Snack**, and **Drinks** into their own clear, collapsible sections on **Today**, each with an item count badge, subtotal (`kcal · g P`), dashed bottom divider, and collapse chevron (`▾`/`▸`).
  - Only populated slots are shown (empty day displays the single empty card).
- **Tap-to-expand meal & drink cards (`HomeScreen.kt`, `pwa/index.html`):**
  - Tapping any meal or drink card expands it inline to reveal time & tags, notes/description, everyday **Micros** chips (`Fiber`, `Sugar`, `Sat fat`, `Sodium`, `Potassium`), the per-item breakdown (`grams`, `kcal`, `P/C/F`), and quick **`½×`**, **`1½×`**, and **`Edit`** buttons.
- Bumped `versionCode = 29`, `versionName = "1.7.0"` and PWA cache `chalkbites-pwa-v14`.











