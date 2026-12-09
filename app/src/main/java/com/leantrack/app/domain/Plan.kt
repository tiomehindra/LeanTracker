package com.leantrack.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields

enum class SessionType(val label: String) {
    FULL_A("Full Body A"), FULL_B("Full Body B"), CARDIO("Cardio"),
    RECOVERY("Recovery / Rest"), REST("Rest"), RACE("5K Race Day")
}

data class Exercise(val key: String, val name: String, val prescription: String, val howTo: String)

object Plan {
    val warmup = listOf(
        "3–5 min brisk walk or marching in place",
        "10 arm circles each direction",
        "10 hip hinges (bodyweight, flat back)",
        "10 bodyweight squats",
        "30 s each side hip-flexor / hamstring stretch, gently"
    )
    val cooldown = listOf(
        "3–5 min easy walk until breathing is calm",
        "Hamstring, quad and hip-flexor stretch: 30 s per side",
        "Chest and upper-back stretch: 30 s",
        "Slow nasal breathing for 1 min"
    )
    val safety = listOf(
        "Rest 60–90 s between sets.",
        "Stop each set with about 2–3 reps still possible. Training to failure is not the default.",
        "Technique first. Your weights are fixed, so progress by adding reps, slowing the lowering phase (3 s) or pausing 1 s at the hardest point, before adding sets.",
        "Stop and rest if you feel sharp pain, dizziness, chest pain or unusual shortness of breath. Do not push through them."
    )

    val A = listOf(
        Exercise("A1", "Barbell Romanian Deadlift", "14 kg · 3 × 12",
            "Stand with feet hip-width, bar in front of thighs. Soft knees, push hips back, slide the bar down the thighs with a flat back until you feel a hamstring stretch (about mid-shin). Drive hips forward to stand."),
        Exercise("A2", "Goblet Squat", "1 × 5 kg · 3 × 15",
            "Hold one dumbbell vertically at your chest. Feet slightly wider than shoulders, sit down between your hips with chest tall, heels flat, then stand. Pause 1 s at the bottom to make 5 kg harder."),
        Exercise("A3", "Dumbbell Floor Press", "2 × 5 kg · 3 × 12",
            "Lie on the floor, knees bent. Elbows about 45° from your body. Lower until upper arms touch the floor, pause, press up without locking out hard."),
        Exercise("A4", "Barbell Bent Over Row", "14 kg · 3 × 12",
            "Hinge to about 45° with a flat back and soft knees. Pull the bar to your lower ribs, squeeze shoulder blades, lower under control. Do not jerk with the lower back."),
        Exercise("A5", "Dead Bug", "3 × 10 per side",
            "On your back, arms up, hips and knees at 90°. Press your lower back into the floor, extend the opposite arm and leg slowly, return, switch sides.")
    )
    val B = listOf(
        Exercise("B1", "Reverse Lunge", "2 × 5 kg · 2 × 10 per leg",
            "Dumbbell in each hand at your sides. Step back, lower the back knee toward the floor, keep the front heel down and torso tall. Push through the front foot to return."),
        Exercise("B2", "Dumbbell Shoulder Press", "2 × 5 kg · 2 × 10",
            "Standing or seated, dumbbells at shoulder height. Brace your abs, press overhead without arching the lower back, lower slowly."),
        Exercise("B3", "Single Arm Dumbbell Row", "5 kg · 3 × 12 per side",
            "Support one hand on a sturdy chair or bed, back flat. Pull the dumbbell toward your hip, elbow close to the body, lower slowly."),
        Exercise("B4", "Barbell Glute Bridge", "14 kg · 3 × 15",
            "Lie on the floor with the bar across your hips (wrap a towel around it for comfort), feet flat. Drive hips up until shoulders-hips-knees are in line, squeeze glutes, lower slowly."),
        Exercise("B5", "Plank", "3 × 30–45 s",
            "Forearms on the floor, body in a straight line, glutes and abs tight. Stop the set when your form breaks, not when you shake.")
    )

    fun exercises(t: SessionType) = when (t) {
        SessionType.FULL_A -> A
        SessionType.FULL_B -> B
        else -> emptyList()
    }
}

object Sched {
    /** Fixed weekly template. Saturday alternates A/B by ISO week parity. */
    fun default(d: LocalDate): SessionType = when (d.dayOfWeek) {
        DayOfWeek.MONDAY -> SessionType.FULL_A
        DayOfWeek.TUESDAY -> SessionType.CARDIO
        DayOfWeek.WEDNESDAY -> SessionType.RECOVERY
        DayOfWeek.THURSDAY -> SessionType.FULL_B
        DayOfWeek.FRIDAY -> SessionType.CARDIO
        DayOfWeek.SATURDAY ->
            if (d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 == 0) SessionType.FULL_A else SessionType.FULL_B
        DayOfWeek.SUNDAY -> SessionType.REST
    }

    fun forDate(d: LocalDate, overrides: Map<String, String>, event: LocalDate?): SessionType {
        if (event != null && d == event) return SessionType.RACE
        val o = overrides[d.toString()]?.let { runCatching { SessionType.valueOf(it) }.getOrNull() }
        val base = o ?: default(d)
        if (event != null) {
            val left = ChronoUnit.DAYS.between(d, event)
            // Strength (both workouts include legs) is dropped in the last 3 days before the event.
            if (left in 1..3 && isStrength(base)) return SessionType.RECOVERY
        }
        return base
    }

    fun isStrength(t: SessionType) = t == SessionType.FULL_A || t == SessionType.FULL_B
    fun isTraining(t: SessionType) = isStrength(t) || t == SessionType.CARDIO || t == SessionType.RACE

    // Weigh-in days (weight habit is only required on these days).
    val weighDays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
}

object Race {
    fun daysLeft(today: LocalDate, event: LocalDate?): Long? = event?.let { ChronoUnit.DAYS.between(today, it) }

    fun phase(daysLeft: Long?): String = when {
        daysLeft == null -> "Normal training"
        daysLeft < 0 -> "Event passed"
        daysLeft == 0L -> "Race day"
        daysLeft <= 3 -> "Taper: no strength work, easy movement only"
        daysLeft <= 7 -> "Race week: reduced volume"
        daysLeft <= 56 -> "Race preparation"
        else -> "Normal training"
    }

    /** Volume note for strength days in the weeks before an event. */
    fun volumeNote(daysLeft: Long?): String? = when {
        daysLeft == null || daysLeft < 0 -> null
        daysLeft in 4..7 -> "Race week: do 2 sets per exercise and skip the last set if your legs feel heavy."
        daysLeft in 8..14 -> "Pre-race: keep leg work moderate (stop with 3+ reps left)."
        else -> null
    }

    fun plan(daysLeft: Long, ability: String): List<String> {
        if (daysLeft <= 3) return listOf(
            "Rest, or an easy 15–20 min walk. No hard efforts and no heavy leg work.",
            "Day before: 10–15 min very easy walk/jog if you feel good, then rest.",
            "Prepare your kit and eat familiar foods."
        )
        val weeksLeft = ((daysLeft + 6) / 7).toInt().coerceAtLeast(1)
        val p = (8 - weeksLeft).coerceIn(0, 7)
        val raceWeek = daysLeft <= 7
        val sessions: List<String> = when {
            ability.startsWith("Beginner") -> {
                val run = listOf(1, 2, 2, 3, 4, 5, 6, 8)[p]
                val walk = listOf(2, 2, 1, 2, 2, 2, 1, 2)[p]
                val reps = listOf(8, 7, 8, 6, 5, 4, 4, 3)[p]
                listOf(
                    "Run/walk A: $reps × (jog $run min / walk $walk min) at a conversational pace",
                    "Run/walk B: same format, easy. Keep a day off between runs",
                    "Optional third: 30–40 min brisk walk or repeat A"
                )
            }
            ability.startsWith("Can jog 10") -> {
                val m = listOf(10, 12, 14, 16, 18, 20, 22, 25)[p]
                listOf(
                    "Easy run: $m min (walk 1 min every 8–10 min if needed)",
                    "Easy run: ${m - 2} min at the same relaxed effort",
                    "Longer easy session: ${m + 3} min, include walk breaks as needed"
                )
            }
            else -> {
                val m = listOf(20, 22, 25, 28, 30, 32, 35, 35)[p]
                listOf(
                    "Easy run: $m min, conversational",
                    "Easy run: ${m - 5} min",
                    "Longer easy run: ${m + 5} min or about 4–5 km, no speed work"
                )
            }
        }
        return if (raceWeek) sessions.take(2).map { "$it (race week: shorten by ~20%)" } else sessions
    }

    val strategy = listOf(
        "Start slower than feels necessary for the first kilometre.",
        "Use the talk test: you should be able to speak in short sentences.",
        "Beginners: use run/walk intervals during the event too, and walk through water stops.",
        "Do not push through pain, cramps, dizziness, chest pain or unusual shortness of breath. Stop and get help if they appear."
    )

    val checklist = listOf(
        "Confirm start time, location and how to get there",
        "Pick shoes and clothes you have already trained in",
        "Pack bib / ID / phone",
        "Normal hydration the day before",
        "Familiar breakfast 2–3 hours before",
        "5–10 min easy walk and mobility warm-up",
        "Start easy and keep it conversational",
        "5–10 min cool-down walk and a snack afterwards"
    )
}
