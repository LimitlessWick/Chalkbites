# Chalkbites (Android)

A personal macro counter on a chalkboard. Snap or pick a photo of a meal, speak or type a description with quick context chips (*Homemade, Olive oil, Half portion…*), and **Gemini AI** estimates calories, protein, carbs, and fat per item. Edit anything, choose the portion you ate, and log it to your day.

Each photo can also be redrawn by Gemini AI as a colored-chalk SVG drawing on the board (toggle under **Me › Gemini AI › Show photos as chalk drawings**).

**Health Connect & Chalked sync:** connect Health Connect under **Me › Health Connect** to write logged meals as nutrition records and read workouts, active calories burned, and weight. Any workout logged by **Chalked** automatically switches that day to **Training day** goals. For *planned* schedule swaps before a workout happens, see [`docs/CHALKED_SYNC.md`](docs/CHALKED_SYNC.md).

**Tech stack:** Kotlin · Jetpack Compose · Room (local meals) · DataStore (goals, chips & API key) · OkHttp → Google Gemini API (`gemini-3.5-flash-lite` / `gemini-3.8-flash`) · Health Connect · Glance widget · GitHub Actions auto-releases.

## Download & auto-updates

- Latest signed APK: **[Releases](https://github.com/LimitlessWick/Chalkbites/releases/latest)**
- Updates install in place from inside the app via **Me › Backup & more › Check for updates** (or the quiet launch banner when a new version is published).
- Pushing any `v*` tag triggers [`.github/workflows/release.yml`](.github/workflows/release.yml) to build, sign, verify, and attach the APK automatically.

## Setup

1. Install the latest signed APK from GitHub Releases.
2. Open **Chalkbites** and paste your **Google Gemini API key** from [aistudio.google.com/apikey](https://aistudio.google.com/apikey) (supports both new `AQ.` auth keys and restricted `AIza` keys; sent via the `x-goog-api-key` header).
3. Tap **Test & save** to verify the key and model immediately.
4. Set your rest-day and training-day goals (or use **Calculate my goals**).

## Features

- **3-tab redesign:** **Today**, **Trends**, and **Me** (bottom bar on phone; `NavigationRail` + non-scrolling **Today** two-pane layout on unfolded foldables).
- **Direct `+` Add sheet:** **Snap a photo** (auto-estimates with Gemini AI), **Scan barcode**, **Describe it** (with **Speak** voice dictation), **Favorites & live history search**, **+ Quick macros**, **Copy yesterday**, and **What should I eat?**.
- **Edit any meal:** tap a row to adjust items (collapsible editor), grams (auto-scales macros), portion (`½×`, `1×`, `1½×`, `2×`), 12-hour AM/PM time, meal type, **Copy to today**, or swipe left to delete with Undo.
- **Nutrition label scan:** Gemini AI reads per-serving macros straight off a package label photo.
- **Trends & shareable summary:** Week/Month charts, streak, on-target count, Gemini **Weekly check-in**, weight trend from Health Connect, and one-tap **Share** chalkboard PNG summary card.
- **Custom quick-context chips:** edit, add, or reset chips under **Me › Backup & more**.
- **App shortcuts:** long-press the **CB Monogram** home-screen icon for **Snap meal** or **Scan barcode**.
- **Home-screen widget:** today's calories and macros with a quick **`+ Snap`** button.
- **Backup & restore:** export/restore JSON (meals, favorites, drawings, settings; API key excluded) or export CSV.

## Where things are

| File | What it does |
| --- | --- |
| `ai/GeminiClient.kt` | Calls Google Gemini `generateContent` (`x-goog-api-key`), parses estimates, labels, suggestions, check-ins, and chalk SVG drawings |
| `MacroViewModel.kt` | Day plan, composer, auto-estimate, search, quick macros, copy helpers, Gemini connection test |
| `data/Meal.kt` | Room database (meals, favorites, search queries) |
| `data/Settings.kt` | DataStore prefs: Gemini key/model (`gemini-3.5-flash-lite` default), goals, schedule, custom `contextTags`, reminders, backup date |
| `data/AppUpdater.kt` | GitHub Releases checker, APK downloader, and `FileProvider` in-place installer |
| `data/DayPlanSyncReceiver.kt` | Broadcast bridge (`app.macrolog.SET_DAY_PLAN`) for planned training/rest swaps from Chalked |
| `data/HealthSync.kt` | Health Connect nutrition writes and workout/calories/weight reads |
| `ui/HomeScreen.kt` | **Today** tab, ring, macro bars, meal list, Add sheet, Quick macros, search |
| `ui/LogMealScreen.kt` | Camera, barcode, label, voice dictation, collapsible item editor, Copy to today |
| `ui/TrendsScreen.kt` & `ui/ShareSummary.kt` | Charts, Weekly check-in, goal reason, shareable `1080×1080` chalk PNG |
| `ui/SettingsScreen.kt` | Compact 6-row **Me** menu (focused sub-screens on phone, two-pane unfolded) |
| `widget/ChalkbitesWidget.kt` | Home-screen Glance widget with quick **`+ Snap`** button |

## Building locally

With JDK 17+ and Android SDK (`ANDROID_HOME` or `local.properties`):

```bash
./gradlew assembleDebug
./gradlew assembleRelease   # reads gitignored keystore.properties if present
```

Never commit your Gemini API key, `chalkbites-release.jks`, or `keystore.properties`.
