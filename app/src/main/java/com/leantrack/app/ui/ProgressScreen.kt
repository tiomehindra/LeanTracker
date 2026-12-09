@file:OptIn(ExperimentalMaterial3Api::class)

package com.leantrack.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leantrack.app.data.Measurement
import com.leantrack.app.data.WeightEntry
import com.leantrack.app.domain.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import androidx.compose.runtime.*

@Composable
fun ExportButton(vm: AppVM, label: String = "Export progress to CSV") {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            msg = try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(vm.csv().toByteArray()) }
                "Exported."
            } catch (e: Exception) { "Export failed: ${e.message}" }
        }
    }
    Column {
        OutlinedButton(onClick = { launcher.launch("leantrack-export-${LocalDate.now()}.csv") }) { Text(label) }
        msg?.let { Note(it) }
    }
}

@Composable
fun ProgressScreen(vm: AppVM) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Overview", "Weight", "Body", "Habits").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> OverviewTab(vm)
            1 -> WeightTab(vm)
            2 -> BodyTab(vm)
            else -> HabitsTab(vm)
        }
    }
}

@Composable
private fun OverviewTab(vm: AppVM) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    val today = vm.today
    val w = snap.currentWeight(set)
    val start = parseDate(set.startDate) ?: today
    var sched = 0; var done = 0
    var d = start
    while (!d.isAfter(today)) {
        val t = snap.type(d, set)
        if (Sched.isTraining(t)) { sched++; if (snap.sessionDone(d, t)) done++ }
        d = d.plusDays(1)
    }
    val last28 = (0..27).map { today.minusDays(it.toLong()).toString() }
    val logged = last28.filter { snap.hasFood(it) }
    val avgK = if (logged.isEmpty()) null else logged.map { snap.totals(it).kcal }.average()
    val avgP = if (logged.isEmpty()) null else logged.map { snap.totals(it).p }.average()
    val runKm = snap.cardio.filter { it.kind == "Outdoor run" || it.kind == "Jog" }.sumOf { it.km }
    val mon = mondayOf(today)
    val weeks = (7 downTo 0).map { weekReport(snap, set, mon.minusWeeks(it.toLong()), today) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard("Weight") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("start (kg)", Fmt.n1(set.startWeight)); Stat("now (kg)", Fmt.n1(w))
                    Stat("target (kg)", Fmt.n1(set.targetInitial)); Stat("lost (kg)", Fmt.n1(set.startWeight - w))
                }
                Note(weightInsight(snap, today))
            }
        }
        item {
            SectionCard("Training and nutrition") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("workout completion", if (sched == 0) "–" else "${done * 100 / sched}%")
                    Stat("cardio (min)", Fmt.n0(snap.cardio.sumOf { it.minutes }))
                    Stat("run distance (km)", Fmt.n1(runKm))
                }
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("days logged (28d)", "${logged.size}/28")
                    Stat("avg kcal", avgK?.let { Fmt.n0(it) } ?: "–")
                    Stat("avg protein (g)", avgP?.let { Fmt.n0(it) } ?: "–")
                }
            }
        }
        item {
            SectionCard("Strength sessions completed per week (8 weeks)") {
                BarChart(weeks.map { it.workouts.toDouble() }, weeks.map { Fmt.dShort(it.start) })
            }
        }
        item {
            SectionCard("Weekly reports") {
                Text("Latest week first. Averages use only days with data.", style = MaterialTheme.typography.bodySmall)
                weeks.reversed().forEach { r ->
                    Column {
                        Text("Week of ${Fmt.dShort(r.start)}", fontWeight = FontWeight.SemiBold)
                        Note(
                            "Weight ${r.avgWeight?.let { Fmt.n1(it) } ?: "–"} kg · Sessions ${r.workouts}/${r.scheduled} · " +
                                "Cardio ${Fmt.n0(r.cardioMin)} min · Run ${Fmt.n1(r.runKm)} km · " +
                                "Avg ${r.avgKcal?.let { Fmt.n0(it) } ?: "–"} kcal / ${r.avgProtein?.let { Fmt.n0(it) } ?: "–"} g protein"
                        )
                    }
                }
                val ws = weeks.mapNotNull { it.avgWeight }
                if (ws.size >= 2) Note("8-week change in weekly average: ${Fmt.n1(ws.last() - ws.first())} kg")
            }
        }
        item {
            SectionCard("Body measurements") {
                val items = listOf<Pair<String, (Measurement) -> Double?>>(
                    "Waist" to { m: Measurement -> m.waist }, "Chest" to { m: Measurement -> m.chest }, "Upper arm" to { m: Measurement -> m.arm }, "Thigh" to { m: Measurement -> m.thigh }, "Hip" to { m: Measurement -> m.hip }
                )
                var any = false
                items.forEach { (n, sel) ->
                    snap.lastMeasure(sel)?.let { (a, b) -> any = true; Text("$n: ${Fmt.n1(a)} → ${Fmt.n1(b)} cm (${if (b - a >= 0) "+" else ""}${Fmt.n1(b - a)})") }
                }
                if (!any) Note("Add at least two measurements in the Body tab to see changes.")
            }
        }
        item { ExportButton(vm) }
    }
}

@Composable
private fun WeightTab(vm: AppVM) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    val today = vm.today
    var range by rememberSaveable { mutableIntStateOf(1) } // 0=4w 1=8w 2=all
    var monthly by rememberSaveable { mutableStateOf(false) }
    var edit by remember { mutableStateOf<WeightEntry?>(null) }
    var adding by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<WeightEntry?>(null) }
    val w = snap.currentWeight(set)
    val avg7 = snap.avgWeight(today.minusDays(6), today)
    val chron = snap.weights.sortedBy { it.epochMs }
    val cutoff = when (range) { 0 -> today.minusWeeks(4); 1 -> today.minusWeeks(8); else -> LocalDate.of(2000, 1, 1) }
    val ranged = chron.filter { !it.epochMs.toLocalDate().isBefore(cutoff) }
    val rolling = ranged.map { e ->
        val dd = e.epochMs.toLocalDate()
        snap.avgWeight(dd.minusDays(6), dd)
    }
    val spanInit = (set.startWeight - set.targetInitial).coerceAtLeast(0.1)
    val spanLong = (set.startWeight - set.targetLong).coerceAtLeast(0.1)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard("Summary") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("current (kg)", Fmt.n1(w)); Stat("7-day avg (kg)", avg7?.let { Fmt.n1(it) } ?: "–")
                    Stat("change (kg)", Fmt.n1(w - set.startWeight))
                }
                Note("Remaining: ${Fmt.n1((w - set.targetInitial).coerceAtLeast(0.0))} kg to first target (${Fmt.n1(set.targetInitial)}), ${Fmt.n1((w - set.targetLong).coerceAtLeast(0.0))} kg to long-term (${Fmt.n1(set.targetLong)}).")
                ProgressRow("First target", (set.startWeight - w).coerceAtLeast(0.0), spanInit, "kg")
                ProgressRow("Long-term target", (set.startWeight - w).coerceAtLeast(0.0), spanLong, "kg")
                Button(onClick = { adding = true }) { Text("Add weight") }
                Note("Weigh after waking and using the bathroom, before eating or drinking. Daily swings are normal; follow the trend.")
            }
        }
        item {
            SectionCard("Trend") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("4 weeks", "8 weeks", "All").forEachIndexed { i, t -> FilterChip(selected = range == i, onClick = { range = i }, label = { Text(t) }) }
                }
                LineChart(ranged.map { it.kg }, ranged.map { Fmt.dShort(it.epochMs.toLocalDate()) }, rolling, "kg")
                Note("Solid line: entries. Dashed line: 7-day average.")
            }
        }
        item {
            SectionCard("Averages") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !monthly, onClick = { monthly = false }, label = { Text("Weekly") })
                    FilterChip(selected = monthly, onClick = { monthly = true }, label = { Text("Monthly") })
                }
                if (!monthly) {
                    (0..7).map { mondayOf(today).minusWeeks(it.toLong()) }.forEach { s ->
                        val a = snap.avgWeight(s, s.plusDays(6))
                        Text("Week of ${Fmt.dShort(s)}: ${a?.let { Fmt.n1(it) + " kg" } ?: "no data"}")
                    }
                } else {
                    (0..5).map { today.withDayOfMonth(1).minusMonths(it.toLong()) }.forEach { s ->
                        val a = snap.avgWeight(s, s.plusMonths(1).minusDays(1))
                        Text("${s.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${s.year}: ${a?.let { Fmt.n1(it) + " kg" } ?: "no data"}")
                    }
                }
            }
        }
        item { Text("History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        if (snap.weights.isEmpty()) item { Note("No weight entries yet.") }
        items(snap.weights, key = { it.id }) { e ->
            val z = java.time.Instant.ofEpochMilli(e.epochMs).atZone(ZoneId.systemDefault())
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("${Fmt.n1(e.kg)} kg", fontWeight = FontWeight.SemiBold)
                        Note("${Fmt.d(z.toLocalDate())} · ${z.toLocalTime().withSecond(0).withNano(0)}")
                    }
                    Row {
                        IconButton(onClick = { edit = e }) { Icon(Icons.Filled.Edit, "Edit") }
                        IconButton(onClick = { del = e }) { Icon(Icons.Filled.Delete, "Delete") }
                    }
                }
            }
        }
    }
    if (adding) WeightDialog(null, { vm.saveWeight(it) }) { adding = false }
    edit?.let { e -> WeightDialog(e, { vm.saveWeight(it) }) { edit = null } }
    del?.let { e -> ConfirmDialog("Delete the ${Fmt.n1(e.kg)} kg entry?", { vm.deleteWeight(e); del = null }, { del = null }) }
}

@Composable
private fun WeightDialog(existing: WeightEntry?, onSave: (WeightEntry) -> Unit, onClose: () -> Unit) {
    val z = remember { java.time.Instant.ofEpochMilli(existing?.epochMs ?: System.currentTimeMillis()).atZone(ZoneId.systemDefault()) }
    var kg by remember { mutableStateOf(existing?.kg?.let { Fmt.n1(it) } ?: "") }
    var date by remember { mutableStateOf(z.toLocalDate().toString()) }
    var time by remember { mutableStateOf(z.toLocalTime().withSecond(0).withNano(0).toString()) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose, title = { Text(if (existing == null) "Add weight" else "Edit weight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NumField("Weight (kg)", kg, { kg = it })
                TextFieldX("Date (YYYY-MM-DD)", date, { date = it })
                TextFieldX("Time (HH:mm)", time, { time = it })
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val k = kg.num(); val d = parseDate(date); val t = runCatching { LocalTime.parse(time.trim()) }.getOrNull()
                err = when {
                    k == null || k < 30 || k > 300 -> "Enter a weight between 30 and 300 kg."
                    d == null -> "Enter a valid date (YYYY-MM-DD)."
                    t == null -> "Enter a valid time (HH:mm)."
                    d.isAfter(LocalDate.now()) -> "Date cannot be in the future."
                    else -> null
                }
                if (err == null) {
                    val ms = d!!.atTime(t!!).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onSave(WeightEntry(id = existing?.id ?: 0, epochMs = ms, kg = k!!))
                    onClose()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
private fun BodyTab(vm: AppVM) {
    val snap by vm.snap.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Measurement?>(null) }
    val sites = listOf<Pair<String, (Measurement) -> Double?>>(
        "Waist" to { m: Measurement -> m.waist }, "Chest" to { m: Measurement -> m.chest }, "Upper arm" to { m: Measurement -> m.arm }, "Thigh" to { m: Measurement -> m.thigh }, "Hip" to { m: Measurement -> m.hip }
    )
    var site by rememberSaveable { mutableIntStateOf(0) }
    val chron = snap.measurements.sortedBy { it.date }
    val pts = chron.mapNotNull { m -> sites[site].second(m)?.let { m.date to it } }
    val last = snap.measurements.firstOrNull()?.let { parseDate(it.date) }
    val daysSince = last?.let { ChronoUnit.DAYS.between(it, vm.today) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard("Body measurements") {
                Text("Weight alone can't show body composition. Waist, chest, arm, thigh and hip measurements help you see fat loss and muscle changes.")
                Note(if (daysSince == null) "Measure every two weeks, same time of day, relaxed." else "Last measured $daysSince day(s) ago. Every ~14 days is plenty.")
                Button(onClick = { adding = true }) { Text("Add measurements") }
            }
        }
        item {
            SectionCard("Comparison chart") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sites.forEachIndexed { i, s -> FilterChip(selected = site == i, onClick = { site = i }, label = { Text(s.first) }) }
                }
                LineChart(pts.map { it.second }, pts.map { Fmt.dShort(parseDate(it.first) ?: vm.today) }, null, "cm")
                sites[site].let { s -> snap.lastMeasure(s.second)?.let { (a, b) -> Text("First ${Fmt.n1(a)} cm → latest ${Fmt.n1(b)} cm (${if (b - a >= 0) "+" else ""}${Fmt.n1(b - a)})") } }
            }
        }
        if (snap.measurements.isEmpty()) item { Note("No measurements yet.") }
        items(snap.measurements, key = { it.id }) { m ->
            SectionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(parseDate(m.date)?.let { Fmt.d(it) } ?: m.date, fontWeight = FontWeight.SemiBold)
                        Note(
                            listOfNotNull(
                                m.waist?.let { "Waist ${Fmt.n1(it)}" }, m.chest?.let { "Chest ${Fmt.n1(it)}" },
                                m.arm?.let { "Arm ${Fmt.n1(it)}" }, m.thigh?.let { "Thigh ${Fmt.n1(it)}" }, m.hip?.let { "Hip ${Fmt.n1(it)}" }
                            ).joinToString(" · ") + " cm"
                        )
                    }
                    IconButton(onClick = { del = m }) { Icon(Icons.Filled.Delete, "Delete") }
                }
            }
        }
    }
    if (adding) MeasurementDialog(vm) { adding = false }
    del?.let { m -> ConfirmDialog("Delete this measurement entry?", { vm.deleteMeasurement(m); del = null }, { del = null }) }
}

@Composable
private fun MeasurementDialog(vm: AppVM, onClose: () -> Unit) {
    var date by remember { mutableStateOf(vm.today.toString()) }
    val v = remember { mutableStateListOf("", "", "", "", "") }
    val names = listOf("Waist (cm)", "Chest (cm)", "Upper arm (cm)", "Thigh (cm)", "Hip (cm)")
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose, title = { Text("Add measurements") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextFieldX("Date (YYYY-MM-DD)", date, { date = it })
                names.forEachIndexed { i, n -> NumField(n, v[i], { v[i] = it }) }
                Note("All fields are optional, but enter at least one.")
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = parseDate(date)
                val nums = v.map { if (it.isBlank()) null else it.num() }
                err = when {
                    d == null -> "Enter a valid date (YYYY-MM-DD)."
                    v.indices.any { v[it].isNotBlank() && (nums[it] == null || nums[it]!! !in 10.0..250.0) } -> "Measurements must be between 10 and 250 cm."
                    nums.all { it == null } -> "Enter at least one measurement."
                    else -> null
                }
                if (err == null) {
                    vm.saveMeasurement(Measurement(date = d.toString(), waist = nums[0], chest = nums[1], arm = nums[2], thigh = nums[3], hip = nums[4]))
                    onClose()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
private fun HabitsTab(vm: AppVM) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    val today = vm.today
    val first = mondayOf(today).minusWeeks(3)
    val good = MaterialTheme.colorScheme.primary
    val mid = MaterialTheme.colorScheme.primaryContainer
    val miss = MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
    val future = MaterialTheme.colorScheme.surfaceVariant

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionCard("Consistency") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("today", "${snap.habits(today, set).pct}%")
                    Stat("last 7 days", "${snap.weeklyConsistency(today, set)}%")
                    Stat("streak (days)", "${snap.streak(today, set)}")
                }
                Note("A day counts toward the streak at 80% or more (5 of 6 habits).")
            }
        }
        item {
            SectionCard("Calendar (last 4 weeks)") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall) }
                }
                (0..3).forEach { wk ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (0..6).forEach { dd ->
                            val d = first.plusWeeks(wk.toLong()).plusDays(dd.toLong())
                            val pct = if (d.isAfter(today)) -1 else snap.habits(d, set).pct
                            val c = when { pct < 0 -> future; pct >= 80 -> good; pct >= 50 -> mid; d == today -> mid; else -> miss }
                            Box(
                                Modifier.weight(1f).height(36.dp).background(c, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text("${d.dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = if (pct >= 80) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                }
                Note("Dark: 80%+ · Light: 50–79% · Red: missed (under 50%) · Gray: upcoming")
            }
        }
    }
}
