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

const val MAX_REBALANCE_TRIM = 250

/** Result of smoothing yesterday's calorie overage over 2–3 days. */
data class RebalanceInfo(
    val trimKcal: Int = 0,
    val rawTrim: Int = 0,
    val days: Int = 3,
    val overage: Int = 0,
    val capped: Boolean = false,
    val floored: Boolean = false,
    val skipped: Boolean = false,
)

/**
 * Computes a gentle daily calorie trim from the rolling [s.rebalanceDays] (2 or 3) prior days.
 * Each day `i` in `1..window` with a calorie overage contributes `overage / window` kcal,
 * so e.g. a +450 kcal Friday smoothly carries -150/day across Saturday, Sunday, and Monday.
 * Capped at [MAX_REBALANCE_TRIM] kcal/day and never pushes calories below [MIN_KCAL] (1200 kcal).
 */
fun computeRollingRebalance(
    s: AppSettings,
    date: LocalDate,
    baseKcal: Int,
    priorDays: List<Pair<Int, Int>>,
): RebalanceInfo {
    val window = s.rebalanceDays.coerceIn(2, 3)
    if (!s.rebalanceEnabled || priorDays.isEmpty()) {
        return RebalanceInfo(days = window)
    }
    val relevant = priorDays.take(window)
    val totalOverage = relevant.sumOf { (eaten, goal) -> (eaten - goal).coerceAtLeast(0) }
    if (totalOverage <= 0) return RebalanceInfo(days = window)
    val skipped = date.toString() in s.rebalanceSkippedDates
    val raw = (totalOverage.toDouble() / window).roundToInt()
    val afterCap = raw.coerceAtMost(MAX_REBALANCE_TRIM)
    val capped = raw > MAX_REBALANCE_TRIM
    val maxAllowed = (baseKcal - MIN_KCAL).coerceAtLeast(0)
    val applied = afterCap.coerceAtMost(maxAllowed)
    val floored = afterCap > maxAllowed
    return RebalanceInfo(
        trimKcal = if (skipped) 0 else applied,
        rawTrim = applied,
        days = window,
        overage = totalOverage,
        capped = capped,
        floored = floored,
        skipped = skipped,
    )
}

/** Single-day convenience wrapper delegating to [computeRollingRebalance]. */
fun computeRebalance(
    s: AppSettings,
    date: LocalDate,
    baseKcal: Int,
    yesterdayEaten: Int?,
    yesterdayGoal: Int?,
): RebalanceInfo = if (yesterdayEaten == null || yesterdayGoal == null) {
    RebalanceInfo(days = s.rebalanceDays.coerceIn(2, 3))
} else {
    computeRollingRebalance(s, date, baseKcal, listOf(yesterdayEaten to yesterdayGoal))
}

/** Trims [trimKcal] proportionally from carbs and fat only, keeping protein intact. */
fun applyRebalanceToGoals(base: Goals, trimKcal: Int): Goals {
    if (trimKcal <= 0) return base
    val carbKcal = base.carbs * 4.0
    val fatKcal = base.fat * 9.0
    val total = (carbKcal + fatKcal).coerceAtLeast(1.0)
    val cutCarbKcal = (trimKcal * (carbKcal / total)).roundToInt()
    val cutFatKcal = trimKcal - cutCarbKcal
    return base.copy(
        kcal = (base.kcal - trimKcal).coerceAtLeast(MIN_KCAL),
        carbs = (base.carbs - (cutCarbKcal / 4.0).roundToInt()).coerceAtLeast(0),
        fat = (base.fat - (cutFatKcal / 9.0).roundToInt()).coerceAtLeast(0),
    )
}
