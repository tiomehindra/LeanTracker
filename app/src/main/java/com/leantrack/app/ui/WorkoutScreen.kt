@file:OptIn(ExperimentalMaterial3Api::class)

package com.leantrack.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.MutablePreferences
import com.leantrack.app.data.CardioSession
import com.leantrack.app.data.K
import com.leantrack.app.domain.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import androidx.compose.runtime.*

@Composable
fun WorkoutScreen(vm: AppVM) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Today", "Week", "Cardio", "5K").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> TodayTab(vm) { tab = 2 }
            1 -> WeekTab(vm)
            2 -> CardioTab(vm)
            else -> FiveKTab(vm)
        }
    }
}

@Composable
private fun RestTimer() {
    var left by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(running, left) {
        if (running && left > 0) { delay(1000); left -= 1 } else if (running) running = false
    }
    SectionCard("Rest timer") {
        Text(
            if (left > 0) "%d:%02d".format(left / 60, left % 60) else "Ready",
            style = MaterialTheme.typography.headlineMedium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 75, 90).forEach { s -> OutlinedButton(onClick = { left = s; running = true }) { Text("${s}s") } }
            if (left > 0) TextButton(onClick = { left = 0; running = false }) { Text("Stop") }
        }
    }
}

@Composable
private fun TodayTab(vm: AppVM, openCardio: () -> Unit) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    val today = vm.today
    val key = today.toString()
    val type = snap.type(today, set)
    val done = snap.sessionDone(today, type)
    val statuses = snap.exStatus.filter { it.date == key }.associate { it.exercise to it.status }
    val daysLeft = Race.daysLeft(today, set.event)
    val exs = Plan.exercises(type)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard {
                Note(Fmt.dLong(today))
                Text(type.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                if (done) Text("Completed", color = MaterialTheme.colorScheme.primary)
                if (daysLeft != null && daysLeft in 0..7) Note(Race.phase(daysLeft))
                Race.volumeNote(daysLeft)?.takeIf { Sched.isStrength(type) }?.let { Note(it) }
            }
        }
        if (Sched.isStrength(type)) {
            item {
                SectionCard("Warm-up (5–8 min)") { Plan.warmup.forEach { Text("• $it") } }
            }
            item { RestTimer() }
            items(exs, key = { it.key }) { ex ->
                ExerciseCard(ex.name, ex.prescription, ex.howTo, statuses[ex.key]) { vm.setExercise(key, ex.key, it) }
            }
            item { SectionCard("Cool-down") { Plan.cooldown.forEach { Text("• $it") } } }
            item { SectionCard("Safety") { Plan.safety.forEach { Text("• $it") } } }
            item {
                val handled = exs.count { statuses[it.key] != null }
                Button(onClick = { vm.setSession(key, type.name, !done) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (done) "Undo completion" else "Finish workout ($handled/${exs.size} exercises marked)")
                }
            }
        } else if (type == SessionType.CARDIO) {
            item {
                SectionCard("Cardio session") {
                    Text("25–35 minutes, low to moderate effort. Treadmill or outdoor walk / easy jog / cycling.")
                    Text("Talk test: you should be able to speak in short sentences. If not, slow down.")
                    Note("Heart-rate numbers are not a target here. Ease in gradually and stop if something feels wrong.")
                    Button(onClick = openCardio) { Text("Log a cardio session") }
                }
            }
        } else if (type == SessionType.RACE) {
            item {
                SectionCard("Race day") {
                    Race.strategy.forEach { Text("• $it") }
                    Button(onClick = openCardio) { Text("Log your run") }
                }
            }
        } else {
            item {
                SectionCard("Recovery") {
                    Text("No training today. An easy 15–30 min walk or light stretching is fine. Rest is part of the plan.")
                    if (daysLeft != null && daysLeft in 1..3) Note("Strength work is paused before your event to keep your legs fresh.")
                }
            }
        }
        item { Note("Exercise illustrations are not included in this version; written technique cues are shown instead.") }
    }
}

@Composable
private fun ExerciseCard(name: String, rx: String, how: String, status: String?, onStatus: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(rx, style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = { open = !open }) { Text(if (open) "Hide" else "How to") }
        }
        if (open) Note(how)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Done", "Modified", "Skipped").forEach { s ->
                FilterChip(selected = status == s, onClick = { onStatus(if (status == s) null else s) }, label = { Text(s) })
            }
        }
    }
}

@Composable
private fun WeekTab(vm: AppVM) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }
    val start = mondayOf(vm.today).plusWeeks(offset.toLong())

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset-- }) { Icon(Icons.Filled.ChevronLeft, "Previous week") }
                Text("${Fmt.dShort(start)} – ${Fmt.d(start.plusDays(6))}", fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { offset++ }) { Icon(Icons.Filled.ChevronRight, "Next week") }
            }
        }
        items((0..6).map { start.plusDays(it.toLong()) }) { d ->
            val t = snap.type(d, set)
            val moved = snap.overrideMap.containsKey(d.toString())
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(d.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() } + " · " + Fmt.dShort(d), style = MaterialTheme.typography.bodySmall)
                        Text(t.label, fontWeight = FontWeight.SemiBold)
                        val tags = listOfNotNull(
                            if (snap.sessionDone(d, t) && Sched.isTraining(t)) "completed" else null,
                            if (moved) "rescheduled" else null,
                            if (d == vm.today) "today" else null
                        )
                        if (tags.isNotEmpty()) Note(tags.joinToString(" · "))
                    }
                    TextButton(onClick = { editing = d }) { Text("Change") }
                }
            }
        }
        item { Note("Saturday alternates between Full Body A and B each week. Race-week taper rules may override strength days automatically.") }
    }
    editing?.let { d ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Reschedule ${Fmt.dShort(d)}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SessionType.values().filter { it != SessionType.RACE }.forEach { st ->
                        TextButton(onClick = { vm.setOverride(d.toString(), st.name); editing = null }) { Text(st.label) }
                    }
                    TextButton(onClick = { vm.setOverride(d.toString(), null); editing = null }) { Text("Reset to default") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Close") } }
        )
    }
}

private val cardioKinds = listOf("Treadmill walk", "Outdoor walk", "Outdoor run", "Jog", "Cycling")

@Composable
private fun CardioTab(vm: AppVM) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<CardioSession?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionCard("Cardio guidance") {
                Text("Aim for 25–35 min, 2–3 times a week, mostly low to moderate effort.")
                Text("Use the talk test instead of chasing a heart-rate number.")
                Text("Stop and seek help for chest pain, dizziness, cramps, pain or unusual shortness of breath.")
                Button(onClick = { adding = true }) { Text("Log cardio") }
            }
        }
        if (snap.cardio.isEmpty()) item { Note("No cardio sessions yet.") }
        items(snap.cardio, key = { it.id }) { c ->
            val speed = if (c.minutes > 0) c.km / (c.minutes / 60) else 0.0
            val pace = if (c.km > 0) c.minutes / c.km else 0.0
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${c.kind} · ${c.date}", fontWeight = FontWeight.SemiBold)
                        Text("${Fmt.n0(c.minutes)} min · ${Fmt.n2(c.km)} km")
                        if (c.km > 0) Note("${Fmt.n1(speed)} km/h · ${Fmt.pace(pace)}")
                        val extra = listOfNotNull(
                            c.incline?.let { "incline ${Fmt.n1(it)}%" },
                            c.avgHr?.let { "avg HR $it" }, c.maxHr?.let { "max HR $it" }, c.rpe?.let { "RPE $it/10" },
                            "${Fmt.n0(c.kcal)} kcal" + if (c.kcalEstimated) " (est.)" else ""
                        )
                        Note(extra.joinToString(" · "))
                    }
                    IconButton(onClick = { del = c }) { Icon(Icons.Filled.Delete, "Delete") }
                }
            }
        }
    }
    if (adding) CardioDialog(vm, set.startWeight.let { snap.currentWeight(set) }, vm.today) { adding = false }
    del?.let { c -> ConfirmDialog("Delete this cardio session?", { vm.deleteCardio(c); del = null }, { del = null }) }
}

@Composable
private fun CardioDialog(vm: AppVM, weightKg: Double, today: LocalDate, onClose: () -> Unit) {
    var kind by remember { mutableStateOf(cardioKinds[0]) }
    var date by remember { mutableStateOf(today.toString()) }
    var min by remember { mutableStateOf("30") }
    var km by remember { mutableStateOf("") }
    var incline by remember { mutableStateOf("") }
    var avgHr by remember { mutableStateOf("") }
    var maxHr by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var rpe by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onClose, title = { Text("Log cardio") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cardioKinds.forEach { k -> FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) }) }
                }
                TextFieldX("Date (YYYY-MM-DD)", date, { date = it })
                NumField("Duration (min)", min, { min = it })
                NumField("Distance (km)", km, { km = it })
                if (kind == "Treadmill walk") NumField("Incline (%)", incline, { incline = it })
                NumField("Average heart rate (optional)", avgHr, { avgHr = it }, decimal = false)
                NumField("Max heart rate (optional)", maxHr, { maxHr = it }, decimal = false)
                NumField("Calories (blank = estimate)", kcal, { kcal = it })
                NumField("Perceived exertion 1–10 (optional)", rpe, { rpe = it }, decimal = false)
                Note("Average speed and pace are calculated from duration and distance.")
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = parseDate(date); val m = min.num(); val dist = if (km.isBlank()) 0.0 else km.num()
                val ah = if (avgHr.isBlank()) null else avgHr.toIntOrNull()
                val mh = if (maxHr.isBlank()) null else maxHr.toIntOrNull()
                val r = if (rpe.isBlank()) null else rpe.toIntOrNull()
                val inc = if (incline.isBlank()) null else incline.num()
                err = when {
                    d == null -> "Enter a valid date (YYYY-MM-DD)."
                    m == null || m <= 0 || m > 600 -> "Duration must be between 1 and 600 minutes."
                    dist == null || dist < 0 || dist > 200 -> "Enter a valid distance."
                    avgHr.isNotBlank() && (ah == null || ah !in 30..250) -> "Average heart rate must be 30–250."
                    maxHr.isNotBlank() && (mh == null || mh !in 30..250) -> "Max heart rate must be 30–250."
                    rpe.isNotBlank() && (r == null || r !in 1..10) -> "Exertion must be 1–10."
                    incline.isNotBlank() && inc == null -> "Enter a valid incline."
                    kcal.isNotBlank() && kcal.num() == null -> "Enter valid calories."
                    else -> null
                }
                if (err == null) {
                    val given = kcal.num()
                    vm.addCardio(
                        CardioSession(
                            date = d.toString(), kind = kind, minutes = m!!, km = dist!!, incline = inc, avgHr = ah, maxHr = mh,
                            kcal = given ?: estimateKcal(kind, m, dist, weightKg), kcalEstimated = given == null, rpe = r
                        )
                    )
                    onClose()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
private fun FiveKTab(vm: AppVM) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    val today = vm.today
    val daysLeft = Race.daysLeft(today, set.event)
    var date by remember(set.eventDate) { mutableStateOf(set.eventDate) }
    var km by remember(set.eventKm) { mutableStateOf(Fmt.n1(set.eventKm)) }
    var target by remember(set.eventTargetMin) { mutableStateOf(set.eventTargetMin.toString()) }
    var ability by remember(set.ability) { mutableStateOf(set.ability) }
    var result by remember(set.raceResultMin) { mutableStateOf(set.raceResultMin) }
    var err by remember { mutableStateOf<String?>(null) }
    val abilities = listOf("Beginner (run/walk)", "Can jog 10 min", "Can jog 20+ min")
    val runs = snap.cardio.filter { it.kind == "Outdoor run" || it.kind == "Jog" }.filter { it.km > 0 }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard("5K event") {
                if (daysLeft != null && daysLeft >= 0)
                    Text("$daysLeft days to go", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                else if (daysLeft != null) Text("Event date has passed")
                else Note("No event set. Add one below.")
                Note("Phase: ${Race.phase(daysLeft)}")
                TextFieldX("Event date (YYYY-MM-DD)", date, { date = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Distance (km)", km, { km = it }, Modifier.weight(1f))
                    NumField("Target (min)", target, { target = it }, Modifier.weight(1f), decimal = false)
                }
                Text("Current running ability")
                Column {
                    abilities.forEach { a -> FilterChip(selected = ability == a, onClick = { ability = a }, label = { Text(a) }) }
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val d = if (date.isBlank()) null else parseDate(date)
                        val dk = km.num(); val tm = target.toIntOrNull()
                        err = when {
                            date.isNotBlank() && d == null -> "Enter a valid date (YYYY-MM-DD)."
                            dk == null || dk <= 0 || dk > 50 -> "Enter a valid distance."
                            tm == null || tm <= 0 || tm > 600 -> "Enter a valid target time in minutes."
                            else -> null
                        }
                        if (err == null) vm.edit { p: MutablePreferences ->
                            p[K.EV_DATE] = d?.toString() ?: ""; p[K.EV_KM] = dk!!; p[K.EV_TARGET] = tm!!; p[K.ABILITY] = ability
                        }
                    }) { Text("Save event") }
                    if (set.eventDate.isNotBlank()) OutlinedButton(onClick = {
                        vm.edit { p -> p[K.EV_DATE] = ""; p[K.RESULT] = ""; p[K.CHECKLIST] = emptySet() }
                    }) { Text("Clear") }
                }
                if (set.event != null) Note("Target: ${set.eventTargetMin} min for ${Fmt.n1(set.eventKm)} km (${Fmt.pace(set.eventTargetMin / set.eventKm)}).")
            }
        }
        if (daysLeft != null && daysLeft >= 0) {
            item {
                SectionCard("This week's running plan") {
                    Race.plan(daysLeft, set.ability).forEach { Text("• $it") }
                    Note("Mostly easy effort. Recovery days between runs. No automatic HIIT or max efforts.")
                }
            }
        }
        item { SectionCard("Run/walk and race strategy") { Race.strategy.forEach { Text("• $it") } } }
        item {
            SectionCard("Race-day checklist") {
                Race.checklist.forEach { item ->
                    val on = item in set.raceChecklist
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = on, onCheckedChange = { c ->
                            vm.edit { p -> p[K.CHECKLIST] = if (c) set.raceChecklist + item else set.raceChecklist - item }
                        })
                        Text(item)
                    }
                }
            }
        }
        item {
            SectionCard("5K completion") {
                if (set.raceResultMin.isNotBlank()) Text("Completed in ${set.raceResultMin} min", fontWeight = FontWeight.SemiBold)
                NumField("Finish time (min)", result, { result = it })
                Button(onClick = { result.num()?.let { r -> if (r > 0) vm.edit { p -> p[K.RESULT] = Fmt.n1(r) } } }) { Text("Mark 5K completed") }
            }
        }
        item {
            SectionCard("Running history") {
                if (runs.isEmpty()) Note("Log outdoor runs or jogs in the Cardio tab to see distance and pace here.")
                Note("Total distance: ${Fmt.n1(runs.sumOf { it.km })} km")
                runs.take(10).forEach { Text("${it.date}: ${Fmt.n2(it.km)} km · ${Fmt.pace(it.minutes / it.km)}") }
            }
        }
    }
}
