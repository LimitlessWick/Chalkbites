package app.macrolog.data

import kotlin.math.roundToInt

data class ActivityLevel(val label: String, val detail: String, val factor: Double)
data class GoalOption(val label: String, val kcalPerDay: Int)

val ACTIVITY_LEVELS = listOf(
    ActivityLevel("Mostly sitting", "Desk job, little exercise", 1.2),
    ActivityLevel("Lightly active", "Exercise 1-3 days a week", 1.375),
    ActivityLevel("Active", "Exercise 3-5 days a week", 1.55),
    ActivityLevel("Very active", "Hard exercise 6-7 days a week", 1.725),
)

val GOAL_OPTIONS = listOf(
    GoalOption("Lose about 1 lb (0.45 kg) a week", -500),
    GoalOption("Lose about 0.5 lb (0.25 kg) a week", -250),
    GoalOption("Maintain my weight", 0),
    GoalOption("Gain about 0.5 lb (0.25 kg) a week", 250),
)

/** Calories are never set below this, whatever the inputs. */
const val MIN_KCAL = 1200

data class GoalResult(
    val bmr: Int,
    val maintenance: Int,
    val rest: Goals,
    val training: Goals,
    val clamped: Boolean,
)

/**
 * Mifflin-St Jeor resting burn x activity = maintenance calories, then the goal's daily change.
 * Training days get 200 kcal more and rest days 100 less, which keeps a week of 3-4 gym days near the target.
 * Protein comes from body weight; fat is 27% of calories; carbs fill the rest.
 */
fun calculateGoals(p: Profile): GoalResult {
    val bmr = 10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.sex == "female") -161 else 5
    val maintenance = bmr * ACTIVITY_LEVELS[p.activity.coerceIn(ACTIVITY_LEVELS.indices)].factor
    val target = maintenance + GOAL_OPTIONS[p.goal.coerceIn(GOAL_OPTIONS.indices)].kcalPerDay
    val protein = p.weightKg * 2.20462 * p.proteinPerLb
    var clamped = false

    fun goals(kcalRaw: Double): Goals {
        var kcal = kcalRaw
        if (kcal < MIN_KCAL) { kcal = MIN_KCAL.toDouble(); clamped = true }
        val fat = kcal * 0.27 / 9
        val carbs = ((kcal - protein * 4 - fat * 9) / 4).coerceAtLeast(50.0)
        return Goals((kcal / 10).roundToInt() * 10, protein.roundToInt(), carbs.roundToInt(), fat.roundToInt())
    }

    val rest = goals(target - 100)
    val training = goals(target + 200)
    return GoalResult(bmr.roundToInt(), maintenance.roundToInt(), rest, training, clamped)
}
