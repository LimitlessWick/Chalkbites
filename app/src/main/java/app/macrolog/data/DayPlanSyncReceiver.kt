package app.macrolog.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import app.macrolog.widget.ChalkbitesWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Direct schedule bridge from Chalked (or another workout app) to Chalkbites.
 *
 * Broadcast action: "app.macrolog.SET_DAY_PLAN"
 * Extras:
 *   - "date" (String, optional): ISO date "YYYY-MM-DD" (defaults to today)
 *   - "training" (Boolean): true = Training day, false = Rest day
 *   - "clear" (Boolean, optional): true = revert day back to automatic (Health Connect + schedule)
 */
class DayPlanSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SET_DAY_PLAN) return
        val dateStr = intent.getStringExtra(EXTRA_DATE)
        val date = runCatching {
            if (dateStr.isNullOrBlank()) LocalDate.now() else LocalDate.parse(dateStr)
        }.getOrDefault(LocalDate.now())
        val clear = intent.getBooleanExtra(EXTRA_CLEAR, false)
        val training = if (clear) null else intent.getBooleanExtra(EXTRA_TRAINING, true)

        val pending = goAsync()
        val repo = SettingsRepo(context.applicationContext)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.setOverride(date, training)
                runCatching { ChalkbitesWidget().updateAll(context.applicationContext) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SET_DAY_PLAN = "app.macrolog.SET_DAY_PLAN"
        const val EXTRA_DATE = "date"
        const val EXTRA_TRAINING = "training"
        const val EXTRA_CLEAR = "clear"
    }
}
