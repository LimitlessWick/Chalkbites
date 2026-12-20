# Chalkbites redesign: simpler layout

The approved prototype: https://claude.ai/artifact/1gfsid15Nn2X2tHtdZRAeV (phone, 390 × 844).
Same chalkboard look, same features. Only the layout and navigation get simpler. **Nothing is removed**:
things move behind one tap. Keep every existing ViewModel function and data class. This is a UI change.

## Look (unchanged)

Board `#233D31`, panels `#284536` with a 1.5 dp chalk outline `rgba(242,239,230,.45)`, chalk ink `#F2EFE6`,
muted `#B4C5B9`, track `#305241`, tab bar `#1E3529`. Protein `#8EC5FF`, carbs `#FFDF7E`, fat `#FF9C88`.
Fonts: Patrick Hand (body), Cabin Sketch Bold (titles and big numbers). Already in `ui/Theme.kt`.

## 1. Navigation: three tabs

A bottom tab bar (height 72 dp, `#1E3529`, top border chalk at 30%) with **Today**, **Trends** and **Me**.
The selected tab has chalk ink plus a short yellow bar above the label; the others are muted.

- Remove the Trends and Settings icon buttons from the home header, and the two floating buttons
  (Log meal and the lightning Quick add).
- `MainActivity.App`: replace the `Screen` enum's Home/Trends/Settings with the three tabs. The meal
  editor (`LogMealScreen`) and first-run setup stay full-screen, over the tabs.
- Back from Trends or Me goes to Today.
- Wide or unfolded screens: use a `NavigationRail` on the left in place of the bottom bar, and keep
  the existing two-pane layouts (`ui/Adaptive.kt`).

## 2. Today (was HomeScreen)

Top to bottom:
1. "Today" in Cabin Sketch 30 sp on the left. The date on the right, muted. Day arrows: a swipe left or
   right on the header, plus tapping the date to open a date picker (no arrow buttons).
2. **One big ring**, about 230 dp, centered. Inside it: calories **left** as the big number (Cabin Sketch
   46 sp; "420 over" in fat color when over), "kcal left of 2,500" muted, and the **Training day / Rest
   day chip**. Tapping the chip calls `vm.toggleTraining()`. Filled chalk means training; outline means rest.
3. **Three macro bars in a row** (a three-column grid): label in the macro's color, an 8 dp bar, then
   "70 / 170g" muted.
4. "Meals", then the meal rows (as now: chalk drawing thumbnail, name, type · time, kcal). Tap a row to
   edit it, swipe left to delete it, with Undo. The list scrolls; leave 90 dp at the bottom for the + button.
5. **One round + button**, 68 dp, chalk filled, centered, floating 20 dp above the tab bar. It opens the
   Add sheet.

Move off Today: the "why these goals" line and the calories-burned line go to Trends. The "What should
I eat?" button moves into the Add sheet.

## 3. Add sheet (new; ModalBottomSheet)

"Add a meal" in Cabin Sketch 26 sp, then:
- **Snap a photo**: a full-width, chalk-filled button (76 dp tall) with a camera icon and the line "Claude
  counts it and draws it in chalk". It opens the camera straight away (existing `takePhoto()` flow), then
  goes to Review.
- A row of three outline tiles (84 dp tall):
  - **Favorites**: opens the existing Quick add list (favorites + recent). A tap logs it, as now.
  - **Scan package**: opens the barcode scanner. Add a "Scan a label instead" button in a small dialog
    after a failed or cancelled scan; it runs the existing label flow (`vm.readLabel`). Copy under the
    tiles: "Scan reads a barcode or a nutrition label, whichever it sees."
  - **Describe it**: opens Review with the description field focused and no photo, so the person
    types, then taps Estimate.
- A text button at the bottom: **Not sure? What should I eat?**, which opens the existing suggestion sheet.
- Also keep "Choose from gallery" as a small text button under Snap a photo.

## 4. Review (was LogMealScreen; simplified)

This screen appears after a photo, a scan or Describe it. Also used to edit a meal.
1. Top row: **Cancel** (discards, as `vm.discardMeal()`) on the left, and an auto-filled chip on the right:
   "Dinner · 6:20 PM" from `guessMealType()` and now. Tapping the chip opens a small sheet with the meal type
   segmented control and date and time pickers (the old controls, moved).
2. The **chalk drawing** (or the photo while it draws, with the existing "Drawing your meal…" state),
   about 236 dp, centered. Extra photos and the add-photo button go in a thin row under it, only when
   there's more than one photo.
3. The meal name (editable, 22 sp), the **big kcal number** (Cabin Sketch 44 sp) and one line of three
   colored macro values.
4. The **portion** control (½×, 1×, 1½×, 2×) as one pill row.
5. A text button "**4 items · tap to check or edit**" that expands the existing item editor (names, grams,
   kcal, P, C, F; + Add item; + Barcode; + Label). Collapsed by default.
6. A text button "**Add details**" that expands the description, the quick context chips and the
   favorite star. Collapsed by default; expanded automatically for Describe it.
7. A flexible gap, then a full-width **Save** button (56 dp, chalk filled). In edit mode, "Save changes",
   with a small "Delete meal" text button above it.
- Estimating runs automatically once the photo is in (no Upload button). Re-estimate sits in the
  "Add details" area.
- While estimating, show the board with a dashed chalk plate and "Counting and drawing your meal…".

## 5. Trends (mostly as now)

"This week" title with the Week/Month toggle, three stat tiles (Avg calories, On target, Streak), the
calorie chart, then the **Weekly check-in** card. Below it, moved from Today: today's goal reason (for example
"Training goals · workout found in Health Connect") and the calories-burned line, then Average macros and
Weight as now.

## 6. Me (was SettingsScreen)

A short list of rows (56 dp, title plus one muted summary line, chevron), each opening its own small screen or
sheet with the existing controls:
- **Goals**: "Rest 2,200 · Training 2,500 kcal". The rest and training fields plus Calculate my goals.
- **Gym days**: "Mon, Wed, Fri · workouts count too". The weekday chips and the workouts switch, plus
  the calories-burned (eat back) setting.
- **Reminders**: "Lunch 2:00 PM · Sunday check-in". The reminder rows.
- **Health Connect**: "Connected" or "Not connected". The existing card.
- **Backup**: "Last backed up Dec 14" (store the date when a backup is written). Back up, Restore, CSV.
- **Advanced**: "Claude key, units, drawings, chips". The API key and model, the weight unit, the chalk
  drawings switch, and the quick context chips editor (move the chips list into settings; it's currently a
  constant, `CONTEXT_TAGS`).

## Done when

- The three tabs work on phone, unfolded and tabletop.
- + → Snap a photo → Review → Save logs a meal in three taps, plus the shutter.
- Every feature that existed before is still reachable.
- The app builds with `./gradlew assembleDebug` with no errors.
