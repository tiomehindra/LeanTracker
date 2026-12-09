@file:OptIn(ExperimentalMaterial3Api::class)

package com.leantrack.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leantrack.app.domain.*

@Composable
fun HomeScreen(vm: AppVM, go: (String) -> Unit) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    val today = vm.today
    val key = today.toString()
    val tot = snap.totals(key)
    val type = snap.type(today, set)
    val done = snap.sessionDone(today, type)
    val h = snap.habits(today, set)
    val w = snap.currentWeight(set)
    val avg7 = snap.avgWeight(today.minusDays(6), today)
    val lostSoFar = set.startWeight - w
    val goalSpan = (set.startWeight - set.targetInitial).coerceAtLeast(0.1)
    val progress = (lostSoFar / goalSpan).coerceIn(0.0, 1.0)
    val proteinLeft = (set.protein - tot.p).coerceAtLeast(0.0)
    val water = snap.waterMl(key)
    val daysLeft = Race.daysLeft(today, set.event)
    val weighDue = today.dayOfWeek in Sched.weighDays && !snap.weightOn(today)

    val next = when {
        weighDue -> "Log your weight (scheduled weigh-in day)."
        Sched.isTraining(type) && !done -> "Do today's session: ${type.label}."
        !snap.hasFood(key) -> "Start logging your meals."
        proteinLeft > 5 -> "About ${Fmt.n0(proteinLeft)} g protein still to go."
        water < set.waterMl -> "Drink more water: ${set.waterMl - water} ml to go."
        !snap.sleepOk(key) -> "Before bed: record whether you slept enough."
        else -> "You're on track today. Rest well."
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                Text("LEAN TRACK", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(Fmt.dLong(today), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            SectionCard("Up next") {
                Text(next, style = MaterialTheme.typography.bodyLarge)
                if (daysLeft != null && daysLeft >= 0) Note("5K event in $daysLeft day(s). ${Race.phase(daysLeft)}.")
            }
        }
        item {
            SectionCard("Today's workout") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(type.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                !Sched.isTraining(type) -> "No training scheduled"
                                done -> "Completed"
                                else -> "Not completed yet"
                            }, style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    if (Sched.isTraining(type)) Button(onClick = { go("workout") }) { Text(if (done) "View" else "Start") }
                }
            }
        }
        item {
            SectionCard("Nutrition today") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("eaten (kcal)", Fmt.n0(tot.kcal))
                    Stat("remaining (kcal)", Fmt.n0((set.kcal - tot.kcal).coerceAtLeast(0.0)))
                    Stat("protein left (g)", Fmt.n0(proteinLeft))
                }
                ProgressRow("Calories", tot.kcal, set.kcal.toDouble(), "kcal")
                ProgressRow("Protein", tot.p, set.protein.toDouble(), "g")
                ProgressRow("Carbs", tot.c, set.carbs.toDouble(), "g")
                ProgressRow("Fat", tot.f, set.fat.toDouble(), "g")
                TextButton(onClick = { go("nutrition") }) { Text("Open food diary") }
            }
        }
        item {
            SectionCard("Water") {
                ProgressRow("Water", water.toDouble(), set.waterMl.toDouble(), "ml")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.adjustWater(key, -250) }) { Text("−250 ml") }
                    Button(onClick = { vm.adjustWater(key, 250) }) { Text("+250 ml") }
                }
            }
        }
        item {
            SectionCard("Weight") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("current (kg)", Fmt.n1(w))
                    Stat("target (kg)", Fmt.n1(set.targetInitial))
                    Stat("BMI", Fmt.n1(bmi(w, set.heightCm)))
                }
                LinearProgressIndicator(
                    progress = { progress.toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Note(
                    "Lost ${Fmt.n1(lostSoFar)} kg of ${Fmt.n1(goalSpan)} kg to the first target" +
                        (if (avg7 != null) " · 7-day average ${Fmt.n1(avg7)} kg" else "")
                )
                Note(weightInsight(snap, today))
            }
        }
        item {
            SectionCard("Daily checklist · ${h.pct}%") {
                CheckRow("Stay within calorie target", h.calorie)
                CheckRow("Reach protein target", h.protein)
                CheckRow("Drink sufficient water", h.water)
                CheckRow("Complete scheduled exercise", h.exercise)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Get adequate sleep")
                    Switch(checked = h.sleep, onCheckedChange = { vm.setSleep(key, it) })
                }
                CheckRow("Record weight when scheduled", h.weight)
                Note("Calories, protein, water, exercise and weight tick automatically from your logs.")
            }
        }
        item {
            val mon = mondayOf(today)
            val wr = weekReport(snap, set, mon, today)
            SectionCard("This week") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("sessions", "${wr.workouts}/${wr.scheduled}")
                    Stat("cardio (min)", Fmt.n0(wr.cardioMin))
                    Stat("consistency", "${snap.weeklyConsistency(today, set)}%")
                    Stat("streak (days)", "${snap.streak(today, set)}")
                }
            }
        }
        item { Note("Calorie and nutrition values are approximate. Targets are starting estimates, not medical advice.") }
    }
}

@Composable
fun CheckRow(text: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
        Text(text)
    }
}
