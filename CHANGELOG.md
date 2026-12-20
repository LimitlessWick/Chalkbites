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



