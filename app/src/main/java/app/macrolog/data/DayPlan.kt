package app.macrolog.data

import java.time.LocalDate
import kotlin.math.roundToInt

enum class TrainingSource { Manual, Workout, Schedule }

/** What a day's targets are, and why. */
data class DayPlan(
    val training: Boolean,
    val source: TrainingSource,
    val burned: Double?,
    val base: Goals,
    val goals: Goals,
    val bonusKcal: Int,
)

/**
 * Training or rest: a day you switched by hand wins, then a Health Connect workout (if that option is on),
 * then your weekly schedule. Calories burned are added to the calorie goal at the eat-back share you chose,
 * with the extra going to carbs.
 */
fun planFor(s: AppSettings, date: LocalDate, exercised: Boolean?, burned: Double?): DayPlan {
    val manual = s.overrides[date.toString()]
    val (training, source) = when {
        manual != null -> manual to TrainingSource.Manual
        s.detectTraining && exercised == true -> true to TrainingSource.Workout
        else -> s.scheduledTraining(date) to TrainingSource.Schedule
    }
    val base = if (training) s.training else s.rest
    val bonus = ((burned ?: 0.0) * s.eatBack / 100.0).roundToInt().coerceAtLeast(0)
    val goals = if (bonus > 0) base.copy(kcal = base.kcal + bonus, carbs = base.carbs + bonus / 4) else base
    return DayPlan(training, source, burned, base, goals, bonus)
}

/** The automatic answer for a day, ignoring any manual switch. */
fun automaticTraining(s: AppSettings, date: LocalDate, exercised: Boolean?) =
    (s.detectTraining && exercised == true) || s.scheduledTraining(date)
