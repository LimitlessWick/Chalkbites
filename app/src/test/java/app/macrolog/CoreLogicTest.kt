package app.macrolog

import app.macrolog.data.AppSettings
import app.macrolog.data.AppUpdater
import app.macrolog.data.MIN_KCAL
import app.macrolog.data.Profile
import app.macrolog.data.TrainingSource
import app.macrolog.data.calculateGoals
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
}
