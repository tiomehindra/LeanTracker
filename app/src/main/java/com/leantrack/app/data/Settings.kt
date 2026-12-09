package com.leantrack.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.ds by preferencesDataStore("leantrack_settings")

data class Reminder(val enabled: Boolean, val minutes: Int)

data class Settings(
    val loaded: Boolean = false,
    val age: Int = 30,
    val heightCm: Double = 165.0,
    val startWeight: Double = 73.0,
    val startDate: String = "",
    val targetInitial: Double = 69.5,
    val targetLong: Double = 66.5,
    val kcal: Int = 1600, val protein: Int = 120, val carbs: Int = 167, val fat: Int = 50,
    val fiber: Int = 25, val waterMl: Int = 2000,
    val rWeight: Reminder = Reminder(true, 7 * 60),
    val rLunch: Reminder = Reminder(true, 12 * 60),
    val rWorkout: Reminder = Reminder(true, 19 * 60),
    val rHabits: Reminder = Reminder(true, 21 * 60),
    val eventDate: String = "", val eventKm: Double = 5.0, val eventTargetMin: Int = 35,
    val ability: String = "Beginner (run/walk)",
    val raceChecklist: Set<String> = emptySet(), val raceResultMin: String = "",
    val seeded: Boolean = false
) {
    val event: LocalDate? get() = runCatching { LocalDate.parse(eventDate) }.getOrNull()
}

object K {
    val AGE = intPreferencesKey("age")
    val HEIGHT = doublePreferencesKey("height")
    val START_W = doublePreferencesKey("start_w")
    val START_D = stringPreferencesKey("start_d")
    val T_INIT = doublePreferencesKey("t_init")
    val T_LONG = doublePreferencesKey("t_long")
    val KCAL = intPreferencesKey("kcal")
    val PROTEIN = intPreferencesKey("protein")
    val CARBS = intPreferencesKey("carbs")
    val FAT = intPreferencesKey("fat")
    val FIBER = intPreferencesKey("fiber")
    val WATER = intPreferencesKey("water")
    val EV_DATE = stringPreferencesKey("ev_date")
    val EV_KM = doublePreferencesKey("ev_km")
    val EV_TARGET = intPreferencesKey("ev_target")
    val ABILITY = stringPreferencesKey("ability")
    val CHECKLIST = stringSetPreferencesKey("race_checklist")
    val RESULT = stringPreferencesKey("race_result")
    val SEEDED = booleanPreferencesKey("seeded")
    fun remOn(n: String) = booleanPreferencesKey("r_${n}_on")
    fun remMin(n: String) = intPreferencesKey("r_${n}_min")
}

class SettingsStore(private val ctx: Context) {
    private fun rem(p: Preferences, n: String, def: Int) =
        Reminder(p[K.remOn(n)] ?: true, p[K.remMin(n)] ?: def)

    val flow: Flow<Settings> = ctx.ds.data.map { p ->
        val d = Settings()
        Settings(
            loaded = true,
            age = p[K.AGE] ?: d.age, heightCm = p[K.HEIGHT] ?: d.heightCm,
            startWeight = p[K.START_W] ?: d.startWeight, startDate = p[K.START_D] ?: "",
            targetInitial = p[K.T_INIT] ?: d.targetInitial, targetLong = p[K.T_LONG] ?: d.targetLong,
            kcal = p[K.KCAL] ?: d.kcal, protein = p[K.PROTEIN] ?: d.protein, carbs = p[K.CARBS] ?: d.carbs,
            fat = p[K.FAT] ?: d.fat, fiber = p[K.FIBER] ?: d.fiber, waterMl = p[K.WATER] ?: d.waterMl,
            rWeight = rem(p, "weight", 7 * 60), rLunch = rem(p, "lunch", 12 * 60),
            rWorkout = rem(p, "workout", 19 * 60), rHabits = rem(p, "habits", 21 * 60),
            eventDate = p[K.EV_DATE] ?: "", eventKm = p[K.EV_KM] ?: d.eventKm,
            eventTargetMin = p[K.EV_TARGET] ?: d.eventTargetMin, ability = p[K.ABILITY] ?: d.ability,
            raceChecklist = p[K.CHECKLIST] ?: emptySet(), raceResultMin = p[K.RESULT] ?: "",
            seeded = p[K.SEEDED] ?: false
        )
    }

    suspend fun current(): Settings = flow.first()
    suspend fun edit(block: (MutablePreferences) -> Unit) { ctx.ds.edit { block(it) } }
}
