# Chalked → Chalkbites Planned Schedule Sync

Chalkbites already includes [`DayPlanSyncReceiver`](../app/src/main/java/app/macrolog/data/DayPlanSyncReceiver.kt), registered for action `app.macrolog.SET_DAY_PLAN`.

## 1. Add `ChalkbitesSync.kt` to Chalked (`app/src/main/java/com/chalked/app/ChalkbitesSync.kt`)

```kotlin
package com.chalked.app

import android.content.Context
import android.content.Intent

/** Sends planned training/rest day updates directly to Chalkbites. */
object ChalkbitesSync {
    private const val TARGET_PKG = "app.macrolog"
    private const val ACTION_SET_DAY_PLAN = "app.macrolog.SET_DAY_PLAN"

    fun sendDayPlan(
        context: Context,
        dateIso: String? = null, // "YYYY-MM-DD", null = today
        training: Boolean = true,
        clear: Boolean = false,
    ) {
        val intent = Intent(ACTION_SET_DAY_PLAN).apply {
            setPackage(TARGET_PKG)
            if (!dateIso.isNullOrBlank()) putExtra("date", dateIso)
            putExtra("training", training)
            putExtra("clear", clear)
        }
        context.sendBroadcast(intent)
    }
}
```

## 2. Call it from Chalked's `MainActivity.kt`

- After `HealthConnectManager.syncWorkout(this@MainActivity, workoutJson)` succeeds:
  ```kotlin
  ChalkbitesSync.sendDayPlan(this@MainActivity, training = true)
  ```
- Whenever the user swaps a day to a planned rest day:
  ```kotlin
  ChalkbitesSync.sendDayPlan(this@MainActivity, dateIso = "2026-12-21", training = false)
  ```
- To revert a day back to automatic (Health Connect + weekly schedule):
  ```kotlin
  ChalkbitesSync.sendDayPlan(this@MainActivity, dateIso = "2026-12-21", clear = true)
  ```

## 3. Quick test via ADB

```bash
adb shell am broadcast -a app.macrolog.SET_DAY_PLAN -p app.macrolog --ez training true
adb shell am broadcast -a app.macrolog.SET_DAY_PLAN -p app.macrolog --ez training false
```
