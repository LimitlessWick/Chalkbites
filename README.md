# Chalkbites (Android)

**Building with Antigravity?** Start with `ANTIGRAVITY.md`: setup, first build, the redesign in `docs/REDESIGN.md`, and a signed APK.

A personal macro counter on a chalkboard. Snap or pick a photo of a meal, add a description and quick context
(Homemade, Olive oil, Half portion…), and Claude estimates calories, protein, carbs and fat per item.
Edit anything, choose the portion you ate, and add it to your day.

Each photo is redrawn by Claude as a colored-chalk drawing on the board, and that drawing is what the app shows. The real photo is still what's used for the estimate.
Turn it off under Settings › Show photos as illustrations.

**Health Connect:** in Settings, tap **Connect** under Health Connect and allow access. Every
meal you log is then written to Health Connect as a nutrition record (name, meal type, time, calories,
protein, carbs, fat), and your existing meals are synced once. Deleting a meal removes its record;
Undo puts it back. Reading calories burned, workouts and weight is optional. On Android 13 and below, install the Health Connect app from the Play Store first.

Kotlin + Jetpack Compose · Room (meals on the device) · DataStore (goals and key) · OkHttp → Claude API.

## Run it (Antigravity or Android Studio)

From a terminal with the Android SDK installed (`ANDROID_HOME` set): `./gradlew assembleDebug`, then
`adb install -r app/build/outputs/apk/debug/app-debug.apk`. Or open the folder in Android Studio and press Run.

## Run it in Android Studio

1. Install Android Studio (any recent version) and open this folder with **File › Open**.
2. Let Gradle sync. If Studio offers to update the Android Gradle Plugin or Kotlin, accepting is fine.
3. Plug in your phone with USB debugging on (or start an emulator) and press **Run**.
4. In the app, tap the gear icon, paste your Claude API key and set your daily goals.

Get an API key at https://console.anthropic.com → API Keys (needs billing set up). Each estimate is
one Messages API call with your photo(s), billed to that key.

## Features

- **Log a meal** from photos and a description; Claude estimates each item, redraws the photo in chalk.
- **Edit any meal**: tap it on the home screen to change items, portion, time or type, or re-estimate.
- **Barcode scanning**: the scan button (on the photo or under the items) reads a packaged food's barcode with
  Google's scanner and adds one serving from Open Food Facts. Needs Google Play services; no camera permission.
- **Favorites and quick add**: tap the star while logging to save a meal. The lightning button on the home
  screen re-logs a favorite or any meal from the last two weeks in one tap.
- **Training and rest days**: separate goals for each. Pick your usual gym days in Settings, switch any day
  on the home screen, and optionally count any workout in Health Connect (e.g. from your gym tracker) as a
  training day.
- **Calories burned**: with Health Connect read access, active calories burned can be added to the day's
  goal (off, half or all; the extra goes to carbs).
- **Trends**: week or month of calories against each day's goal, average macros, days on target, your
  logging streak, and your weight from Health Connect.
- **What should I eat?**: a button under today's rings asks Claude for meals that fit what's left of your
  calories and macros, using your favorites and anything you type ("I have eggs and rice"). Log one in a tap.
- **Goal calculator**: Settings › Calculate my goals works out rest- and training-day targets from your age,
  height, weight (filled in from Health Connect if available), activity, aim and protein per lb
  (Mifflin-St Jeor; never below 1,200 kcal).
- **Meal reminders**: optional nudges for breakfast, lunch and dinner at times you pick, sent only if that
  meal isn't logged yet. Tapping one opens straight to logging.
- **First-run setup**: a short welcome flow for the API key, goals, gym days, Health Connect and reminders.
- **Backup and restore**: Settings › Backup saves meals, favorites, drawings and settings to a JSON file you
  can keep anywhere and restore on a new phone (photos and the API key are left out). Also exports CSV.
- **Swipe to delete**: swipe a meal left to delete it, with Undo.
- **Nutrition label scan**: the label button (on the photo, under the meal, or "+ Label" in the item list)
  takes or picks a photo of a nutrition facts label. Claude reads the per-serving numbers and adds the food
  as an item; change the grams to match what you ate. The label photo isn't kept.
- **Weekly check-in**: at the top of Trends, Claude reviews your last week (calories and protein against each
  day's goal, training days, workouts, weigh-ins) and gives wins, focus points and, only when the data
  supports it, suggested new goals you can apply in one tap (kept within 10% and never under 1,200 kcal).
  An optional Sunday reminder (Settings › Meal reminders) opens it.
- **Foldable friendly**: on an unfolded foldable, a tablet or in landscape, screens switch to two panes
  (today's numbers beside the meal list; the photo beside the form, like the original design; charts side by
  side; Settings in two columns). Half-folded like a book, the split sits on the hinge. Half-folded in
  tabletop mode, the meal picture or today's rings sit above the hinge and the form or list below it.
  Folding or unfolding mid-meal keeps everything you've entered.
- **Home screen widget**: today's calories and macros on your home screen. Long-press the home screen ›
  Widgets › Chalkbites.

## Where things are

| File | What it does |
| --- | --- |
| `ai/ClaudeClient.kt` | Builds the request (photos + prompt), calls `api.anthropic.com/v1/messages`, parses the JSON estimate |
| `ai/ClaudeClient.kt` → `illustrationPrompt` | The house style for the generated illustrations. Edit colors and rules here |
| `MacroViewModel.kt` | Day selection, composer state, estimate editing, saving meals |
| `data/Meal.kt` | Room database: one row per logged meal, items stored as JSON |
| `data/HealthSync.kt` | Writes meals to Health Connect; reads calories burned, workouts and weight |
| `data/DayPlan.kt` | Works out each day's goals: training or rest, plus calories burned |
| `data/FoodLookup.kt` | Barcode lookup in Open Food Facts |
| `data/GoalCalculator.kt` | Goal calculator math |
| `data/Reminders.kt` | Meal reminder alarms and notifications |
| `data/Backup.kt` | Backup, restore and CSV export |
| `ui/Adaptive.kt` | Foldable postures and the two-pane / top-bottom layouts |
| `ui/OnboardingScreen.kt` | First-run setup |
| `ui/TrendsScreen.kt` | Charts, averages, streak, weight |
| `widget/ChalkbitesWidget.kt` | The home screen widget |
| `PrivacyActivity.kt` | The "how we use your data" screen Health Connect requires |
| `data/Settings.kt` | API key, model and daily goals |
| `data/Photos.kt` | Copies photos into app storage, upright and resized to 1280 px |
| `ui/HomeScreen.kt` | Calorie ring, macro bars, day switcher, meal list (delete with Undo) |
| `ui/LogMealScreen.kt` | The photo + description composer and the editable estimate |
| `ui/SettingsScreen.kt` | Goals and API settings |

To change how Claude estimates (e.g. add new quick-context chips), edit `CONTEXT_TAGS` in
`MacroViewModel.kt` and the prompt in `ClaudeClient.kt`.

## Notes

- The key is kept in the app's private storage and sent only to api.anthropic.com. That's fine for an
  app on your own phone; don't ship it to other people this way. They'd need their own key, or a small
  backend that holds yours.
- Meals and photos stay on the phone. Uninstalling the app deletes them.
