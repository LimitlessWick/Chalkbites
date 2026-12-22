package app.macrolog.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.macrolog.MainActivity
import app.macrolog.data.AppDb
import app.macrolog.data.DayTotal
import app.macrolog.data.Goals
import app.macrolog.data.Reminders
import app.macrolog.data.SettingsRepo
import app.macrolog.data.planFor
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private val Board = Color(0xFF233D31)
private val Chalk = Color(0xFFF2EFE6)
private val Mute = Color(0xFFB4C5B9)
private val Track = Color(0xFF305241)
private val Protein = Color(0xFF8EC5FF)
private val Carbs = Color(0xFFFFDF7E)
private val Fat = Color(0xFFFF9C88)
private val OpenParam = ActionParameters.Key<String>(Reminders.EXTRA_OPEN)

/** Home screen widget: today's calories and macros against today's goals. Tap to open the app. */
class ChalkbitesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now()
        val total = AppDb.get(context).meals().totalFor(today.toString())
        val s = SettingsRepo(context).flow.first()
        // The app saves today's Health Connect readings; the widget reuses them rather than asking itself.
        val cached = s.cacheDate == today.toString()
        val plan = planFor(s, today, if (cached) s.cacheExercised else null, if (cached) s.cacheBurned else null)
        provideContent { Content(total, plan.goals, plan.training) }
    }
}

class ChalkbitesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChalkbitesWidget()
}

@Composable
private fun Content(total: DayTotal?, goals: Goals, training: Boolean) {
    val kcal = total?.kcal ?: 0
    val left = goals.kcal - kcal
    Column(
        GlanceModifier.fillMaxSize().cornerRadius(18.dp).background(Board).padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Chalkbites · ${if (training) "Training" else "Rest"}",
                style = TextStyle(color = ColorProvider(Chalk), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                "+ Snap",
                style = TextStyle(color = ColorProvider(Board), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier
                    .cornerRadius(99.dp)
                    .background(Chalk)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable(actionStartActivity<MainActivity>(actionParametersOf(OpenParam to "camera"))),
            )
        }
        Spacer(GlanceModifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("%,d".format(kcal), style = TextStyle(color = ColorProvider(Chalk), fontSize = 28.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.width(6.dp))
            Text(
                "of %,d kcal · %s".format(goals.kcal, if (left >= 0) "%,d left".format(left) else "%,d over".format(-left)),
                style = TextStyle(color = ColorProvider(if (left >= 0) Mute else Fat), fontSize = 13.sp),
                modifier = GlanceModifier.padding(bottom = 4.dp),
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        MacroLine("Protein", total?.protein ?: 0, goals.protein, Protein)
        MacroLine("Carbs", total?.carbs ?: 0, goals.carbs, Carbs)
        MacroLine("Fat", total?.fat ?: 0, goals.fat, Fat)
    }
}

@Composable
private fun MacroLine(label: String, value: Int, goal: Int, color: Color) {
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = TextStyle(color = ColorProvider(Mute), fontSize = 12.sp), modifier = GlanceModifier.width(52.dp))
        LinearProgressIndicator(
            progress = if (goal > 0) (value.toFloat() / goal).coerceIn(0f, 1f) else 0f,
            modifier = GlanceModifier.defaultWeight().height(6.dp),
            color = ColorProvider(color),
            backgroundColor = ColorProvider(Track),
        )
        Spacer(GlanceModifier.width(8.dp))
        Text("$value/$goal g", style = TextStyle(color = ColorProvider(Chalk), fontSize = 12.sp))
    }
}
