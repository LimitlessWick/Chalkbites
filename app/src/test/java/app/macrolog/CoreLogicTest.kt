package app.macrolog

import app.macrolog.data.AppSettings
import app.macrolog.data.AppUpdater
import app.macrolog.data.Goals
import app.macrolog.data.MAX_REBALANCE_TRIM
import app.macrolog.data.MIN_KCAL
import app.macrolog.data.Profile
import app.macrolog.data.TrainingSource
import app.macrolog.data.applyRebalanceToGoals
import app.macrolog.data.calculateGoals
import app.macrolog.data.computeRebalance
import app.macrolog.data.computeRollingRebalance
import app.macrolog.data.planFor
import app.macrolog.ui.formatTime12h
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoreLogicTest {
    @Test
    fun formatTime12h_formatsMorningNoonAndEvening() {
        assertEquals("12:00 AM", formatTime12h("00:00"))
        assertEquals("8:05 AM", formatTime12h("08:05"))
        assertEquals("12:00 PM", formatTime12h("12:00"))
        assertEquals("2:30 PM", formatTime12h("14:30"))
        assertEquals("11:59 PM", formatTime12h("23:59"))
        assertEquals("invalid", formatTime12h("invalid"))
    }

    @Test
    fun compareVersions_handlesSemverAndPrefix() {
        assertTrue(AppUpdater.compareVersions("1.2.2", "1.2.1") > 0)
        assertTrue(AppUpdater.compareVersions("v2.0.0", "1.9.9") > 0)
        assertEquals(0, AppUpdater.compareVersions("v1.2.2", "1.2.2"))
        assertTrue(AppUpdater.compareVersions("1.2.0", "1.2.1") < 0)
    }

    @Test
    fun calculateGoals_neverDropsBelowMinimumCalories() {
        val tiny = Profile(sex = "female", age = 50, heightCm = 145.0, weightKg = 42.0, activity = 0, goal = 0, proteinPerLb = 0.7)
        val res = calculateGoals(tiny)
        assertTrue(res.clamped)
        assertTrue(res.rest.kcal >= MIN_KCAL)
        assertTrue(res.training.kcal >= MIN_KCAL)
    }

    @Test
    fun planFor_manualOverrideBeatsWorkoutAndSchedule() {
        val date = LocalDate.of(2026, 12, 26)
        val s = AppSettings(
            schedule = "1111111",
            detectTraining = true,
            overrides = mapOf(date.toString() to false),
        )
        val plan = planFor(s, date, exercised = true, burned = 0.0)
        assertEquals(false, plan.training)
        assertEquals(TrainingSource.Manual, plan.source)
    }

    @Test
    fun planFor_workoutBeatsRestScheduleAndAddsEatBackBonus() {
        val date = LocalDate.of(2026, 12, 26)
        val s = AppSettings(schedule = "0000000", detectTraining = true, eatBack = 50)
        val plan = planFor(s, date, exercised = true, burned = 400.0)
        assertEquals(true, plan.training)
        assertEquals(TrainingSource.Workout, plan.source)
        assertEquals(200, plan.bonusKcal)
        assertEquals(s.trainKcal + 200, plan.goals.kcal)
    }

    @Test
    fun computeRebalance_smoothsOverageAndRespectsCapAndSkip() {
        val date = LocalDate.of(2026, 12, 31)
        val s3 = AppSettings(rebalanceEnabled = true, rebalanceDays = 3)
        val r1 = computeRebalance(s3, date, baseKcal = 2200, yesterdayEaten = 2650, yesterdayGoal = 2200)
        assertEquals(150, r1.trimKcal)
        assertEquals(false, r1.capped)

        val rCap = computeRebalance(s3, date, baseKcal = 2200, yesterdayEaten = 3200, yesterdayGoal = 2200)
        assertEquals(MAX_REBALANCE_TRIM, rCap.trimKcal)
        assertTrue(rCap.capped)

        val sSkip = s3.copy(rebalanceSkippedDates = setOf(date.toString()))
        val rSkip = computeRebalance(sSkip, date, baseKcal = 2200, yesterdayEaten = 2650, yesterdayGoal = 2200)
        assertEquals(0, rSkip.trimKcal)
        assertEquals(150, rSkip.rawTrim)
        assertTrue(rSkip.skipped)
    }

    @Test
    fun computeRebalance_respectsMinKcalFloorAndOffDefault() {
        val date = LocalDate.of(2026, 12, 31)
        val off = computeRebalance(AppSettings(), date, baseKcal = 2200, yesterdayEaten = 2800, yesterdayGoal = 2200)
        assertEquals(0, off.trimKcal)

        val on = AppSettings(rebalanceEnabled = true, rebalanceDays = 2)
        val nearFloor = computeRebalance(on, date, baseKcal = 1300, yesterdayEaten = 1900, yesterdayGoal = 1300)
        assertEquals(100, nearFloor.trimKcal)
        assertTrue(nearFloor.floored)
    }

    @Test
    fun applyRebalanceToGoals_protectsProteinAndTrimsCarbsAndFat() {
        val base = Goals(kcal = 2200, protein = 150, carbs = 220, fat = 70)
        val adj = applyRebalanceToGoals(base, 150)
        assertEquals(2050, adj.kcal)
        assertEquals(150, adj.protein)
        assertTrue(adj.carbs < base.carbs)
        assertTrue(adj.fat < base.fat)
    }

    @Test
    fun computeRollingRebalance_carriesOverageAcrossWindow() {
        val date = LocalDate.of(2027, 1, 1)
        val s3 = AppSettings(rebalanceEnabled = true, rebalanceDays = 3)
        // Day -1 and -2 on target, Day -3 had +450 over -> still trims 150 kcal/day!
        val res = computeRollingRebalance(
            s3, date, baseKcal = 2200,
            priorDays = listOf(2200 to 2200, 2100 to 2200, 2650 to 2200),
        )
        assertEquals(450, res.overage)
        assertEquals(150, res.trimKcal)
    }
}
