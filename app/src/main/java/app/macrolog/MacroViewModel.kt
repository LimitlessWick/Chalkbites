package app.macrolog

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.macrolog.ai.GeminiClient
import app.macrolog.ai.GeminiException
import app.macrolog.data.AppDb
import app.macrolog.data.AppSettings
import app.macrolog.data.DayPlan
import app.macrolog.data.DayTotal
import app.macrolog.data.Favorite
import app.macrolog.data.FoodLookup
import app.macrolog.data.ComboMeal
import app.macrolog.data.MealCombo
import app.macrolog.data.RebalanceInfo
import app.macrolog.data.automaticTraining
import app.macrolog.data.computeRollingRebalance
import app.macrolog.data.planFor
import kotlinx.coroutines.flow.Flow
import app.macrolog.data.BackupIO
import app.macrolog.data.Goals
import app.macrolog.data.Reminders
import app.macrolog.ai.Suggestion
import app.macrolog.ai.CheckIn
import app.macrolog.ai.GoalSet
import app.macrolog.data.GOAL_OPTIONS
import kotlinx.coroutines.flow.first
import app.macrolog.widget.ChalkbitesWidget
import androidx.glance.appwidget.updateAll
import app.macrolog.data.HealthSync
import app.macrolog.data.Meal
import app.macrolog.data.MealItem
import app.macrolog.data.Photos
import app.macrolog.data.SettingsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

val MEAL_TYPES = listOf("Breakfast", "Lunch", "Dinner", "Snack", "Drink")
val CONTEXT_TAGS = listOf("Homemade", "No added sugar", "Olive oil", "Half portion", "Restaurant meal")
val PORTIONS = listOf(0.5, 1.0, 1.5, 2.0)
private val HHMM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

data class Macros(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val satFat: Double = 0.0,
    val potassium: Double = 0.0,
) {
    operator fun plus(o: Macros) = Macros(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat,
        fiber + o.fiber, sugar + o.sugar, sodium + o.sodium, satFat + o.satFat, potassium + o.potassium,
    )
}

fun List<Meal>.totals() = fold(Macros()) { a, m ->
    a + Macros(
        m.kcal.toDouble(), m.protein.toDouble(), m.carbs.toDouble(), m.fat.toDouble(),
        m.fiber.toDouble(), m.sugar.toDouble(), m.sodium.toDouble(), m.satFat.toDouble(), m.potassium.toDouble(),
    )
}

sealed interface EstimateState {
    data object Idle : EstimateState
    data object Loading : EstimateState
    data class Ready(val note: String, val confidence: String) : EstimateState
    data class Error(val message: String) : EstimateState
}

/** An item row you can edit; numbers are kept as text so the fields type naturally. */
class EditItem(
    name: String,
    grams: Double,
    kcal: Double,
    p: Double,
    c: Double,
    f: Double,
    fiber: Double = 0.0,
    sugar: Double = 0.0,
    sodium: Double = 0.0,
    satFat: Double = 0.0,
    potassium: Double = 0.0,
) {
    var name by mutableStateOf(name)
    var grams by mutableStateOf(fmt(grams))
    var kcal by mutableStateOf(fmt(kcal))
    var protein by mutableStateOf(fmt(p))
    var carbs by mutableStateOf(fmt(c))
    var fat by mutableStateOf(fmt(f))
    var fiber by mutableStateOf(fiber)
    var sugar by mutableStateOf(sugar)
    var sodium by mutableStateOf(sodium)
    var satFat by mutableStateOf(satFat)
    var potassium by mutableStateOf(potassium)

    fun macros() = Macros(num(kcal), num(protein), num(carbs), num(fat), fiber, sugar, sodium, satFat, potassium)

    /** Changing grams scales the macros with it, so "it was more like 300 g" just works. */
    fun updateGrams(text: String) {
        val old = num(grams)
        val new = num(text)
        if (old > 0 && new > 0) {
            val s = new / old
            kcal = fmt(num(kcal) * s); protein = fmt(num(protein) * s)
            carbs = fmt(num(carbs) * s); fat = fmt(num(fat) * s)
            fiber *= s; sugar *= s; sodium *= s; satFat *= s; potassium *= s
        }
        grams = text
    }

    fun toItem(mult: Double) = MealItem(
        name = name.ifBlank { "Item" }, grams = round(num(grams) * mult), kcal = round(num(kcal) * mult),
        protein = round(num(protein) * mult), carbs = round(num(carbs) * mult), fat = round(num(fat) * mult),
        fiber = round(fiber * mult), sugar = round(sugar * mult), sodium = round(sodium * mult),
        satFat = round(satFat * mult), potassium = round(potassium * mult),
    )

    companion object {
        fun from(i: MealItem) = EditItem(
            i.name, i.grams, i.kcal, i.protein, i.carbs, i.fat,
            i.fiber, i.sugar, i.sodium, i.satFat, i.potassium,
        )
        fun blank() = EditItem("Item", 0.0, 0.0, 0.0, 0.0, 0.0)
        fun num(s: String) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it.isFinite() } ?: 0.0
        fun fmt(d: Double) = if (d <= 0) "0" else d.roundToInt().toString()
        private fun round(d: Double) = d.roundToInt().toDouble()
    }
}

fun guessMealType(hour: Int = LocalTime.now().hour) = when {
    hour < 11 -> "Breakfast"
    hour < 15 -> "Lunch"
    hour in 17..21 -> "Dinner"
    else -> "Snack"
}

/** Calories burned and whether there was a workout, for the day on screen. Null = unknown / not allowed. */
data class DayHealth(val burned: Double? = null, val exercised: Boolean? = null)

sealed interface SuggestState {
    data object Idle : SuggestState
    data object Loading : SuggestState
    data class Ready(val list: List<Suggestion>, val left: Goals) : SuggestState
    data class Error(val message: String) : SuggestState
}

sealed interface CheckInState {
    data object Idle : CheckInState
    data object Loading : CheckInState
    data class Ready(val checkIn: CheckIn, val applied: Boolean = false) : CheckInState
    data class Error(val message: String) : CheckInState
}

/** Something to re-log in one tap: a saved favorite or a recent meal. */
data class QuickItem(val name: String, val type: String, val itemsJson: String, val kcal: Int, val protein: Int,
                     val carbs: Int, val fat: Int, val artPath: String?, val favorite: Favorite? = null, val lastDate: String? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class MacroViewModel(private val app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).meals()
    private val settingsRepo = SettingsRepo(app)
    private val gemini = GeminiClient()
    var geminiTesting by mutableStateOf(false)
    var geminiStatus by mutableStateOf<String?>(null)
    var geminiTestOk by mutableStateOf<Boolean?>(null)

    fun testGemini(apiKey: String, model: String) {
        val cleanKey = apiKey.trim().trim('"', '\'').replace(Regex("\\s+"), "")
        val cleanModel = model.trim().ifBlank { AppSettings().model }
        if (cleanKey.isBlank()) {
            geminiTestOk = false
            geminiStatus = "Enter your Gemini API key first."
            return
        }
        geminiTesting = true
        geminiTestOk = null
        geminiStatus = "Testing…"
        viewModelScope.launch {
            try {
                gemini.testConnection(cleanKey, cleanModel)
                // Save immediately so leaving the screen never loses a working key.
                settingsRepo.save(settings.value.copy(apiKey = cleanKey, model = cleanModel))
                geminiTestOk = true
                geminiStatus = "Connected & saved"
            } catch (e: GeminiException) {
                geminiTestOk = false
                geminiStatus = e.message ?: "Connection failed."
            } catch (e: Exception) {
                geminiTestOk = false
                geminiStatus = "Couldn't reach Gemini: ${e.message ?: "check connection"}"
            }
            geminiTesting = false
        }
    }
    private val foods = FoodLookup()
    val health = HealthSync(app)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val itemsSerializer = ListSerializer(MealItem.serializer())

    val settings: StateFlow<AppSettings> =
        settingsRepo.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** Incremented after importing a backup so open Settings fields reload fresh values. */
    var settingsVersion by mutableIntStateOf(0)
        private set

    /** Null until settings have been read from disk once (so first-run setup isn't shown by mistake). */
    val loadedSettings: StateFlow<AppSettings?> =
        settingsRepo.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val day = MutableStateFlow(LocalDate.now())
    val meals: StateFlow<List<Meal>> = day
        .flatMapLatest { dao.forDate(it.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun shiftDay(by: Long) { day.value = day.value.plusDays(by) }
    fun goToDay(d: LocalDate) { day.value = d }

    // ---------- the day's goals: training / rest, calories burned ----------
    val dayHealth = MutableStateFlow(DayHealth())

    private val priorTotals: Flow<List<DayTotal>> = day
        .flatMapLatest { d -> dao.dailyTotals(d.minusDays(3).toString(), d.minusDays(1).toString()) }

    val plan: StateFlow<DayPlan> = combine(settings, day, dayHealth) { s, d, h -> planFor(s, d, h.exercised, h.burned) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, planFor(AppSettings(), LocalDate.now(), null, null))

    val rebalance: StateFlow<RebalanceInfo> = combine(settings, day, plan, priorTotals) { s, d, p, totals ->
        val byDate = totals.associateBy { it.date }
        val window = s.rebalanceDays.coerceIn(2, 3)
        val priorDays = (1..window).mapNotNull { offset ->
            val pDate = d.minusDays(offset.toLong())
            val t = byDate[pDate.toString()] ?: return@mapNotNull null
            val pGoal = planFor(s, pDate, null, null).goals.kcal
            t.kcal to pGoal
        }
        computeRollingRebalance(s, d, p.goals.kcal, priorDays)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RebalanceInfo())

    fun toggleRebalanceSkip() {
        viewModelScope.launch { settingsRepo.toggleRebalanceSkip(day.value) }
    }

    /** The latest weekly check-in (loaded from disk on start). */
    var checkin by mutableStateOf<CheckInState>(CheckInState.Idle)

    init {
        viewModelScope.launch { day.drop(1).collect { dayHealth.value = DayHealth(); refreshDayHealth() } }
        viewModelScope.launch { runCatching { Reminders.schedule(app, settingsRepo.flow.first().reminders) } }
        viewModelScope.launch {
            settingsRepo.flow.first().checkinJson?.let { j ->
                runCatching { json.decodeFromString(CheckIn.serializer(), j) }.getOrNull()?.let { checkin = CheckInState.Ready(it) }
            }
        }
    }

    // ---------- weekly check-in ----------

    /** Sends Gemini AI a plain summary of the last two weeks and gets back wins, focus points and maybe new goals. */
    fun runCheckIn() {
        val s = settings.value
        if (s.apiKey.isBlank()) { checkin = CheckInState.Error("Add your Gemini API key in Me › Gemini AI first."); return }
        checkin = CheckInState.Loading
        viewModelScope.launch {
            try {
                val c = gemini.checkIn(s.apiKey, s.model, weekSummary(s)).copy(date = LocalDate.now().toString())
                settingsRepo.saveCheckin(json.encodeToString(CheckIn.serializer(), c))
                checkin = CheckInState.Ready(c)
            } catch (e: GeminiException) {
                checkin = CheckInState.Error(e.message ?: "Couldn't get the check-in.")
            } catch (e: Exception) {
                checkin = CheckInState.Error("Couldn't reach Gemini AI. Check your connection and try again.")
            }
        }
    }

    private suspend fun weekSummary(s: AppSettings): String {
        val today = LocalDate.now()
        val from = today.minusDays(13)
        val totals = dao.dailyTotalsOnce(from.toString(), today.toString()).associateBy { it.date }
        val workouts = runCatching { health.exerciseDays(from, today) }.getOrDefault(emptySet())
        val weights = runCatching { health.weights(today.minusDays(27), today) }.getOrDefault(emptyList())
        val lb = s.weightUnit == "lb"
        fun w(kg: Double) = "%.1f %s".format(if (lb) kg * 2.20462 else kg, if (lb) "lb" else "kg")
        val dayFmt = DateTimeFormatter.ofPattern("EEE MMM d")
        val out = StringBuilder()
        out.appendLine("Aim: " + (s.profile?.let { GOAL_OPTIONS[it.goal.coerceIn(GOAL_OPTIONS.indices)].label } ?: "not set"))
        s.profile?.let { out.appendLine("Body: ${it.sex}, ${it.age}, ${w(it.weightKg)} when goals were set") }
        out.appendLine("Current goals. Rest day: ${s.kcal} kcal, ${s.protein}g protein, ${s.carbs}g carbs, ${s.fat}g fat. Training day: ${s.trainKcal} kcal, ${s.trainProtein}g protein, ${s.trainCarbs}g carbs, ${s.trainFat}g fat.")
        out.appendLine()
        out.appendLine("Last 7 days (eaten vs goal):")
        var logged = 0
        for (i in 6 downTo 0) {
            val d = today.minusDays(i.toLong())
            val pl = planFor(s, d, d in workouts, null)
            val t = totals[d.toString()]
            val kind = if (pl.training) "training" else "rest"
            if (t == null || t.meals == 0) {
                out.appendLine("- ${d.format(dayFmt)} ($kind): nothing logged")
            } else {
                logged++
                out.appendLine("- ${d.format(dayFmt)} ($kind): ${t.kcal} kcal, ${t.protein}g P, ${t.carbs}g C, ${t.fat}g F, ${t.meals} meals (goal ${pl.goals.kcal} kcal, ${pl.goals.protein}g P)")
            }
        }
        out.appendLine("Days logged this week: $logged of 7 (today may still be in progress)")
        val prev = (7..13).mapNotNull { totals[today.minusDays(it.toLong()).toString()] }.filter { it.meals > 0 }
        if (prev.isNotEmpty()) {
            out.appendLine("The week before: ${prev.size} days logged, averaging ${prev.sumOf { it.kcal } / prev.size} kcal and ${prev.sumOf { it.protein } / prev.size}g protein.")
        }
        out.appendLine("Workouts recorded in Health Connect over the last 7 days: ${workouts.count { it > today.minusDays(7) }}")
        if (weights.isNotEmpty()) {
            out.appendLine("Weigh-ins over 4 weeks: " + weights.joinToString(", ") { (d, kg) -> "${d.format(DateTimeFormatter.ofPattern("MMM d"))} ${w(kg)}" })
        } else {
            out.appendLine("No weigh-ins available.")
        }
        out.appendLine("Logging streak: ${streak.value} days")
        return out.toString()
    }

    /** Applies the check-in's suggested goals, kept within 10% of today's and never under 1,200 kcal. */
    fun applyCheckInGoals() {
        val st = checkin as? CheckInState.Ready ?: return
        val c = st.checkIn
        val s = settings.value
        fun safe(new: GoalSet?, cur: Goals): Goals {
            if (new == null || new.kcal <= 0) return cur
            val kcal = new.kcal.coerceIn((cur.kcal * 0.9).roundToInt(), (cur.kcal * 1.1).roundToInt()).coerceAtLeast(1200)
            return Goals(kcal, new.protein.takeIf { it > 0 } ?: cur.protein, new.carbs.takeIf { it > 0 } ?: cur.carbs, new.fat.takeIf { it > 0 } ?: cur.fat)
        }
        val r = safe(c.rest, s.rest)
        val t = safe(c.training, s.training)
        saveSettings(
            s.copy(kcal = r.kcal, protein = r.protein, carbs = r.carbs, fat = r.fat,
                trainKcal = t.kcal, trainProtein = t.protein, trainCarbs = t.carbs, trainFat = t.fat),
            quiet = true,
        )
        checkin = st.copy(applied = true)
        message = "New goals saved"
    }

    /** Re-reads calories burned and workouts for the day on screen. Called on resume and when the day changes. */
    fun refreshDayHealth() = viewModelScope.launch {
        val d = day.value
        val burned = runCatching { health.burnedOn(d) }.getOrNull()
        val exercised = runCatching { health.exercisedOn(d) }.getOrNull()
        if (d == day.value) dayHealth.value = DayHealth(burned, exercised)
        if (d == LocalDate.now()) {
            settingsRepo.cacheToday(d, burned, exercised)
            refreshWidget()
        }
    }

    /** Flips the day on screen between training and rest. Going back to the automatic answer clears the switch. */
    fun toggleTraining() = viewModelScope.launch {
        val s = settings.value
        val d = day.value
        val now = plan.value.training
        val auto = automaticTraining(s, d, dayHealth.value.exercised)
        settingsRepo.setOverride(d, if (!now == auto) null else !now)
        if (d == LocalDate.now()) refreshWidget()
    }

    // ---------- trends ----------
    val trendDays = MutableStateFlow(7)
    val trendTotals: StateFlow<List<DayTotal>> = trendDays
        .flatMapLatest { n -> val today = LocalDate.now(); dao.dailyTotals(today.minusDays(n - 1L).toString(), today.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Consecutive days with at least one meal, ending today (or yesterday, if today is still empty). */
    val streak: StateFlow<Int> = dao.loggedDates(LocalDate.now().toString()).map { dates ->
        val set = dates.toSet()
        var d = LocalDate.now()
        if (d.toString() !in set) d = d.minusDays(1)
        var n = 0
        while (d.toString() in set) { n++; d = d.minusDays(1) }
        n
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    // ---------- favorites and recents ----------
    val favorites: StateFlow<List<Favorite>> = dao.favorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recents: StateFlow<List<QuickItem>> = combine(dao.recent(LocalDate.now().minusDays(14).toString()), favorites) { list, favs ->
        val favNames = favs.map { it.name.lowercase() }.toSet()
        list.distinctBy { it.name.lowercase() }
            .filter { it.name.lowercase() !in favNames }
            .take(10)
            .map { QuickItem(it.name, it.type, it.itemsJson, it.kcal, it.protein, it.carbs, it.fat, it.artPath, lastDate = it.date) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Logs a favorite or recent meal again, on the day on screen, now. */
    fun quickLog(q: QuickItem) = viewModelScope.launch {
        val d = day.value
        val today = d == LocalDate.now()
        val meal = Meal(
            date = d.toString(),
            time = if (today) LocalTime.now().format(HHMM) else "12:00",
            type = if (today) guessMealType() else q.type,
            name = q.name, description = "", context = "", itemsJson = q.itemsJson,
            kcal = q.kcal, protein = q.protein, carbs = q.carbs, fat = q.fat,
            photoPath = null, createdAt = System.currentTimeMillis(),
            artPath = withContext(Dispatchers.IO) { Photos.copy(app, q.artPath) },
        )
        val id = dao.insert(meal)
        pushToHealth(listOf(meal.copy(id = id)))
        refreshWidget()
        message = "${meal.name} logged · ${meal.kcal} kcal"
    }

    // ---------- what should I eat? ----------
    var suggest by mutableStateOf<SuggestState>(SuggestState.Idle)

    /** Asks Gemini AI for meals that fit what's left of the day on screen. */
    fun suggestMeals(request: String) {
        val s = settings.value
        if (s.apiKey.isBlank()) { suggest = SuggestState.Error("Add your Gemini API key in Me › Gemini AI first."); return }
        val goals = plan.value.goals
        val eaten = meals.value.totals()
        val left = Goals(
            (goals.kcal - eaten.kcal).roundToInt(), (goals.protein - eaten.protein).roundToInt(),
            (goals.carbs - eaten.carbs).roundToInt(), (goals.fat - eaten.fat).roundToInt(),
        )
        val usual = (favorites.value.map { it.name } + recents.value.map { it.name }).distinct().take(10)
        val type = if (day.value == LocalDate.now()) guessMealType() else "meal"
        suggest = SuggestState.Loading
        viewModelScope.launch {
            suggest = try {
                val list = gemini.suggest(s.apiKey, s.model, left, type, request.trim().take(300), usual)
                if (list.isEmpty()) SuggestState.Error("No ideas came back. Try again.") else SuggestState.Ready(list, left)
            } catch (e: GeminiException) {
                SuggestState.Error(e.message ?: "Couldn't get ideas.")
            } catch (e: Exception) {
                SuggestState.Error("Couldn't reach Gemini AI. Check your connection and try again.")
            }
        }
    }

    fun logSuggestion(sg: Suggestion) = quickLog(
        QuickItem(
            sg.name.take(80), guessMealType(), json.encodeToString(itemsSerializer, sg.items),
            sg.kcal.roundToInt(), sg.protein.roundToInt(), sg.carbs.roundToInt(), sg.fat.roundToInt(), null,
        )
    )

    fun deleteFavorite(f: Favorite) = viewModelScope.launch {
        dao.deleteFavorite(f)
        withContext(Dispatchers.IO) { f.artPath?.let { File(it).delete() } }
    }

    // ---------- composer (new meal or editing one) ----------
    val photos = mutableStateListOf<File>()
    /** Generated illustration for each photo; the UI shows these in place of the real photos. */
    val art = mutableStateMapOf<File, File>()
    val illustrating = mutableStateListOf<File>()
    var selectedPhoto by mutableIntStateOf(0)
    var mealType by mutableStateOf(guessMealType())
    var mealDate by mutableStateOf(LocalDate.now())
    var mealTime by mutableStateOf(LocalTime.now().withSecond(0).withNano(0))
    var description by mutableStateOf("")
    val contextTags = mutableStateListOf<String>()
    var estimate by mutableStateOf<EstimateState>(EstimateState.Idle)
    val items = mutableStateListOf<EditItem>()
    var mealName by mutableStateOf("")
    var portion by mutableDoubleStateOf(1.0)
    var message by mutableStateOf<String?>(null)
    var saveFavorite by mutableStateOf(false)
    var scanning by mutableStateOf(false)
    var tweaking by mutableStateOf(false)
    var tweakError by mutableStateOf<String?>(null)

    /** The meal being edited, or null for a new one. */
    var editing by mutableStateOf<Meal?>(null)
        private set

    /** Files made in this session. Only these are deleted on discard; a saved meal's own files are left alone. */
    private val sessionFiles = mutableSetOf<File>()
    /** A saved meal's files the user removed while editing: deleted only if the edit is saved. */
    private val dropOnSave = mutableListOf<File>()

    fun startNewMeal() {
        resetComposer(deleteFiles = true)
        mealDate = day.value
    }

    fun startEdit(meal: Meal) {
        resetComposer(deleteFiles = true)
        editing = meal
        mealType = meal.type
        mealDate = runCatching { LocalDate.parse(meal.date) }.getOrDefault(day.value)
        mealTime = runCatching { LocalTime.parse(meal.time) }.getOrDefault(LocalTime.NOON)
        description = meal.description
        contextTags.addAll(meal.context.split(", ").filter { it.isNotBlank() })
        mealName = meal.name
        val saved = runCatching { json.decodeFromString(itemsSerializer, meal.itemsJson) }.getOrDefault(emptyList())
        items.addAll(
            saved.map(EditItem::from).ifEmpty {
                listOf(EditItem(meal.name, 0.0, meal.kcal.toDouble(), meal.protein.toDouble(), meal.carbs.toDouble(), meal.fat.toDouble()))
            }
        )
        meal.photoPath?.let(::File)?.takeIf { it.exists() }?.let { photo ->
            photos.add(photo)
            meal.artPath?.let(::File)?.takeIf { it.exists() }?.let { art[photo] = it }
        }
        estimate = EstimateState.Ready("", "")
        viewModelScope.launch { saveFavorite = dao.favoriteNamed(meal.name) != null }
    }

    /** A drawing kept with a meal that has no photo (e.g. re-logged from a favorite). */
    val standaloneArt: File?
        get() = if (photos.isEmpty()) editing?.artPath?.let(::File)?.takeIf { it.exists() } else null

    private fun resetComposer(deleteFiles: Boolean) {
        if (deleteFiles) {
            val old = sessionFiles.toList()
            viewModelScope.launch(Dispatchers.IO) { old.forEach { it.delete() } }
        }
        sessionFiles.clear(); dropOnSave.clear()
        photos.clear(); art.clear(); selectedPhoto = 0
        editing = null; saveFavorite = false
        mealType = guessMealType()
        mealDate = LocalDate.now()
        mealTime = LocalTime.now().withSecond(0).withNano(0)
        description = ""; contextTags.clear()
        estimate = EstimateState.Idle; items.clear(); mealName = ""; portion = 1.0
    }

    fun discardMeal() = resetComposer(deleteFiles = true)

    fun toggleTag(tag: String) { if (!contextTags.remove(tag)) contextTags.add(tag) }

    fun addPhotos(uris: List<Uri>) {
        viewModelScope.launch {
            var added = false
            for (uri in uris.take((4 - photos.size).coerceAtLeast(0))) {
                runCatching { withContext(Dispatchers.IO) { Photos.import(app, uri) } }
                    .onSuccess { sessionFiles.add(it); photos.add(it); selectedPhoto = photos.lastIndex; illustrate(it); added = true }
                    .onFailure { message = "Couldn't read that photo." }
            }
            if (added && editing == null && estimate == EstimateState.Idle && settings.value.apiKey.isNotBlank()) {
                runEstimate()
            }
        }
    }

    fun removePhoto(index: Int) {
        val f = photos.getOrNull(index) ?: return
        photos.removeAt(index)
        val a = art.remove(f)
        selectedPhoto = selectedPhoto.coerceAtMost((photos.size - 1).coerceAtLeast(0))
        val files = listOfNotNull(f, a)
        val (mine, saved) = files.partition { it in sessionFiles }
        dropOnSave.addAll(saved)
        sessionFiles.removeAll(mine.toSet())
        viewModelScope.launch(Dispatchers.IO) { mine.forEach { it.delete() } }
    }

    /** Asks Gemini AI to redraw the photo in chalk. Falls back to the photo on failure. */
    private fun illustrate(photo: File) {
        val s = settings.value
        if (s.apiKey.isBlank() || !s.illustrate) return
        illustrating.add(photo)
        viewModelScope.launch {
            try {
                val svg = gemini.illustrate(s.apiKey, s.model, withContext(Dispatchers.IO) { photo.readBytes() }, description.trim())
                val out = File(photo.parentFile, photo.nameWithoutExtension + ".svg")
                withContext(Dispatchers.IO) { out.writeText(svg) }
                when {
                    photo in photos -> { art[photo] = out; sessionFiles.add(out) }
                    // The meal was saved while this was still drawing: attach it to that meal.
                    dao.setArt(photo.absolutePath, out.absolutePath) > 0 -> {}
                    else -> withContext(Dispatchers.IO) { out.delete() }
                }
            } catch (e: Exception) {
                // Keep showing the real photo.
            } finally {
                illustrating.remove(photo)
            }
        }
    }

    val canEstimate get() = estimate != EstimateState.Loading && (photos.isNotEmpty() || description.isNotBlank())

    fun runEstimate() {
        val s = settings.value
        if (s.apiKey.isBlank()) {
            estimate = EstimateState.Error("Add your Gemini API key in Me › Gemini AI first, or enter the macros yourself.")
            return
        }
        if (!canEstimate) return
        estimate = EstimateState.Loading
        viewModelScope.launch {
            try {
                val imgs = withContext(Dispatchers.IO) { photos.map { it.readBytes() } }
                val e = gemini.estimate(s.apiKey, s.model, imgs, description.trim(), mealType, contextTags.toList())
                mealName = e.name.take(80)
                items.clear()
                items.addAll(e.items.map(EditItem::from).ifEmpty { listOf(EditItem.blank()) })
                portion = 1.0
                estimate = EstimateState.Ready(e.note, e.confidence)
            } catch (e: GeminiException) {
                estimate = EstimateState.Error(e.message ?: "Couldn't estimate this meal.")
            } catch (e: Exception) {
                estimate = EstimateState.Error("Couldn't reach Gemini AI. Check your connection and try again.")
            }
        }
    }

    fun enterManually() {
        mealName = description.trim().take(80).ifBlank { "Meal" }
        items.clear(); items.add(EditItem.blank()); portion = 1.0
        estimate = EstimateState.Ready("", "")
    }

    /** Looks up a scanned barcode and adds one serving to the meal. */
    fun addBarcode(code: String) {
        if (scanning) return
        scanning = true
        viewModelScope.launch {
            try {
                val item = foods.byBarcode(code)
                addItemToMeal(item, "One serving, from Open Food Facts. Change the grams if you had more or less.")
                message = "Added ${item.name}"
            } catch (e: FoodLookup.NotFound) {
                message = "That barcode isn't in Open Food Facts. Add it by hand."
            } catch (e: Exception) {
                message = "Couldn't look up that barcode. Check your connection."
            } finally {
                scanning = false
            }
        }
    }

    /** Adds one food to the meal being logged, starting the item list if there isn't one yet. */
    private fun addItemToMeal(item: MealItem, note: String) {
        if (estimate !is EstimateState.Ready) {
            mealName = item.name
            items.clear(); portion = 1.0
            estimate = EstimateState.Ready(note, "")
        } else if (items.size == 1 && items[0].macros().kcal == 0.0 && items[0].name == "Item") {
            items.clear()
        }
        items.add(EditItem.from(item))
    }

    var readingLabel by mutableStateOf(false)

    /** Gemini AI reads a nutrition label photo and adds one serving. The label photo itself isn't kept. */
    fun readLabel(uri: Uri) {
        val s = settings.value
        if (s.apiKey.isBlank()) { message = "Add your Gemini API key in Me › Gemini AI to read labels."; return }
        if (readingLabel) return
        readingLabel = true
        viewModelScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val f = Photos.import(app, uri, maxSide = 1568, into = File(app.cacheDir, "labels"))
                    f.readBytes().also { f.delete() }
                }
                val r = gemini.readLabel(s.apiKey, s.model, bytes)
                if (!r.isLabel || (r.kcal <= 0 && r.protein <= 0 && r.carbs <= 0 && r.fat <= 0)) {
                    message = "That doesn't look like a readable nutrition label. Try a closer, straight-on photo."
                } else {
                    val item = MealItem(
                        name = r.name.ifBlank { "Packaged food" }.take(80),
                        grams = r.servingGrams.takeIf { it > 0 } ?: 100.0,
                        kcal = r.kcal, protein = r.protein, carbs = r.carbs, fat = r.fat,
                        fiber = r.fiber, sugar = r.sugar, sodium = r.sodium,
                        satFat = r.satFat, potassium = r.potassium,
                    )
                    val serving = r.servingText.ifBlank { "${item.grams.roundToInt()} g" }
                    addItemToMeal(item, "One serving ($serving) from the label. Change the grams if you had more or less.")
                    message = "Added ${item.name} · ${item.kcal.roundToInt()} kcal per serving"
                }
            } catch (e: GeminiException) {
                message = e.message
            } catch (e: Exception) {
                message = "Couldn't read that label. Check your connection and try again."
            } finally {
                readingLabel = false
            }
        }
    }

    fun estimateTotals(): Macros =
        items.fold(Macros()) { a, i -> a + i.macros() }.let {
            Macros(
                it.kcal * portion, it.protein * portion, it.carbs * portion, it.fat * portion,
                it.fiber * portion, it.sugar * portion, it.sodium * portion, it.satFat * portion, it.potassium * portion,
            )
        }

    fun saveMeal(onSaved: () -> Unit) {
        val t = estimateTotals()
        val list = items.map { it.toItem(portion) }
        val keep = photos.firstOrNull()
        val keepArt = keep?.let { art[it] } ?: standaloneArt
        val extra = photos.drop(1) + photos.drop(1).mapNotNull { art[it] }
        val edit = editing
        val meal = Meal(
            id = edit?.id ?: 0,
            date = mealDate.toString(), time = mealTime.format(HHMM), type = mealType,
            name = mealName.trim().ifBlank { "Meal" }.take(80),
            description = description.trim().take(500),
            context = contextTags.joinToString(", "),
            itemsJson = json.encodeToString(itemsSerializer, list),
            kcal = t.kcal.roundToInt(), protein = t.protein.roundToInt(),
            carbs = t.carbs.roundToInt(), fat = t.fat.roundToInt(),
            photoPath = keep?.absolutePath, createdAt = edit?.createdAt ?: System.currentTimeMillis(),
            artPath = keepArt?.absolutePath,
            fiber = t.fiber.roundToInt(), sugar = t.sugar.roundToInt(), sodium = t.sodium.roundToInt(),
            satFat = t.satFat.roundToInt(), potassium = t.potassium.roundToInt(),
        )
        val favorite = saveFavorite
        val dropped = dropOnSave.toList()
        viewModelScope.launch {
            val id = dao.insert(meal)
            val saved = meal.copy(id = id)
            pushToHealth(listOf(saved))
            if (favorite) saveAsFavorite(saved)
            withContext(Dispatchers.IO) { (extra.filter { it in sessionFiles } + dropped).forEach { it.delete() } }
            sessionFiles.clear(); dropOnSave.clear()
            photos.clear(); art.clear() // the saved meal now owns its first photo and drawing
            day.value = mealDate
            resetComposer(deleteFiles = false)
            refreshWidget()
            message = if (edit != null) "${saved.name} updated" else "${saved.name} logged · ${saved.kcal} kcal"
            onSaved()
        }
    }

    private suspend fun saveAsFavorite(m: Meal) {
        val existing = dao.favoriteNamed(m.name)
        val artCopy = withContext(Dispatchers.IO) { Photos.copy(app, m.artPath) }
        dao.insertFavorite(
            Favorite(
                id = existing?.id ?: 0, name = m.name, type = m.type, itemsJson = m.itemsJson,
                kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat,
                artPath = artCopy ?: existing?.artPath, createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                fiber = m.fiber, sugar = m.sugar, sodium = m.sodium, satFat = m.satFat, potassium = m.potassium,
            )
        )
        if (artCopy != null) withContext(Dispatchers.IO) { existing?.artPath?.let { File(it).delete() } }
    }

    // ---------- meals list ----------
    fun delete(meal: Meal) = viewModelScope.launch {
        dao.delete(meal)
        runCatching { health.delete(meal) }
        refreshWidget()
    }
    fun restore(meal: Meal) = viewModelScope.launch {
        dao.insert(meal)
        pushToHealth(listOf(meal))
        refreshWidget()
    }
    fun forgetPhoto(meal: Meal) = viewModelScope.launch(Dispatchers.IO) {
        meal.photoPath?.let { File(it).delete() }
        meal.artPath?.let { File(it).delete() }
    }

    // ---------- Health Connect ----------
    private suspend fun pushToHealth(list: List<Meal>): Boolean =
        runCatching { health.write(list) }.onFailure { message = "Couldn't update Health Connect." }.isSuccess

    /** Sends every meal in the log, e.g. right after connecting. Existing records are updated, not duplicated. */
    fun syncAllToHealth() = viewModelScope.launch {
        val all = dao.all()
        if (pushToHealth(all)) message = if (all.isEmpty()) "Connected to Health Connect" else "Synced ${all.size} meal${if (all.size == 1) "" else "s"} to Health Connect"
        refreshDayHealth()
    }

    fun saveSettings(s: AppSettings, quiet: Boolean = false) = viewModelScope.launch {
        settingsRepo.save(s)
        if (!quiet) message = "Settings saved"
        runCatching { Reminders.schedule(app, s.reminders) }
        refreshWidget()
    }

    fun finishOnboarding(s: AppSettings) = viewModelScope.launch {
        settingsRepo.save(s)
        settingsRepo.setOnboarded()
        runCatching { Reminders.schedule(app, s.reminders) }
        refreshWidget()
    }

    // ---------- backup ----------
    fun exportBackup(uri: Uri) = viewModelScope.launch {
        message = try {
            val n = app.contentResolver.openOutputStream(uri)?.use { BackupIO.export(app, it, settings.value) } ?: error("no file")
            settingsRepo.setLastBackupDate(LocalDate.now().toString())
            "Backed up $n meal${if (n == 1) "" else "s"}"
        } catch (e: Exception) { "Couldn't write the backup." }
    }

    fun exportCsv(uri: Uri) = viewModelScope.launch {
        message = try {
            val n = app.contentResolver.openOutputStream(uri)?.use { BackupIO.exportCsv(app, it) } ?: error("no file")
            "Exported $n meal${if (n == 1) "" else "s"} as CSV"
        } catch (e: Exception) { "Couldn't write the CSV." }
    }

    /** Adds the backup's meals and favorites, and takes its goals and preferences (your API key stays as it is). */
    fun importBackup(uri: Uri) = viewModelScope.launch {
        try {
            val r = app.contentResolver.openInputStream(uri)?.use { BackupIO.import(app, it) } ?: error("no file")
            val b = r.settings
            val cur = settings.value
            saveSettings(
                cur.copy(
                    kcal = b.kcal, protein = b.protein, carbs = b.carbs, fat = b.fat,
                    trainKcal = b.trainKcal, trainProtein = b.trainProtein, trainCarbs = b.trainCarbs, trainFat = b.trainFat,
                    schedule = b.schedule, detectTraining = b.detectTraining, eatBack = b.eatBack, weightUnit = b.weightUnit,
                    illustrate = b.illustrate, reminders = b.reminders, profile = b.profile ?: cur.profile,
                ),
                quiet = true,
            ).join()
            settingsVersion++
            if (health.isConnected()) pushToHealth(dao.all())
            message = "Restored ${r.meals} meal${if (r.meals == 1) "" else "s"} and ${r.favorites} favorite${if (r.favorites == 1) "" else "s"}" +
                if (r.skipped > 0) " · ${r.skipped} already here" else ""
        } catch (e: Exception) {
            message = "That file isn't a Chalkbites backup, or it couldn't be read."
        }
    }

    // ---------- quick macros & copy helpers ----------

    fun quickLogMacros(name: String, type: String, kcal: Int, protein: Int, carbs: Int, fat: Int) = viewModelScope.launch {
        val label = name.trim().ifBlank { "Quick entry" }
        val item = MealItem(
            name = label, grams = 0.0,
            kcal = kcal.toDouble(), protein = protein.toDouble(),
            carbs = carbs.toDouble(), fat = fat.toDouble(),
        )
        val meal = Meal(
            date = day.value.toString(),
            time = LocalTime.now().format(HHMM),
            type = type,
            name = label,
            description = "Quick manual entry",
            context = "",
            itemsJson = json.encodeToString(itemsSerializer, listOf(item)),
            kcal = kcal, protein = protein, carbs = carbs, fat = fat,
            photoPath = null,
            createdAt = System.currentTimeMillis(),
            artPath = null,
        )
        val id = dao.insert(meal)
        pushToHealth(listOf(meal.copy(id = id)))
        refreshWidget()
        message = "Logged $label · $kcal kcal"
    }

    private suspend fun cloneMealForDate(m: Meal, targetDate: String, time: String = m.time): Meal {
        val photoCopy = withContext(Dispatchers.IO) { Photos.copy(app, m.photoPath) }
        val artCopy = withContext(Dispatchers.IO) { Photos.copy(app, m.artPath) }
        val copy = m.copy(
            id = 0,
            date = targetDate,
            time = time,
            photoPath = photoCopy,
            artPath = artCopy,
            createdAt = System.currentTimeMillis(),
        )
        return copy.copy(id = dao.insert(copy))
    }

    fun copyYesterday(onCopied: (List<Meal>) -> Unit = {}) = viewModelScope.launch {
        val targetDate = day.value
        val sourceMeals = dao.forDateOnce(targetDate.minusDays(1).toString())
        if (sourceMeals.isEmpty()) {
            message = "No meals found on ${targetDate.minusDays(1)}."
            return@launch
        }
        val inserted = sourceMeals.map { m -> cloneMealForDate(m, targetDate.toString()) }
        pushToHealth(inserted)
        refreshWidget()
        onCopied(inserted)
    }

    suspend fun loadYesterdaySlots(): List<String> {
        val targetDate = day.value
        val sourceMeals = dao.forDateOnce(targetDate.minusDays(1).toString())
        val order = listOf("Breakfast", "Lunch", "Dinner", "Snack", "Drink")
        return sourceMeals.map { it.type }.distinct().sortedBy { t -> order.indexOf(t).takeIf { it >= 0 } ?: 99 }
    }

    fun copyYesterdaySlot(slotType: String, onCopied: (List<Meal>) -> Unit = {}) = viewModelScope.launch {
        val targetDate = day.value
        val sourceMeals = dao.forDateOnce(targetDate.minusDays(1).toString())
            .filter { it.type.equals(slotType, ignoreCase = true) }
        if (sourceMeals.isEmpty()) {
            message = "No $slotType found yesterday."
            return@launch
        }
        val inserted = sourceMeals.map { m -> cloneMealForDate(m, targetDate.toString()) }
        pushToHealth(inserted)
        refreshWidget()
        onCopied(inserted)
    }

    fun saveComboFromMeals(name: String, selected: List<Meal>) = viewModelScope.launch {
        val clean = name.trim().take(50)
        if (clean.isBlank() || selected.isEmpty()) return@launch
        val combo = MealCombo(
            id = java.util.UUID.randomUUID().toString(),
            name = clean,
            meals = selected.map { m ->
                ComboMeal(
                    name = m.name, type = m.type,
                    kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat,
                    fiber = m.fiber, sugar = m.sugar, sodium = m.sodium, satFat = m.satFat, potassium = m.potassium,
                    itemsJson = m.itemsJson,
                )
            },
        )
        settingsRepo.saveCombos(settings.value.combos + combo)
        message = "Saved combo \"$clean\""
    }

    fun deleteCombo(id: String) = viewModelScope.launch {
        settingsRepo.saveCombos(settings.value.combos.filterNot { it.id == id })
    }

    fun logCombo(combo: MealCombo, onLogged: (List<Meal>) -> Unit = {}) = viewModelScope.launch {
        val targetDate = day.value.toString()
        val nowTime = LocalTime.now().format(HHMM)
        val inserted = combo.meals.mapIndexed { idx, cm ->
            val meal = Meal(
                id = 0, date = targetDate, time = nowTime, type = cm.type,
                name = cm.name, description = "", context = "", itemsJson = cm.itemsJson,
                kcal = cm.kcal, protein = cm.protein, carbs = cm.carbs, fat = cm.fat,
                photoPath = null, artPath = null, createdAt = System.currentTimeMillis() + idx,
                fiber = cm.fiber, sugar = cm.sugar, sodium = cm.sodium, satFat = cm.satFat, potassium = cm.potassium,
            )
            meal.copy(id = dao.insert(meal))
        }
        pushToHealth(inserted)
        refreshWidget()
        onLogged(inserted)
    }

    /** Adjusts the currently loaded meal items & macros using a short natural-language Gemini prompt. */
    fun tweakCurrentMeal(instruction: String, onDone: () -> Unit = {}) {
        val clean = instruction.trim()
        if (clean.isBlank() || tweaking) return
        val s = settings.value
        if (s.apiKey.isBlank()) {
            tweakError = "Add your Gemini API key in Me › Gemini AI."
            return
        }
        val currentItems = items.map { it.toItem(portion) }
        if (currentItems.isEmpty()) return
        tweaking = true
        tweakError = null
        viewModelScope.launch {
            try {
                val updated = gemini.tweakMeal(s.apiKey, s.model, mealName.ifBlank { "Meal" }, currentItems, clean)
                mealName = updated.name.take(80).ifBlank { mealName }
                items.clear()
                items.addAll(updated.items.map(EditItem::from).ifEmpty { listOf(EditItem.blank()) })
                portion = 1.0
                estimate = EstimateState.Ready(updated.note, updated.confidence)
                onDone()
            } catch (e: GeminiException) {
                tweakError = e.message ?: "Couldn't adjust this meal."
            } catch (e: Exception) {
                tweakError = "Couldn't adjust this meal: ${e.message ?: "check connection"}."
            } finally {
                tweaking = false
            }
        }
    }

    fun duplicateToToday(meal: Meal) = viewModelScope.launch {
        val today = LocalDate.now().toString()
        val saved = cloneMealForDate(meal, today, LocalTime.now().format(HHMM))
        pushToHealth(listOf(saved))
        refreshWidget()
        message = "Copied ${meal.name} to today"
    }

    val totalMealCount: StateFlow<Int> = dao.totalMealCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val loggedDateSet: StateFlow<Set<String>> = dao.loggedDates(LocalDate.now().toString())
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Quick-adjust a saved meal's serving size (e.g. 0.5x or 1.5x) right from the Today list. */
    fun scaleMeal(meal: Meal, factor: Double) = viewModelScope.launch {
        if (factor <= 0.0) return@launch
        val scaledItems = runCatching { json.decodeFromString(itemsSerializer, meal.itemsJson) }
            .getOrDefault(emptyList())
            .map {
                it.copy(
                    grams = (it.grams * factor).roundToInt().toDouble(),
                    kcal = (it.kcal * factor).roundToInt().toDouble(),
                    protein = (it.protein * factor).roundToInt().toDouble(),
                    carbs = (it.carbs * factor).roundToInt().toDouble(),
                    fat = (it.fat * factor).roundToInt().toDouble(),
                    fiber = (it.fiber * factor).roundToInt().toDouble(),
                    sugar = (it.sugar * factor).roundToInt().toDouble(),
                    sodium = (it.sodium * factor).roundToInt().toDouble(),
                    satFat = (it.satFat * factor).roundToInt().toDouble(),
                    potassium = (it.potassium * factor).roundToInt().toDouble(),
                )
            }
        val updated = meal.copy(
            kcal = (meal.kcal * factor).roundToInt().coerceAtLeast(1),
            protein = (meal.protein * factor).roundToInt().coerceAtLeast(0),
            carbs = (meal.carbs * factor).roundToInt().coerceAtLeast(0),
            fat = (meal.fat * factor).roundToInt().coerceAtLeast(0),
            fiber = (meal.fiber * factor).roundToInt().coerceAtLeast(0),
            sugar = (meal.sugar * factor).roundToInt().coerceAtLeast(0),
            sodium = (meal.sodium * factor).roundToInt().coerceAtLeast(0),
            satFat = (meal.satFat * factor).roundToInt().coerceAtLeast(0),
            potassium = (meal.potassium * factor).roundToInt().coerceAtLeast(0),
            itemsJson = if (scaledItems.isNotEmpty()) json.encodeToString(itemsSerializer, scaledItems) else meal.itemsJson,
        )
        dao.insert(updated)
        pushToHealth(listOf(updated))
        refreshWidget()
    }

    suspend fun searchMeals(query: String): List<QuickItem> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return dao.search(q).distinctBy { it.name.lowercase() }.take(20).map { m ->
            QuickItem(
                name = m.name, type = m.type, itemsJson = m.itemsJson,
                kcal = m.kcal, protein = m.protein, carbs = m.carbs, fat = m.fat,
                artPath = m.artPath ?: m.photoPath, lastDate = m.date,
            )
        }
    }

    private fun refreshWidget() {
        viewModelScope.launch { runCatching { ChalkbitesWidget().updateAll(app) } }
    }
}
