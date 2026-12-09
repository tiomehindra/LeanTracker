package com.leantrack.app.domain

import com.leantrack.app.data.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object Fmt {
    private val date = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val long = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.ENGLISH)
    private val short = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
    fun d(x: LocalDate): String = x.format(date)
    fun dLong(x: LocalDate): String = x.format(long)
    fun dShort(x: LocalDate): String = x.format(short)
    fun n1(v: Double): String = String.format(Locale.US, "%.1f", v)
    fun n0(v: Double): String = String.format(Locale.US, "%.0f", v)
    fun n2(v: Double): String = String.format(Locale.US, "%.2f", v)
    fun pace(minPerKm: Double): String {
        if (minPerKm.isNaN() || minPerKm.isInfinite() || minPerKm <= 0) return "–"
        val m = minPerKm.toInt(); val s = ((minPerKm - m) * 60).toInt()
        return String.format(Locale.US, "%d:%02d /km", m, s)
    }
}

fun String.num(): Double? = replace(',', '.').trim().toDoubleOrNull()
fun parseDate(s: String): LocalDate? = runCatching { LocalDate.parse(s.trim()) }.getOrNull()
fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
fun bmi(kg: Double, cm: Double): Double = if (cm > 0) kg / ((cm / 100) * (cm / 100)) else 0.0

fun estimateKcal(kind: String, minutes: Double, km: Double, kg: Double): Double {
    val hours = minutes / 60.0
    val speed = if (hours > 0) km / hours else 0.0
    val met = when (kind) {
        "Cycling" -> 6.8
        "Outdoor run", "Jog" -> (if (speed > 0) speed * 1.0 else 7.0).coerceIn(6.0, 12.0)
        else -> 3.5
    }
    return met * kg * hours
}

data class Totals(val kcal: Double = 0.0, val p: Double = 0.0, val c: Double = 0.0, val f: Double = 0.0, val fiber: Double = 0.0)

data class HabitStatus(
    val calorie: Boolean, val protein: Boolean, val water: Boolean,
    val exercise: Boolean, val sleep: Boolean, val weight: Boolean
) {
    val done get() = listOf(calorie, protein, water, exercise, sleep, weight).count { it }
    val pct get() = done * 100 / 6
}

@Suppress("UNCHECKED_CAST")
class Snapshot(
    val weights: List<WeightEntry> = emptyList(),
    val foodLogs: List<FoodLog> = emptyList(),
    val sessions: List<SessionLog> = emptyList(),
    val exStatus: List<ExerciseStatus> = emptyList(),
    val cardio: List<CardioSession> = emptyList(),
    val water: List<WaterLog> = emptyList(),
    val sleep: List<SleepLog> = emptyList(),
    val overrides: List<ScheduleOverride> = emptyList(),
    val measurements: List<Measurement> = emptyList(),
    val foods: List<FoodItem> = emptyList()
) {
    val overrideMap: Map<String, String> by lazy { overrides.associate { it.date to it.type } }

    fun totals(d: String): Totals {
        val l = foodLogs.filter { it.date == d }
        return Totals(l.sumOf { it.kcal }, l.sumOf { it.protein }, l.sumOf { it.carbs }, l.sumOf { it.fat }, l.sumOf { it.fiber })
    }

    fun hasFood(d: String) = foodLogs.any { it.date == d }
    fun waterMl(d: String) = water.firstOrNull { it.date == d }?.ml ?: 0
    fun sleepOk(d: String) = sleep.firstOrNull { it.date == d }?.ok ?: false

    fun type(d: LocalDate, set: Settings) = Sched.forDate(d, overrideMap, set.event)

    fun sessionDone(d: LocalDate, t: SessionType): Boolean {
        val k = d.toString()
        if (sessions.any { it.date == k && it.completed }) return true
        return (t == SessionType.CARDIO || t == SessionType.RACE) && cardio.any { it.date == k }
    }

    fun weightOn(d: LocalDate) = weights.any { it.epochMs.toLocalDate() == d }
    fun currentWeight(set: Settings) = weights.firstOrNull()?.kg ?: set.startWeight

    fun avgWeight(from: LocalDate, to: LocalDate): Double? {
        val l = weights.filter { val x = it.epochMs.toLocalDate(); !x.isBefore(from) && !x.isAfter(to) }
        return if (l.isEmpty()) null else l.map { it.kg }.average()
    }

    fun habits(d: LocalDate, set: Settings): HabitStatus {
        val k = d.toString(); val t = type(d, set); val tot = totals(k)
        return HabitStatus(
            calorie = hasFood(k) && tot.kcal <= set.kcal * 1.05,
            protein = tot.p >= set.protein,
            water = waterMl(k) >= set.waterMl,
            exercise = if (Sched.isTraining(t)) sessionDone(d, t) else true,
            sleep = sleepOk(k),
            weight = if (d.dayOfWeek in Sched.weighDays) weightOn(d) else true
        )
    }

    fun streak(today: LocalDate, set: Settings): Int {
        var s = 0; var d = today
        if (habits(d, set).pct < 80) d = d.minusDays(1) // today still in progress
        while (habits(d, set).pct >= 80 && s < 365) { s++; d = d.minusDays(1) }
        return s
    }

    fun weeklyConsistency(today: LocalDate, set: Settings): Int =
        (0..6).map { habits(today.minusDays(it.toLong()), set).pct }.average().toInt()

    fun lastMeasure(sel: (Measurement) -> Double?): Pair<Double, Double>? {
        val v = measurements.mapNotNull { sel(it) }  // newest first
        return if (v.size >= 2) v.last() to v.first() else null
    }
}

fun weightInsight(s: Snapshot, today: LocalDate): String {
    val cur = s.avgWeight(today.minusDays(6), today)
    val prev = s.avgWeight(today.minusDays(13), today.minusDays(7))
    if (cur == null || prev == null)
        return "Log a few weigh-ins across two weeks to see a trend. Day-to-day changes are mostly water and food, not fat."
    val d = cur - prev
    val a = Fmt.n2(kotlin.math.abs(d))
    return when {
        d < -0.75 -> "Your 7-day average fell $a kg, faster than the suggested 0.25–0.5 kg/week. Make sure intake is adequate to protect muscle."
        d <= -0.2 -> "Your 7-day average fell $a kg. That is within a sustainable pace."
        d < 0.2 -> "Your 7-day average is roughly flat. Judge a plateau over 2–3 weeks, and check measurements too."
        else -> "Your 7-day average rose $a kg. Water, salt and meal timing can explain this. Watch one more week before changing anything."
    }
}

data class WeekReport(
    val start: LocalDate, val avgWeight: Double?, val workouts: Int, val scheduled: Int,
    val cardioMin: Double, val runKm: Double, val avgKcal: Double?, val avgProtein: Double?
)

fun weekReport(s: Snapshot, set: Settings, start: LocalDate, today: LocalDate): WeekReport {
    val days = (0..6).map { start.plusDays(it.toLong()) }.filter { !it.isAfter(today) }
    var sched = 0; var done = 0
    days.forEach { d ->
        val t = s.type(d, set)
        if (Sched.isTraining(t)) { sched++; if (s.sessionDone(d, t)) done++ }
    }
    val keys = days.map { it.toString() }.toSet()
    val c = s.cardio.filter { it.date in keys }
    val logged = days.filter { s.hasFood(it.toString()) }
    return WeekReport(
        start, s.avgWeight(start, start.plusDays(6)), done, sched,
        c.sumOf { it.minutes }, c.filter { it.kind == "Outdoor run" || it.kind == "Jog" || it.kind == "Treadmill run" }.sumOf { it.km },
        if (logged.isEmpty()) null else logged.map { s.totals(it.toString()).kcal }.average(),
        if (logged.isEmpty()) null else logged.map { s.totals(it.toString()).p }.average()
    )
}

fun mondayOf(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - 1).toLong())

fun buildCsv(s: Snapshot, set: Settings): String {
    val sb = StringBuilder()
    fun q(x: String) = "\"" + x.replace("\"", "\"\"") + "\""
    sb.append("# WEIGHT\ndate,time,kg\n")
    s.weights.sortedBy { it.epochMs }.forEach {
        val z = Instant.ofEpochMilli(it.epochMs).atZone(ZoneId.systemDefault())
        sb.append("${z.toLocalDate()},${z.toLocalTime().withSecond(0).withNano(0)},${it.kg}\n")
    }
    sb.append("\n# MEASUREMENTS_CM\ndate,waist,chest,upper_arm,thigh,hip\n")
    s.measurements.sortedBy { it.date }.forEach {
        sb.append("${it.date},${it.waist ?: ""},${it.chest ?: ""},${it.arm ?: ""},${it.thigh ?: ""},${it.hip ?: ""}\n")
    }
    sb.append("\n# CARDIO\ndate,type,minutes,km,incline,avg_hr,max_hr,kcal,kcal_is_estimate,rpe\n")
    s.cardio.sortedBy { it.date }.forEach {
        sb.append("${it.date},${q(it.kind)},${it.minutes},${it.km},${it.incline ?: ""},${it.avgHr ?: ""},${it.maxHr ?: ""},${Fmt.n0(it.kcal)},${it.kcalEstimated},${it.rpe ?: ""}\n")
    }
    sb.append("\n# WORKOUT_SESSIONS\ndate,type,completed\n")
    s.sessions.sortedBy { it.date }.forEach { sb.append("${it.date},${it.type},${it.completed}\n") }
    sb.append("\n# NUTRITION_DAILY_TOTALS\ndate,kcal,protein_g,carbs_g,fat_g,fiber_g,water_ml\n")
    s.foodLogs.map { it.date }.distinct().sorted().forEach { d ->
        val t = s.totals(d)
        sb.append("$d,${Fmt.n0(t.kcal)},${Fmt.n1(t.p)},${Fmt.n1(t.c)},${Fmt.n1(t.f)},${Fmt.n1(t.fiber)},${s.waterMl(d)}\n")
    }
    sb.append("\n# FOOD_LOG\ndate,meal,food,serving,kcal,protein_g,carbs_g,fat_g,fiber_g\n")
    s.foodLogs.sortedBy { it.date }.forEach {
        sb.append("${it.date},${it.meal},${q(it.name)},${q(it.serving)},${Fmt.n0(it.kcal)},${Fmt.n1(it.protein)},${Fmt.n1(it.carbs)},${Fmt.n1(it.fat)},${Fmt.n1(it.fiber)}\n")
    }
    sb.append("\n# TARGETS\nkcal,protein,carbs,fat,fiber,water_ml\n${set.kcal},${set.protein},${set.carbs},${set.fat},${set.fiber},${set.waterMl}\n")
    return sb.toString()
}
