package com.leantrack.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.MutablePreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.leantrack.app.data.*
import com.leantrack.app.domain.Snapshot
import com.leantrack.app.domain.buildCsv
import com.leantrack.app.notify.Reminders
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

@Suppress("UNCHECKED_CAST")
class AppVM(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).dao()
    private val store = SettingsStore(app)

    val settings: StateFlow<Settings> = store.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val snap: StateFlow<Snapshot> = combine(
        listOf<Flow<Any>>(
            dao.weights(), dao.foodLogs(), dao.sessions(), dao.exStatus(), dao.cardio(),
            dao.water(), dao.sleep(), dao.overrides(), dao.measurements(), dao.foods()
        )
    ) { a ->
        Snapshot(
            a[0] as List<WeightEntry>, a[1] as List<FoodLog>, a[2] as List<SessionLog>,
            a[3] as List<ExerciseStatus>, a[4] as List<CardioSession>, a[5] as List<WaterLog>,
            a[6] as List<SleepLog>, a[7] as List<ScheduleOverride>, a[8] as List<Measurement>,
            a[9] as List<FoodItem>
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Snapshot())

    /** Local calendar date; refreshed on every resume so the daily checklist rolls over at midnight. */
    var today: LocalDate by mutableStateOf(LocalDate.now())
        private set

    fun refreshDate() { today = LocalDate.now() }

    init {
        viewModelScope.launch {
            if (dao.foodCount() == 0) dao.insertFoods(SeedFoods.list)
            val s = store.current()
            if (!s.seeded) {
                store.edit { it[K.SEEDED] = true; it[K.START_D] = LocalDate.now().toString() }
                if (dao.weightCount(0, Long.MAX_VALUE) == 0)
                    dao.upsert(WeightEntry(epochMs = System.currentTimeMillis(), kg = s.startWeight))
            }
            settings.filter { it.loaded }.collect { Reminders.scheduleAll(getApplication(), it) }
        }
    }

    fun edit(block: (MutablePreferences) -> Unit) { viewModelScope.launch { store.edit(block) } }

    fun saveWeight(e: WeightEntry) { viewModelScope.launch { dao.upsert(e) } }
    fun deleteWeight(e: WeightEntry) { viewModelScope.launch { dao.delete(e) } }
    fun saveMeasurement(e: Measurement) { viewModelScope.launch { dao.upsert(e) } }
    fun deleteMeasurement(e: Measurement) { viewModelScope.launch { dao.delete(e) } }

    fun addFoodLog(l: FoodLog) { viewModelScope.launch { dao.insert(l) } }
    fun deleteFoodLog(l: FoodLog) { viewModelScope.launch { dao.delete(l) } }
    fun saveFood(f: FoodItem) { viewModelScope.launch { dao.insert(f) } }
    fun deleteFood(f: FoodItem) { viewModelScope.launch { dao.delete(f) } }
    fun copyMeal(from: String, to: String, meal: String) {
        viewModelScope.launch {
            val src = snap.value.foodLogs.filter { it.date == from && it.meal == meal }
            dao.insertLogs(src.map { it.copy(id = 0, date = to) })
        }
    }

    fun setExercise(date: String, ex: String, status: String?) {
        viewModelScope.launch { if (status == null) dao.clearExercise(date, ex) else dao.upsert(ExerciseStatus(date, ex, status)) }
    }
    fun setSession(date: String, type: String, done: Boolean) { viewModelScope.launch { dao.upsert(SessionLog(date, type, done)) } }
    fun setOverride(date: String, type: String?) {
        viewModelScope.launch { if (type == null) dao.clearOverride(date) else dao.upsert(ScheduleOverride(date, type)) }
    }

    fun addCardio(c: CardioSession) { viewModelScope.launch { dao.insert(c) } }
    fun deleteCardio(c: CardioSession) { viewModelScope.launch { dao.delete(c) } }

    fun adjustWater(date: String, delta: Int) {
        viewModelScope.launch { dao.upsert(WaterLog(date, (snap.value.waterMl(date) + delta).coerceAtLeast(0))) }
    }
    fun setSleep(date: String, ok: Boolean) { viewModelScope.launch { dao.upsert(SleepLog(date, ok)) } }

    fun csv(): String = buildCsv(snap.value, settings.value)
}
