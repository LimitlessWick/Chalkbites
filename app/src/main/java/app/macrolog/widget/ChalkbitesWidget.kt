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
import app.macrolog.ui.ChalkThemeSpec
import app.macrolog.ui.themeById
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private val OpenParam = ActionParameters.Key<String>(Reminders.EXTRA_OPEN)

/** Home screen widget: matches the user's active Chalked theme and OLED Black mode. */
class ChalkbitesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now()
        val total = AppDb.get(context).meals().totalFor(today.toString())
        val s = SettingsRepo(context).flow.first()
        val cached = s.cacheDate == today.toString()
        val plan = planFor(s, today, if (cached) s.cacheExercised else null, if (cached) s.cacheBurned else null)
        val theme = themeById(s.themeId)
        provideContent { Content(total, plan.goals, plan.training, theme, s.oledBlack && !theme.isLight) }
    }
}

class ChalkbitesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChalkbitesWidget()
}

@Composable
private fun Content(total: DayTotal?, goals: Goals, training: Boolean, theme: ChalkThemeSpec, oled: Boolean) {
    val bg = if (oled) Color.Black else theme.board
    val chalk = theme.chalk
    val mute = chalk.copy(alpha = 0.68f)
    val track = chalk.copy(alpha = 0.14f)
    val btnInk = if (theme.isLight) Color.White else theme.board
    val kcal = total?.kcal ?: 0
    val left = goals.kcal - kcal

    Column(
        GlanceModifier.fillMaxSize().cornerRadius(18.dp).background(bg).padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Chalkbites · ${if (training) "Training" else "Rest"}",
                style = TextStyle(color = ColorProvider(chalk), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                "+ Snap",
                style = TextStyle(color = ColorProvider(btnInk), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier
                    .cornerRadius(99.dp)
                    .background(theme.yellow)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable(actionStartActivity<MainActivity>(actionParametersOf(OpenParam to "camera"))),
            )
        }
        Spacer(GlanceModifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "%,d".format(if (left >= 0) left else -left),
                style = TextStyle(color = ColorProvider(if (left >= 0) chalk else theme.pink), fontSize = 28.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(GlanceModifier.width(6.dp))
            Text(
                "%s of %,d kcal".format(if (left >= 0) "left" else "over", goals.kcal),
                style = TextStyle(color = ColorProvider(mute), fontSize = 13.sp),
                modifier = GlanceModifier.padding(bottom = 4.dp),
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        MacroLine("Protein", total?.protein ?: 0, goals.protein, theme.blue, chalk, mute, track)
        MacroLine("Carbs", total?.carbs ?: 0, goals.carbs, theme.yellow, chalk, mute, track)
        MacroLine("Fat", total?.fat ?: 0, goals.fat, theme.pink, chalk, mute, track)
    }
}

@Composable
private fun MacroLine(label: String, value: Int, goal: Int, color: Color, chalk: Color, mute: Color, track: Color) {
    Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = TextStyle(color = ColorProvider(mute), fontSize = 12.sp), modifier = GlanceModifier.width(52.dp))
        LinearProgressIndicator(
            progress = if (goal > 0) (value.toFloat() / goal).coerceIn(0f, 1f) else 0f,
            modifier = GlanceModifier.defaultWeight().height(6.dp),
            color = ColorProvider(color),
            backgroundColor = ColorProvider(track),
        )
        Spacer(GlanceModifier.width(8.dp))
        Text("$value/$goal g", style = TextStyle(color = ColorProvider(chalk), fontSize = 12.sp))
    }
}
