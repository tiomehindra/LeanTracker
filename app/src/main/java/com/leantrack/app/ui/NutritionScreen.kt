@file:OptIn(ExperimentalMaterial3Api::class)

package com.leantrack.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.leantrack.app.data.FoodItem
import com.leantrack.app.data.FoodLog
import com.leantrack.app.domain.*
import java.time.LocalDate
import androidx.compose.runtime.*

private val meals = listOf("Breakfast", "Lunch", "Dinner", "Snacks")

@Composable
fun NutritionScreen(vm: AppVM) {
    val set by vm.settings.collectAsState()
    val snap by vm.snap.collectAsState()
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val date = vm.today.plusDays(offset.toLong())
    val key = date.toString()
    val tot = snap.totals(key)
    var addMeal by remember { mutableStateOf<String?>(null) }
    var del by remember { mutableStateOf<FoodLog?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset-- }) { Icon(Icons.Filled.ChevronLeft, "Previous day") }
                Text(if (offset == 0) "Today · ${Fmt.d(date)}" else Fmt.d(date), fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { offset++ }, enabled = offset < 0) { Icon(Icons.Filled.ChevronRight, "Next day") }
            }
        }
        item {
            SectionCard("Daily totals") {
                ProgressRow("Calories", tot.kcal, set.kcal.toDouble(), "kcal")
                ProgressRow("Protein", tot.p, set.protein.toDouble(), "g")
                ProgressRow("Carbohydrates", tot.c, set.carbs.toDouble(), "g")
                ProgressRow("Fat", tot.f, set.fat.toDouble(), "g")
                ProgressRow("Fiber", tot.fiber, set.fiber.toDouble(), "g")
                Note("Remaining: ${Fmt.n0((set.kcal - tot.kcal).coerceAtLeast(0.0))} kcal · ${Fmt.n0((set.protein - tot.p).coerceAtLeast(0.0))} g protein")
            }
        }
        meals.forEach { meal ->
            item(key = meal) {
                val logs = snap.foodLogs.filter { it.date == key && it.meal == meal }
                SectionCard("$meal · ${Fmt.n0(logs.sumOf { it.kcal })} kcal") {
                    if (logs.isEmpty()) Note("Nothing logged yet.")
                    logs.forEach { l ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(l.name)
                                Note("${l.serving} · ${Fmt.n0(l.kcal)} kcal · P ${Fmt.n1(l.protein)} C ${Fmt.n1(l.carbs)} F ${Fmt.n1(l.fat)}")
                            }
                            IconButton(onClick = { del = l }) { Icon(Icons.Filled.Delete, "Delete") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { addMeal = meal }) { Text("Add food") }
                        val prev = date.minusDays(1).toString()
                        if (logs.isEmpty() && snap.foodLogs.any { it.date == prev && it.meal == meal })
                            OutlinedButton(onClick = { vm.copyMeal(prev, key, meal) }) { Text("Copy yesterday") }
                    }
                }
            }
        }
        item {
            Note("Nutrition values are approximate. Built-in foods are typical estimates and vary by brand and cooking. Add custom foods for accuracy. Avoid extreme calorie restriction.")
        }
    }
    addMeal?.let { m -> AddFoodDialog(vm, m, date) { addMeal = null } }
    del?.let { l -> ConfirmDialog("Delete ${l.name}?", { vm.deleteFoodLog(l); del = null }, { del = null }) }
}

@Composable
private fun AddFoodDialog(vm: AppVM, meal: String, date: LocalDate, onClose: () -> Unit) {
    val snap by vm.snap.collectAsState()
    var custom by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<FoodItem?>(null) }
    var qty by remember { mutableStateOf("1") }
    var name by remember { mutableStateOf("") }
    var serving by remember { mutableStateOf("1 serving") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var f by remember { mutableStateOf("") }
    var fi by remember { mutableStateOf("") }
    var saveCustom by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    val frequent = remember(snap.foodLogs, snap.foods) {
        snap.foodLogs.groupingBy { it.name }.eachCount().entries.sortedByDescending { it.value }
            .mapNotNull { e -> snap.foods.firstOrNull { it.name == e.key } }.take(6)
    }
    val shown = snap.foods.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }.take(40)

    AlertDialog(
        onDismissRequest = onClose, title = { Text("Add to $meal") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = !custom, onClick = { custom = false }, label = { Text("Food list") })
                    FilterChip(selected = custom, onClick = { custom = true }, label = { Text("Custom") })
                }
                if (!custom) {
                    if (frequent.isNotEmpty()) {
                        Note("Frequently used")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            frequent.forEach { fd -> FilterChip(selected = selected == fd, onClick = { selected = fd }, label = { Text(fd.name) }) }
                        }
                    }
                    TextFieldX("Search", query, { query = it })
                    Column(Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())) {
                        shown.forEach { fd ->
                            TextButton(onClick = { selected = fd }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(fd.name + if (selected == fd) "  ✓" else "")
                                    Text("${fd.serving} · ${Fmt.n0(fd.kcal)} kcal" + if (fd.estimated) " · estimate" else "", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    selected?.let { s ->
                        NumField("Servings (× ${s.serving})", qty, { qty = it })
                        val q = qty.num() ?: 0.0
                        Note("= ${Fmt.n0(s.kcal * q)} kcal · P ${Fmt.n1(s.protein * q)} g · C ${Fmt.n1(s.carbs * q)} g · F ${Fmt.n1(s.fat * q)} g")
                        if (s.estimated) Note("Estimated values.")
                    }
                } else {
                    TextFieldX("Food name", name, { name = it })
                    TextFieldX("Serving size", serving, { serving = it })
                    NumField("Calories", kcal, { kcal = it })
                    NumField("Protein (g)", p, { p = it })
                    NumField("Carbohydrates (g)", c, { c = it })
                    NumField("Fat (g)", f, { f = it })
                    NumField("Fiber (g)", fi, { fi = it })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(saveCustom, { saveCustom = it }); Text("Save to my food list")
                    }
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!custom) {
                    val s = selected; val q = qty.num()
                    if (s == null) err = "Pick a food first."
                    else if (q == null || q <= 0 || q > 50) err = "Enter a valid number of servings."
                    else {
                        vm.addFoodLog(FoodLog(date = date.toString(), meal = meal, name = s.name, serving = "${Fmt.n1(q)} × ${s.serving}",
                            kcal = s.kcal * q, protein = s.protein * q, carbs = s.carbs * q, fat = s.fat * q, fiber = s.fiber * q))
                        onClose()
                    }
                } else {
                    val k = kcal.num(); val pp = p.num() ?: 0.0; val cc = c.num() ?: 0.0; val ff = f.num() ?: 0.0; val ffi = fi.num() ?: 0.0
                    err = when {
                        name.isBlank() -> "Enter a food name."
                        k == null || k < 0 || k > 5000 -> "Enter valid calories."
                        listOf(pp, cc, ff, ffi).any { it < 0 || it > 1000 } -> "Macro values look invalid."
                        else -> null
                    }
                    if (err == null) {
                        if (saveCustom) vm.saveFood(FoodItem(name = name.trim(), serving = serving.trim(), kcal = k!!, protein = pp, carbs = cc, fat = ff, fiber = ffi, estimated = false, custom = true))
                        vm.addFoodLog(FoodLog(date = date.toString(), meal = meal, name = name.trim(), serving = serving.trim(), kcal = k!!, protein = pp, carbs = cc, fat = ff, fiber = ffi))
                        onClose()
                    }
                }
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
