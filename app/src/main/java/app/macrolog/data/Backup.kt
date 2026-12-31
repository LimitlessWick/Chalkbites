package app.macrolog.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.util.UUID

@Serializable
data class BackupMeal(
    val date: String, val time: String, val type: String, val name: String,
    val description: String = "", val context: String = "", val itemsJson: String = "[]",
    val kcal: Int, val protein: Int, val carbs: Int, val fat: Int, val createdAt: Long,
    val drawing: String? = null,
    val fiber: Int = 0, val sugar: Int = 0, val sodium: Int = 0, val satFat: Int = 0, val potassium: Int = 0,
)

@Serializable
data class BackupFavorite(
    val name: String, val type: String, val itemsJson: String = "[]",
    val kcal: Int, val protein: Int, val carbs: Int, val fat: Int, val createdAt: Long,
    val drawing: String? = null,
    val fiber: Int = 0, val sugar: Int = 0, val sodium: Int = 0, val satFat: Int = 0, val potassium: Int = 0,
)

@Serializable
data class BackupSettings(
    val kcal: Int, val protein: Int, val carbs: Int, val fat: Int,
    val trainKcal: Int, val trainProtein: Int, val trainCarbs: Int, val trainFat: Int,
    val schedule: String, val detectTraining: Boolean, val eatBack: Int, val weightUnit: String,
    val illustrate: Boolean, val reminders: List<Reminder> = DEFAULT_REMINDERS, val profile: Profile? = null,
)

@Serializable
data class Backup(
    val app: String = "Chalkbites",
    val version: Int = 2,
    val exportedAt: String,
    val settings: BackupSettings,
    val meals: List<BackupMeal>,
    val favorites: List<BackupFavorite>,
)

data class ImportResult(val meals: Int, val skipped: Int, val favorites: Int, val settings: BackupSettings)

/**
 * Backup file: every meal and favorite (with its chalk drawing), plus goals and preferences.
 * Photos aren't included, to keep the file small; the drawings are. The API key is never included.
 */
object BackupIO {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false; encodeDefaults = true }

    suspend fun export(context: Context, out: OutputStream, s: AppSettings) = withContext(Dispatchers.IO) {
        val dao = AppDb.get(context).meals()
        fun svg(path: String?) = path?.takeIf { it.endsWith(".svg") }?.let(::File)?.takeIf { it.exists() }?.readText()
        val backup = Backup(
            exportedAt = LocalDateTime.now().toString(),
            settings = BackupSettings(
                s.kcal, s.protein, s.carbs, s.fat, s.trainKcal, s.trainProtein, s.trainCarbs, s.trainFat,
                s.schedule, s.detectTraining, s.eatBack, s.weightUnit, s.illustrate, s.reminders, s.profile,
            ),
            meals = dao.all().sortedBy { it.date + it.time }.map {
                BackupMeal(
                    it.date, it.time, it.type, it.name, it.description, it.context, it.itemsJson,
                    it.kcal, it.protein, it.carbs, it.fat, it.createdAt, svg(it.artPath),
                    it.fiber, it.sugar, it.sodium, it.satFat, it.potassium,
                )
            },
            favorites = dao.allFavorites().map {
                BackupFavorite(
                    it.name, it.type, it.itemsJson, it.kcal, it.protein, it.carbs, it.fat, it.createdAt, svg(it.artPath),
                    it.fiber, it.sugar, it.sodium, it.satFat, it.potassium,
                )
            },
        )
        out.bufferedWriter().use { it.write(json.encodeToString(Backup.serializer(), backup)) }
        backup.meals.size
    }

    /** Adds what isn't already here; meals already in the log (same date, time, name and creation time) are skipped. */
    suspend fun import(context: Context, input: InputStream): ImportResult = withContext(Dispatchers.IO) {
        val text = input.bufferedReader().use { it.readText() }
        val backup = json.decodeFromString(Backup.serializer(), text)
        require(backup.app == "Chalkbites") { "Not a Chalkbites backup" }
        val dao = AppDb.get(context).meals()
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val bannedSvg = Regex("<(script|image|foreignObject|iframe|use)\\b|href\\s*=|\\son\\w+\\s*=", RegexOption.IGNORE_CASE)
        fun saveSvg(svg: String?): String? = svg?.takeIf {
            it.trimStart().startsWith("<svg") && !bannedSvg.containsMatchIn(it)
        }?.let {
            File(dir, "${UUID.randomUUID()}.svg").apply { writeText(it) }.absolutePath
        }
        var added = 0
        var skipped = 0
        for (m in backup.meals) {
            if (dao.countSame(m.date, m.time, m.name, m.createdAt) > 0) { skipped++; continue }
            dao.insert(
                Meal(
                    date = m.date, time = m.time, type = m.type, name = m.name, description = m.description,
                    context = m.context, itemsJson = m.itemsJson, kcal = m.kcal, protein = m.protein,
                    carbs = m.carbs, fat = m.fat, photoPath = null, createdAt = m.createdAt, artPath = saveSvg(m.drawing),
                    fiber = m.fiber, sugar = m.sugar, sodium = m.sodium, satFat = m.satFat, potassium = m.potassium,
                )
            )
            added++
        }
        var favs = 0
        for (f in backup.favorites) {
            if (dao.favoriteNamed(f.name) != null) continue
            dao.insertFavorite(
                Favorite(
                    name = f.name, type = f.type, itemsJson = f.itemsJson, kcal = f.kcal, protein = f.protein,
                    carbs = f.carbs, fat = f.fat, artPath = saveSvg(f.drawing), createdAt = f.createdAt,
                    fiber = f.fiber, sugar = f.sugar, sodium = f.sodium, satFat = f.satFat, potassium = f.potassium,
                )
            )
            favs++
        }
        ImportResult(added, skipped, favs, backup.settings)
    }

    /** A spreadsheet-friendly list of every meal. */
    suspend fun exportCsv(context: Context, out: OutputStream) = withContext(Dispatchers.IO) {
        val meals = AppDb.get(context).meals().all().sortedBy { it.date + it.time }
        fun q(v: Any?): String {
            val s = v?.toString().orEmpty()
            return if (s.any { it == ',' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
        }
        out.bufferedWriter().use { w ->
            w.write("date,time,type,name,kcal,protein_g,carbs_g,fat_g,fiber_g,sugar_g,sodium_mg,sat_fat_g,potassium_mg,description\n")
            meals.forEach { m ->
                w.write(listOf(m.date, m.time, m.type, m.name, m.kcal, m.protein, m.carbs, m.fat, m.fiber, m.sugar, m.sodium, m.satFat, m.potassium, m.description).joinToString(",") { q(it) })
                w.write("\n")
            }
        }
        meals.size
    }
}
