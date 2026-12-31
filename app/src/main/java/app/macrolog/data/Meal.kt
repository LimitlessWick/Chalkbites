package app.macrolog.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** One component of a meal, as Gemini AI estimates it (or you type it). */
@Serializable
data class MealItem(
    val name: String = "Item",
    val grams: Double = 0.0,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val satFat: Double = 0.0,
    val potassium: Double = 0.0,
)

@Entity(tableName = "meals")
data class Meal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,          // yyyy-MM-dd
    val time: String,          // HH:mm
    val type: String,          // Breakfast / Lunch / Dinner / Snack
    val name: String,
    val description: String,
    val context: String,       // comma-separated quick-context tags
    val itemsJson: String,     // List<MealItem> as JSON
    val kcal: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val photoPath: String?,
    val createdAt: Long,
    val artPath: String? = null,   // the generated illustration shown in place of the photo
    val fiber: Int = 0,
    val sugar: Int = 0,
    val sodium: Int = 0,
    val satFat: Int = 0,
    val potassium: Int = 0,
)

/** A meal saved for one-tap re-logging. */
@Entity(tableName = "favorites")
data class Favorite(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val itemsJson: String,
    val kcal: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val artPath: String?,      // its own copy of the drawing
    val createdAt: Long,
    val fiber: Int = 0,
    val sugar: Int = 0,
    val sodium: Int = 0,
    val satFat: Int = 0,
    val potassium: Int = 0,
)

/** One day's totals, for trends and the widget. */
data class DayTotal(
    val date: String,
    val kcal: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val meals: Int,
    val fiber: Int = 0,
    val sugar: Int = 0,
    val sodium: Int = 0,
    val satFat: Int = 0,
    val potassium: Int = 0,
)

@Dao
interface MealDao {
    @Query("SELECT * FROM meals WHERE date = :date ORDER BY time, createdAt")
    fun forDate(date: String): Flow<List<Meal>>

    @Query("SELECT * FROM meals WHERE date = :date ORDER BY time, createdAt")
    suspend fun forDateOnce(date: String): List<Meal>

    @Query("SELECT * FROM meals WHERE name LIKE '%' || :q || '%' OR description LIKE '%' || :q || '%' ORDER BY createdAt DESC LIMIT 40")
    suspend fun search(q: String): List<Meal>

    @Query("SELECT * FROM meals")
    suspend fun all(): List<Meal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(meal: Meal): Long

    @Delete
    suspend fun delete(meal: Meal)

    /** Attaches an illustration that finished drawing after its meal was already saved. */
    @Query("UPDATE meals SET artPath = :art WHERE photoPath = :photo")
    suspend fun setArt(photo: String, art: String): Int

    @Query(
        "SELECT date, SUM(kcal) AS kcal, SUM(protein) AS protein, SUM(carbs) AS carbs, SUM(fat) AS fat, " +
            "COUNT(*) AS meals, SUM(fiber) AS fiber, SUM(sugar) AS sugar, SUM(sodium) AS sodium, " +
            "SUM(satFat) AS satFat, SUM(potassium) AS potassium " +
            "FROM meals WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date"
    )
    fun dailyTotals(from: String, to: String): Flow<List<DayTotal>>

    @Query(
        "SELECT date, SUM(kcal) AS kcal, SUM(protein) AS protein, SUM(carbs) AS carbs, SUM(fat) AS fat, " +
            "COUNT(*) AS meals, SUM(fiber) AS fiber, SUM(sugar) AS sugar, SUM(sodium) AS sodium, " +
            "SUM(satFat) AS satFat, SUM(potassium) AS potassium " +
            "FROM meals WHERE date = :date GROUP BY date"
    )
    suspend fun totalFor(date: String): DayTotal?

    @Query(
        "SELECT date, SUM(kcal) AS kcal, SUM(protein) AS protein, SUM(carbs) AS carbs, SUM(fat) AS fat, " +
            "COUNT(*) AS meals, SUM(fiber) AS fiber, SUM(sugar) AS sugar, SUM(sodium) AS sodium, " +
            "SUM(satFat) AS satFat, SUM(potassium) AS potassium " +
            "FROM meals WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date"
    )
    suspend fun dailyTotalsOnce(from: String, to: String): List<DayTotal>

    /** Every day with at least one meal, newest first, for the streak. */
    @Query("SELECT DISTINCT date FROM meals WHERE date <= :today ORDER BY date DESC LIMIT 1000")
    fun loggedDates(today: String): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM meals")
    fun totalMealCount(): Flow<Int>

    @Query("SELECT * FROM meals WHERE date >= :from ORDER BY createdAt DESC LIMIT 80")
    fun recent(from: String): Flow<List<Meal>>

    @Query("SELECT * FROM favorites ORDER BY name COLLATE NOCASE")
    fun favorites(): Flow<List<Favorite>>

    @Query("SELECT * FROM favorites WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun favoriteNamed(name: String): Favorite?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: Favorite): Long

    @Delete
    suspend fun deleteFavorite(favorite: Favorite)

    @Query("SELECT * FROM favorites")
    suspend fun allFavorites(): List<Favorite>

    @Query("SELECT COUNT(*) FROM meals WHERE date = :date AND type = :type")
    suspend fun countOfType(date: String, type: String): Int

    @Query("SELECT COUNT(*) FROM meals WHERE date = :date AND time = :time AND name = :name AND createdAt = :createdAt")
    suspend fun countSame(date: String, time: String, name: String, createdAt: Long): Int
}

@Database(entities = [Meal::class, Favorite::class], version = 4, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun meals(): MealDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meals ADD COLUMN artPath TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favorites` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, `type` TEXT NOT NULL, `itemsJson` TEXT NOT NULL, `kcal` INTEGER NOT NULL, " +
                        "`protein` INTEGER NOT NULL, `carbs` INTEGER NOT NULL, `fat` INTEGER NOT NULL, `artPath` TEXT, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("meals", "favorites").forEach { table ->
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `fiber` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `sugar` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `sodium` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `satFat` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `potassium` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        @Volatile private var instance: AppDb? = null
        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "macrolog.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build().also { instance = it }
        }
    }
}
