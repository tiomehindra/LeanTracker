@file:OptIn(ExperimentalMaterial3Api::class)

package com.leantrack.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leantrack.app.domain.Fmt

@Composable
fun SectionCard(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
fun ProgressRow(label: String, value: Double, target: Double, unit: String) {
    val frac = if (target > 0) (value / target).toFloat() else 0f
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("${Fmt.n0(value)} / ${Fmt.n0(target)} $unit", style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { frac.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun NumField(
    label: String, value: String, onChange: (String) -> Unit,
    modifier: Modifier = Modifier, decimal: Boolean = true, error: String? = null
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier
    )
}

@Composable
fun TextFieldX(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, error: String? = null) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { { Text(it) } }, modifier = modifier
    )
}

@Composable
fun ConfirmDialog(text: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo, title = { Text("Please confirm") }, text = { Text(text) },
        confirmButton = { TextButton(onYes) { Text("Delete") } },
        dismissButton = { TextButton(onNo) { Text("Cancel") } }
    )
}

@Composable
fun LineChart(
    values: List<Double>, labels: List<String>, avg: List<Double?>? = null,
    unit: String = "", modifier: Modifier = Modifier
) {
    if (values.size < 2) { Note("Add at least two entries to see a chart."); return }
    val all = values + (avg?.filterNotNull() ?: emptyList())
    var lo = all.min() - 0.3; var hi = all.max() + 0.3
    if (hi - lo < 0.5) { lo -= 0.25; hi += 0.25 }
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val avgC = MaterialTheme.colorScheme.tertiary
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val w = size.width; val h = size.height; val pad = 10f
            fun x(i: Int) = pad + (w - 2 * pad) * i / (values.size - 1).toFloat()
            fun y(v: Double) = h - pad - ((v - lo) / (hi - lo)).toFloat() * (h - 2 * pad)
            for (i in 0..2) {
                val gy = pad + (h - 2 * pad) * i / 2f
                drawLine(grid, Offset(0f, gy), Offset(w, gy), 1f)
            }
            if (avg != null) {
                val p = Path(); var started = false
                avg.forEachIndexed { i, a ->
                    if (a != null) { if (!started) { p.moveTo(x(i), y(a)); started = true } else p.lineTo(x(i), y(a)) }
                }
                drawPath(p, avgC, style = Stroke(3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
            }
            val path = Path()
            values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
            drawPath(path, line, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            values.forEachIndexed { i, v -> drawCircle(line, 6f, Offset(x(i), y(v))) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(labels.first(), fontSize = 11.sp)
            Text("${Fmt.n1(values.min())}–${Fmt.n1(values.max())} $unit", fontSize = 11.sp)
            Text(labels.last(), fontSize = 11.sp)
        }
    }
}

@Composable
fun BarChart(values: List<Double>, labels: List<String>, modifier: Modifier = Modifier) {
    val mx = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    Row(modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { i, v ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text(Fmt.n0(v), fontSize = 10.sp)
                Box(
                    Modifier.fillMaxWidth().height((80 * (v / mx)).dp.coerceAtLeast(2.dp))
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                )
                Text(labels[i], fontSize = 10.sp)
            }
        }
    }
}
