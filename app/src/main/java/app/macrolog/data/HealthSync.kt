package app.macrolog.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class HealthState { Unavailable, NeedsInstall, Disconnected, Connected }

/**
 * Health Connect link.
 * Writes: each logged meal as a NutritionRecord, keyed by "macrolog-<meal id>" so a rewrite updates it.
 * Reads (optional): calories burned, workouts and weight, to set the day's goals and show weight trends.
 */
class HealthSync(private val context: Context) {
    val writePermission = HealthPermission.getWritePermission(NutritionRecord::class)
    val burnedPermission = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
    val exercisePermission = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    val weightPermission = HealthPermission.getReadPermission(WeightRecord::class)
    val permissions = setOf(writePermission)
    val readPermissions = setOf(burnedPermission, exercisePermission, weightPermission)
    val allPermissions = permissions + readPermissions

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    fun sdkStatus(): Int = HealthConnectClient.getSdkStatus(context)

    suspend fun granted(): Set<String> =
        if (sdkStatus() != HealthConnectClient.SDK_AVAILABLE) emptySet()
        else runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    suspend fun state(): HealthState = when (sdkStatus()) {
        HealthConnectClient.SDK_AVAILABLE ->
            if (granted().containsAll(permissions)) HealthState.Connected else HealthState.Disconnected
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthState.NeedsInstall
        else -> HealthState.Unavailable
    }

    suspend fun isConnected() = state() == HealthState.Connected
    suspend fun canReadAll() = granted().containsAll(readPermissions)

    // ---------- writing meals ----------

    /** Inserts or updates the records for these meals. Does nothing if not connected. */
    suspend fun write(meals: List<Meal>) {
        if (meals.isEmpty() || !isConnected()) return
        meals.chunked(500).forEach { batch -> client.insertRecords(batch.map(::toRecord)) }
    }

    suspend fun delete(meal: Meal) {
        if (!isConnected()) return
        client.deleteRecords(NutritionRecord::class, recordIdsList = emptyList(), clientRecordIdsList = listOf(clientId(meal)))
    }

    // ---------- reading ----------

    /** Active calories burned on a day, or null if not allowed or unavailable. */
    suspend fun burnedOn(date: LocalDate): Double? {
        if (burnedPermission !in granted()) return null
        val (start, end) = dayRange(date)
        val result = client.aggregate(
            AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), TimeRangeFilter.between(start, end))
        )
        return result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
    }

    /** Whether any workout was recorded on a day (from your gym tracker, watch, etc.). Null if not allowed. */
    suspend fun exercisedOn(date: LocalDate): Boolean? {
        if (exercisePermission !in granted()) return null
        val (start, end) = dayRange(date)
        return client.readRecords(
            ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(start, end), pageSize = 1)
        ).records.isNotEmpty()
    }

    /** Days with a workout in a range. Empty if not allowed. */
    suspend fun exerciseDays(from: LocalDate, to: LocalDate): Set<LocalDate> {
        if (exercisePermission !in granted()) return emptySet()
        val zone = ZoneId.systemDefault()
        return client.readRecords(
            ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(dayRange(from).first, dayRange(to).second))
        ).records.map { it.startTime.atZone(zone).toLocalDate() }.toSet()
    }

    /** Last weigh-in of each day in a range, in kilograms. Empty if not allowed. */
    suspend fun weights(from: LocalDate, to: LocalDate): List<Pair<LocalDate, Double>> {
        if (weightPermission !in granted()) return emptyList()
        val zone = ZoneId.systemDefault()
        return client.readRecords(
            ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.between(dayRange(from).first, dayRange(to).second))
        ).records
            .sortedBy { it.time }
            .associate { it.time.atZone(zone).toLocalDate() to it.weight.inKilograms }
            .toList()
            .sortedBy { it.first }
    }

    // ---------- system screens ----------

    /** Opens Health Connect's own settings, where access can be reviewed or revoked. */
    fun settingsIntent() = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)

    /** Play Store page for installing or updating Health Connect on Android 13 and below. */
    fun installIntent() = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=com.google.android.apps.healthdata&url=healthconnect%3A%2F%2Fonboarding"),
    ).setPackage("com.android.vending").putExtra("overlay", true).putExtra("callerId", context.packageName)

    private fun dayRange(date: LocalDate): Pair<Instant, Instant> {
        val zone = ZoneId.systemDefault()
        return date.atStartOfDay(zone).toInstant() to date.plusDays(1).atStartOfDay(zone).toInstant()
    }

    private fun clientId(m: Meal) = "macrolog-${m.id}"

    private fun toRecord(m: Meal): NutritionRecord {
        val zone = ZoneId.systemDefault()
        val time = runCatching { LocalTime.parse(m.time) }.getOrDefault(LocalTime.NOON)
        val start = LocalDateTime.of(LocalDate.parse(m.date), time).atZone(zone)
        val end = start.plusMinutes(15)
        return NutritionRecord(
            startTime = start.toInstant(),
            startZoneOffset = start.offset,
            endTime = end.toInstant(),
            endZoneOffset = end.offset,
            metadata = Metadata.manualEntry(
                clientRecordId = clientId(m),
                clientRecordVersion = System.currentTimeMillis(),
            ),
            name = m.name,
            mealType = when (m.type) {
                "Breakfast" -> MealType.MEAL_TYPE_BREAKFAST
                "Lunch" -> MealType.MEAL_TYPE_LUNCH
                "Dinner" -> MealType.MEAL_TYPE_DINNER
                "Snack", "Drink" -> MealType.MEAL_TYPE_SNACK
                else -> MealType.MEAL_TYPE_UNKNOWN
            },
            energy = Energy.kilocalories(m.kcal.toDouble()),
            protein = Mass.grams(m.protein.toDouble()),
            totalCarbohydrate = Mass.grams(m.carbs.toDouble()),
            totalFat = Mass.grams(m.fat.toDouble()),
        )
    }
}
