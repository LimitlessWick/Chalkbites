package app.macrolog.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
val GEMINI_MODELS = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash")
val DEFAULT_CONTEXT_TAGS = listOf("Homemade", "No added sugar", "Olive oil", "Half portion", "Restaurant meal")

data class Goals(val kcal: Int, val protein: Int, val carbs: Int, val fat: Int)

/** A daily nudge to log a meal, sent only if that meal type isn't logged yet. */
@Serializable
data class Reminder(val type: String, val on: Boolean, val time: String)

val DEFAULT_REMINDERS = listOf(
    Reminder("Breakfast", false, "10:00"),
    Reminder("Lunch", false, "14:00"),
    Reminder("Dinner", false, "20:00"),
    Reminder(CHECKIN, false, "18:00"),
)

/** The weekly check-in reminder (Sundays) lives with the meal reminders. */
const val CHECKIN = "Check-in"

fun reminderLabel(type: String) = if (type == CHECKIN) "Sunday check-in" else type

/** What the goal calculator asked, kept so it starts where you left it. */
@Serializable
data class Profile(
    val sex: String = "male",          // "male" / "female" (for the BMR formula)
    val age: Int = 30,
    val heightCm: Double = 175.0,
    val weightKg: Double = 80.0,
    val activity: Int = 2,             // index into ACTIVITY_LEVELS
    val goal: Int = 2,                 // index into GOAL_OPTIONS (2 = maintain)
    val proteinPerLb: Double = 0.8,
)

@Serializable
data class ComboMeal(
    val name: String,
    val type: String = "Meal",
    val kcal: Int = 0,
    val protein: Int = 0,
    val carbs: Int = 0,
    val fat: Int = 0,
    val fiber: Int = 0,
    val sugar: Int = 0,
    val sodium: Int = 0,
    val satFat: Int = 0,
    val potassium: Int = 0,
    val itemsJson: String = "[]",
)

@Serializable
data class MealCombo(
    val id: String,
    val name: String,
    val meals: List<ComboMeal> = emptyList(),
) {
    val totalKcal get() = meals.sumOf { it.kcal }
    val totalProtein get() = meals.sumOf { it.protein }
}

data class AppSettings(
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL,
    // rest-day goals
    val kcal: Int = 2200,
    val protein: Int = 150,
    val carbs: Int = 220,
    val fat: Int = 70,
    // training-day goals
    val trainKcal: Int = 2500,
    val trainProtein: Int = 170,
    val trainCarbs: Int = 290,
    val trainFat: Int = 70,
    /** Mon..Sun, '1' = training day. */
    val schedule: String = "0000000",
    /** Days switched by hand: date -> training? */
    val overrides: Map<String, Boolean> = emptyMap(),
    /** Count a Health Connect workout as a training day. */
    val detectTraining: Boolean = true,
    /** Share of calories burned (from Health Connect) added to the day's goal: 0, 50 or 100. */
    val eatBack: Int = 0,
    val weightUnit: String = "lb",
    val illustrate: Boolean = false,
    val themeId: String = "classic",
    val oledBlack: Boolean = false,
    val figureStyle: String = "lifter",
    val soundEffects: Boolean = true,
    // Today's Health Connect readings, kept for the widget
    val cacheDate: String = "",
    val cacheBurned: Double? = null,
    val cacheExercised: Boolean? = null,
    val reminders: List<Reminder> = DEFAULT_REMINDERS,
    val profile: Profile? = null,
    val onboarded: Boolean = false,
    /** The last weekly check-in, as JSON, so it isn't paid for twice. */
    val checkinJson: String? = null,
    val lastBackupDate: String = "",
    val contextTags: List<String> = DEFAULT_CONTEXT_TAGS,
    /** Smart calorie rebalance: smoothly trims overages over 2–3 days while protecting protein. Off by default. */
    val rebalanceEnabled: Boolean = false,
    val rebalanceDays: Int = 3,
    val rebalanceSkippedDates: Set<String> = emptySet(),
    /** Saved meal combos for one-tap logging (JSON in DataStore — no DB migration needed). */
    val combos: List<MealCombo> = emptyList(),
) {
    val rest get() = Goals(kcal, protein, carbs, fat)
    val training get() = Goals(trainKcal, trainProtein, trainCarbs, trainFat)
    fun scheduledTraining(d: LocalDate) = schedule.getOrNull(d.dayOfWeek.value - 1) == '1'
}

private val Context.dataStore by preferencesDataStore("settings")

/** Settings live in the app's private storage, which other apps can't read. */
class SettingsRepo(private val context: Context) {
    private object K {
        val apiKey = stringPreferencesKey("api_key")
        val model = stringPreferencesKey("model")
        val kcal = intPreferencesKey("goal_kcal")
        val protein = intPreferencesKey("goal_protein")
        val carbs = intPreferencesKey("goal_carbs")
        val fat = intPreferencesKey("goal_fat")
        val tKcal = intPreferencesKey("train_kcal")
        val tProtein = intPreferencesKey("train_protein")
        val tCarbs = intPreferencesKey("train_carbs")
        val tFat = intPreferencesKey("train_fat")
        val schedule = stringPreferencesKey("schedule")
        val overrides = stringSetPreferencesKey("overrides")
        val detect = booleanPreferencesKey("detect_training")
        val eatBack = intPreferencesKey("eat_back")
        val unit = stringPreferencesKey("weight_unit")
        val illustrate = booleanPreferencesKey("illustrate")
        val themeId = stringPreferencesKey("theme_id")
        val oledBlack = booleanPreferencesKey("oled_black")
        val figureStyle = stringPreferencesKey("figure_style")
        val soundEffects = booleanPreferencesKey("sound_effects")
        val cacheDate = stringPreferencesKey("cache_date")
        val cacheBurned = doublePreferencesKey("cache_burned")
        val cacheExercised = intPreferencesKey("cache_exercised")
        val reminders = stringPreferencesKey("reminders")
        val profile = stringPreferencesKey("profile")
        val onboarded = booleanPreferencesKey("onboarded")
        val checkin = stringPreferencesKey("checkin")
        val lastBackup = stringPreferencesKey("last_backup_date")
        val contextTags = stringPreferencesKey("context_tags")
        val rebalanceEnabled = booleanPreferencesKey("rebalance_enabled")
        val rebalanceDays = intPreferencesKey("rebalance_days")
        val rebalanceSkipped = stringSetPreferencesKey("rebalance_skipped")
        val combos = stringPreferencesKey("combos_json")
    }

    private val combosJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val combosSerializer = kotlinx.serialization.builtins.ListSerializer(MealCombo.serializer())

    private fun encodeReminders(list: List<Reminder>) = list.joinToString(";") { "${it.type}=${if (it.on) 1 else 0}@${it.time}" }
    private fun decodeReminders(s: String?): List<Reminder> {
        if (s.isNullOrBlank()) return DEFAULT_REMINDERS
        val parsed = s.split(';').mapNotNull { part ->
            val type = part.substringBefore('=', "")
            val on = part.substringAfter('=', "").substringBefore('@') == "1"
            val time = part.substringAfter('@', "")
            if (type.isBlank() || !Regex("\\d{2}:\\d{2}").matches(time)) null else Reminder(type, on, time)
        }
        return DEFAULT_REMINDERS.map { d -> parsed.firstOrNull { it.type == d.type } ?: d }
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        val d = AppSettings()
        AppSettings(
            apiKey = p[K.apiKey] ?: d.apiKey,
            model = p[K.model]?.takeIf {
                it.isNotBlank() &&
                    !it.startsWith("claude", ignoreCase = true) &&
                    it != "gemini-2.5-flash" &&
                    it != "gemini-2.5-pro"
            } ?: d.model,
            kcal = p[K.kcal] ?: d.kcal,
            protein = p[K.protein] ?: d.protein,
            carbs = p[K.carbs] ?: d.carbs,
            fat = p[K.fat] ?: d.fat,
            trainKcal = p[K.tKcal] ?: d.trainKcal,
            trainProtein = p[K.tProtein] ?: d.trainProtein,
            trainCarbs = p[K.tCarbs] ?: d.trainCarbs,
            trainFat = p[K.tFat] ?: d.trainFat,
            schedule = p[K.schedule]?.takeIf { it.length == 7 } ?: d.schedule,
            overrides = p[K.overrides].orEmpty().mapNotNull { e ->
                val parts = e.split('=')
                if (parts.size == 2) parts[0] to (parts[1] == "1") else null
            }.toMap(),
            detectTraining = p[K.detect] ?: d.detectTraining,
            eatBack = p[K.eatBack] ?: d.eatBack,
            weightUnit = p[K.unit] ?: d.weightUnit,
            illustrate = p[K.illustrate] ?: d.illustrate,
            themeId = p[K.themeId] ?: d.themeId,
            oledBlack = p[K.oledBlack] ?: d.oledBlack,
            figureStyle = p[K.figureStyle] ?: d.figureStyle,
            soundEffects = p[K.soundEffects] ?: d.soundEffects,
            cacheDate = p[K.cacheDate] ?: "",
            cacheBurned = p[K.cacheBurned],
            cacheExercised = when (p[K.cacheExercised]) { 1 -> true; 0 -> false; else -> null },
            reminders = decodeReminders(p[K.reminders]),
            profile = p[K.profile]?.let { runCatching { Json.decodeFromString(Profile.serializer(), it) }.getOrNull() },
            // Anyone who already set a key was using the app before first-run setup existed.
            onboarded = p[K.onboarded] ?: !p[K.apiKey].isNullOrBlank(),
            checkinJson = p[K.checkin],
            lastBackupDate = p[K.lastBackup] ?: "",
            contextTags = p[K.contextTags]?.split("||")?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() } ?: d.contextTags,
            rebalanceEnabled = p[K.rebalanceEnabled] ?: d.rebalanceEnabled,
            rebalanceDays = (p[K.rebalanceDays] ?: d.rebalanceDays).coerceIn(2, 3),
            rebalanceSkippedDates = p[K.rebalanceSkipped].orEmpty(),
            combos = p[K.combos]?.let { raw ->
                runCatching { combosJson.decodeFromString(combosSerializer, raw) }.getOrNull()
            } ?: emptyList(),
        )
    }

    suspend fun saveCombos(list: List<MealCombo>) {
        context.dataStore.edit { it[K.combos] = combosJson.encodeToString(combosSerializer, list) }
    }

    /** Saves what the Settings screen edits. Leaves day overrides and the widget cache alone. */
    suspend fun save(s: AppSettings) {
        context.dataStore.edit {
            it[K.apiKey] = s.apiKey.trim()
            it[K.model] = s.model.trim()
            it[K.kcal] = s.kcal; it[K.protein] = s.protein; it[K.carbs] = s.carbs; it[K.fat] = s.fat
            it[K.tKcal] = s.trainKcal; it[K.tProtein] = s.trainProtein; it[K.tCarbs] = s.trainCarbs; it[K.tFat] = s.trainFat
            it[K.schedule] = s.schedule
            it[K.detect] = s.detectTraining
            it[K.eatBack] = s.eatBack
            it[K.unit] = s.weightUnit
            it[K.illustrate] = s.illustrate
            it[K.themeId] = s.themeId
            it[K.oledBlack] = s.oledBlack
            it[K.figureStyle] = s.figureStyle
            it[K.soundEffects] = s.soundEffects
            it[K.rebalanceEnabled] = s.rebalanceEnabled
            it[K.rebalanceDays] = s.rebalanceDays.coerceIn(2, 3)
            it[K.reminders] = encodeReminders(s.reminders)
            it[K.contextTags] = s.contextTags.map { t -> t.trim() }.filter { t -> t.isNotEmpty() }.joinToString("||")
            s.profile?.let { pr -> it[K.profile] = Json.encodeToString(Profile.serializer(), pr) }
        }
    }

    suspend fun toggleRebalanceSkip(date: LocalDate) {
        val key = date.toString()
        val cutoff = LocalDate.now().minusDays(60).toString()
        context.dataStore.edit { p ->
            val current = p[K.rebalanceSkipped].orEmpty().filter { it >= cutoff }.toMutableSet()
            if (!current.remove(key)) current.add(key)
            p[K.rebalanceSkipped] = current
        }
    }

    suspend fun saveCheckin(json: String) {
        context.dataStore.edit { it[K.checkin] = json }
    }

    suspend fun setLastBackupDate(date: String) {
        context.dataStore.edit { it[K.lastBackup] = date }
    }

    suspend fun setOnboarded() {
        context.dataStore.edit { it[K.onboarded] = true }
    }

    /** Marks a day as training (true), rest (false), or back to automatic (null). */
    suspend fun setOverride(date: LocalDate, training: Boolean?) {
        val cutoff = LocalDate.now().minusDays(400).toString()
        context.dataStore.edit { p ->
            val kept = p[K.overrides].orEmpty()
                .filterNot { it.startsWith("$date=") }
                .filter { it.substringBefore('=') >= cutoff }
                .toMutableSet()
            if (training != null) kept.add("$date=${if (training) 1 else 0}")
            p[K.overrides] = kept
        }
    }

    suspend fun cacheToday(date: LocalDate, burned: Double?, exercised: Boolean?) {
        context.dataStore.edit {
            it[K.cacheDate] = date.toString()
            if (burned != null) it[K.cacheBurned] = burned else it.remove(K.cacheBurned)
            it[K.cacheExercised] = when (exercised) { true -> 1; false -> 0; null -> -1 }
        }
    }
}
