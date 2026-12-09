@file:OptIn(ExperimentalMaterial3Api::class)

package com.leantrack.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leantrack.app.data.K
import com.leantrack.app.data.Reminder
import com.leantrack.app.domain.Fmt
import com.leantrack.app.domain.num

@Composable
fun ProfileScreen(vm: AppVM) {
    val set by vm.settings.collectAsState()
    var age by remember(set.age) { mutableStateOf(set.age.toString()) }
    var height by remember(set.heightCm) { mutableStateOf(Fmt.n0(set.heightCm)) }
    var startW by remember(set.startWeight) { mutableStateOf(Fmt.n1(set.startWeight)) }
    var t1 by remember(set.targetInitial) { mutableStateOf(Fmt.n1(set.targetInitial)) }
    var t2 by remember(set.targetLong) { mutableStateOf(Fmt.n1(set.targetLong)) }
    var kcal by remember(set.kcal) { mutableStateOf(set.kcal.toString()) }
    var pro by remember(set.protein) { mutableStateOf(set.protein.toString()) }
    var carb by remember(set.carbs) { mutableStateOf(set.carbs.toString()) }
    var fat by remember(set.fat) { mutableStateOf(set.fat.toString()) }
    var fib by remember(set.fiber) { mutableStateOf(set.fiber.toString()) }
    var wat by remember(set.waterMl) { mutableStateOf(set.waterMl.toString()) }
    var e1 by remember { mutableStateOf<String?>(null) }
    var e2 by remember { mutableStateOf<String?>(null) }
    var saved1 by remember { mutableStateOf(false) }
    var saved2 by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }
        item {
            SectionCard("Profile and goals") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Age", age, { age = it; saved1 = false }, Modifier.weight(1f), decimal = false)
                    NumField("Height (cm)", height, { height = it; saved1 = false }, Modifier.weight(1f))
                }
                NumField("Starting weight (kg)", startW, { startW = it; saved1 = false }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("First target (kg)", t1, { t1 = it; saved1 = false }, Modifier.weight(1f))
                    NumField("Long-term (kg)", t2, { t2 = it; saved1 = false }, Modifier.weight(1f))
                }
                e1?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val a = age.toIntOrNull(); val h = height.num(); val s = startW.num(); val x = t1.num(); val y = t2.num()
                        e1 = when {
                            a == null || a !in 14..100 -> "Age must be 14–100."
                            h == null || h !in 100.0..250.0 -> "Height must be 100–250 cm."
                            s == null || s !in 30.0..300.0 -> "Enter a valid starting weight."
                            x == null || x !in 30.0..300.0 || y == null || y !in 30.0..300.0 -> "Enter valid target weights."
                            else -> null
                        }
                        if (e1 == null) {
                            vm.edit { p -> p[K.AGE] = a!!; p[K.HEIGHT] = h!!; p[K.START_W] = s!!; p[K.T_INIT] = x!!; p[K.T_LONG] = y!! }
                            saved1 = true
                        }
                    }) { Text("Save") }
                    if (saved1) Text("Saved", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            SectionCard("Daily targets") {
                Note("Starting estimates, not medical prescriptions. Adjust based on your weight trend over several weeks. Aim for about 0.25–0.5 kg loss per week.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Calories (kcal)", kcal, { kcal = it; saved2 = false }, Modifier.weight(1f), decimal = false)
                    NumField("Protein (g)", pro, { pro = it; saved2 = false }, Modifier.weight(1f), decimal = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Carbs (g)", carb, { carb = it; saved2 = false }, Modifier.weight(1f), decimal = false)
                    NumField("Fat (g)", fat, { fat = it; saved2 = false }, Modifier.weight(1f), decimal = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Fiber (g)", fib, { fib = it; saved2 = false }, Modifier.weight(1f), decimal = false)
                    NumField("Water (ml)", wat, { wat = it; saved2 = false }, Modifier.weight(1f), decimal = false)
                }
                e2?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val k = kcal.toIntOrNull(); val p1 = pro.toIntOrNull(); val c1 = carb.toIntOrNull()
                        val f1 = fat.toIntOrNull(); val fi = fib.toIntOrNull(); val w1 = wat.toIntOrNull()
                        e2 = when {
                            k == null || k < 1200 -> "Calories below 1,200 kcal/day are not supported here. Very low intake is not recommended without medical supervision."
                            k > 5000 -> "Enter a realistic calorie target."
                            p1 == null || p1 !in 20..400 -> "Protein must be 20–400 g."
                            c1 == null || c1 !in 0..800 -> "Carbs must be 0–800 g."
                            f1 == null || f1 !in 10..300 -> "Fat must be 10–300 g."
                            fi == null || fi !in 0..100 -> "Fiber must be 0–100 g."
                            w1 == null || w1 !in 500..8000 -> "Water must be 500–8000 ml."
                            else -> null
                        }
                        if (e2 == null) {
                            vm.edit { p ->
                                p[K.KCAL] = k!!; p[K.PROTEIN] = p1!!; p[K.CARBS] = c1!!
                                p[K.FAT] = f1!!; p[K.FIBER] = fi!!; p[K.WATER] = w1!!
                            }
                            saved2 = true
                        }
                    }) { Text("Save targets") }
                    if (saved2) Text("Saved", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            SectionCard("Reminders") {
                ReminderRow(vm, "weight", "Weigh-in", set.rWeight)
                ReminderRow(vm, "lunch", "Lunch and nutrition", set.rLunch)
                ReminderRow(vm, "workout", "Workout (training days only)", set.rWorkout)
                ReminderRow(vm, "habits", "Daily checklist", set.rHabits)
                Note("Workout reminders are never sent on rest or recovery days. The weigh-in and lunch reminders are skipped if already logged.")
                if (Build.VERSION.SDK_INT >= 33)
                    OutlinedButton(onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow notifications") }
            }
        }
        item {
            SectionCard("Data") {
                Text("All data is stored on this device. No account or cloud needed.")
                ExportButton(vm, "Export all records to CSV")
                Note("Full backup/restore is not included in this version; the CSV export is the portable copy. Android may also include app data in its own device backup.")
            }
        }
        item {
            SectionCard("About") {
                Text("LEAN TRACK 1.0.0")
                Note("Units: kg, cm, km, kcal. Language: English.")
                Note("This app gives general fitness guidance, not medical advice. Calorie and nutrition values are approximate. If you have health concerns, or experience chest pain, dizziness or unusual shortness of breath, stop exercising and talk to a doctor.")
            }
        }
    }
}

@Composable
private fun ReminderRow(vm: AppVM, name: String, label: String, r: Reminder) {
    var picking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label)
            TextButton(onClick = { picking = true }, contentPadding = PaddingValues(0.dp)) { Text("%02d:%02d".format(r.minutes / 60, r.minutes % 60)) }
        }
        Switch(checked = r.enabled, onCheckedChange = { on -> vm.edit { p -> p[K.remOn(name)] = on } })
    }
    if (picking) {
        val st = rememberTimePickerState(r.minutes / 60, r.minutes % 60, true)
        AlertDialog(
            onDismissRequest = { picking = false }, title = { Text(label) },
            text = { TimePicker(state = st) },
            confirmButton = {
                TextButton(onClick = { vm.edit { p -> p[K.remMin(name)] = st.hour * 60 + st.minute }; picking = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }
        )
    }
}
