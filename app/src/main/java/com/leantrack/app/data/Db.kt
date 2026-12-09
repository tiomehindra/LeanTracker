package com.leantrack.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "weights")
data class WeightEntry(@PrimaryKey(autoGenerate = true) val id: Long = 0, val epochMs: Long, val kg: Double)

@Entity(tableName = "measurements")
data class Measurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val waist: Double? = null, val chest: Double? = null, val arm: Double? = null,
    val thigh: Double? = null, val hip: Double? = null
)

@Entity(tableName = "foods")
data class FoodItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val serving: String,
    val kcal: Double, val protein: Double, val carbs: Double, val fat: Double, val fiber: Double,
    val estimated: Boolean = true, val custom: Boolean = false
)

@Entity(tableName = "food_logs")
data class FoodLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, val meal: String, val name: String, val serving: String,
    val kcal: Double, val protein: Double, val carbs: Double, val fat: Double, val fiber: Double
)

@Entity(tableName = "exercise_status", primaryKeys = ["date", "exercise"])
data class ExerciseStatus(val date: String, val exercise: String, val status: String)

@Entity(tableName = "sessions")
data class SessionLog(@PrimaryKey val date: String, val type: String, val completed: Boolean)

@Entity(tableName = "cardio")
data class CardioSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, val kind: String, val minutes: Double, val km: Double,
    val incline: Double?, val avgHr: Int?, val maxHr: Int?,
    val kcal: Double, val kcalEstimated: Boolean, val rpe: Int?
)

@Entity(tableName = "water") data class WaterLog(@PrimaryKey val date: String, val ml: Int)
@Entity(tableName = "sleep") data class SleepLog(@PrimaryKey val date: String, val ok: Boolean)
@Entity(tableName = "overrides") data class ScheduleOverride(@PrimaryKey val date: String, val type: String)

@Dao
interface AppDao {
    @Query("SELECT * FROM weights ORDER BY epochMs DESC") fun weights(): Flow<List<WeightEntry>>
    @Upsert suspend fun upsert(e: WeightEntry)
    @Delete suspend fun delete(e: WeightEntry)
    @Query("SELECT COUNT(*) FROM weights WHERE epochMs BETWEEN :from AND :to")
    suspend fun weightCount(from: Long, to: Long): Int

    @Query("SELECT * FROM measurements ORDER BY date DESC") fun measurements(): Flow<List<Measurement>>
    @Upsert suspend fun upsert(e: Measurement)
    @Delete suspend fun delete(e: Measurement)

    @Query("SELECT * FROM foods ORDER BY name") fun foods(): Flow<List<FoodItem>>
    @Query("SELECT COUNT(*) FROM foods") suspend fun foodCount(): Int
    @Insert suspend fun insertFoods(list: List<FoodItem>)
    @Insert suspend fun insert(e: FoodItem)
    @Delete suspend fun delete(e: FoodItem)

    @Query("SELECT * FROM food_logs ORDER BY date DESC, id DESC") fun foodLogs(): Flow<List<FoodLog>>
    @Insert suspend fun insert(e: FoodLog)
    @Insert suspend fun insertLogs(list: List<FoodLog>)
    @Delete suspend fun delete(e: FoodLog)
    @Query("SELECT COUNT(*) FROM food_logs WHERE date = :d AND meal = 'Lunch'") suspend fun lunchCount(d: String): Int

    @Query("SELECT * FROM exercise_status") fun exStatus(): Flow<List<ExerciseStatus>>
    @Upsert suspend fun upsert(e: ExerciseStatus)
    @Query("DELETE FROM exercise_status WHERE date = :d AND exercise = :e") suspend fun clearExercise(d: String, e: String)

    @Query("SELECT * FROM sessions") fun sessions(): Flow<List<SessionLog>>
    @Upsert suspend fun upsert(e: SessionLog)

    @Query("SELECT * FROM cardio ORDER BY date DESC, id DESC") fun cardio(): Flow<List<CardioSession>>
    @Insert suspend fun insert(e: CardioSession)
    @Delete suspend fun delete(e: CardioSession)

    @Query("SELECT * FROM water") fun water(): Flow<List<WaterLog>>
    @Upsert suspend fun upsert(e: WaterLog)

    @Query("SELECT * FROM sleep") fun sleep(): Flow<List<SleepLog>>
    @Upsert suspend fun upsert(e: SleepLog)

    @Query("SELECT * FROM overrides") fun overrides(): Flow<List<ScheduleOverride>>
    @Query("SELECT type FROM overrides WHERE date = :d") suspend fun overrideOn(d: String): String?
    @Upsert suspend fun upsert(e: ScheduleOverride)
    @Query("DELETE FROM overrides WHERE date = :d") suspend fun clearOverride(d: String)
}

@Database(
    entities = [WeightEntry::class, Measurement::class, FoodItem::class, FoodLog::class, ExerciseStatus::class,
        SessionLog::class, CardioSession::class, WaterLog::class, SleepLog::class, ScheduleOverride::class],
    version = 1, exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var inst: AppDatabase? = null
        fun get(c: Context): AppDatabase = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(c.applicationContext, AppDatabase::class.java, "leantrack.db")
                .build().also { inst = it }
        }
    }
}
