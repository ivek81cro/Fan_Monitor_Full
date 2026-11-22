package com.example.fanmonitor.screens.details

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.fanmonitor.model.Reading
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FanMonitorDetailsScreen(navController: NavController, deviceId: String, sensorId: String) {
    val viewModel: DetailsViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val state by viewModel.state.collectAsState()
    LaunchedEffect(deviceId, sensorId) { viewModel.open(deviceId, sensorId) }
    val range = state.range
    val readings = state.readings
    val name = state.sensor?.name ?: sensorId
    val unit = state.sensor?.unit.orEmpty()
    val error = state.sensorError ?: state.historyError
    Scaffold(topBar = {
        TopAppBar(title = { Text(name) }, navigationIcon = {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Natrag")
            }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("Povijest mjerenja", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HistoryRange.entries.forEach { option ->
                    FilterChip(selected = range == option, onClick = { viewModel.selectRange(option) }, label = { Text(option.label) })
                }
            }
            Spacer(Modifier.height(24.dp))
            when {
                error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                readings == null -> CircularProgressIndicator()
                readings.isEmpty() -> Text("Nema mjerenja u odabranom razdoblju.")
                else -> {
                    key(deviceId, sensorId, range, state.rangeEnd) {
                        ReadingChart(readings, unit, state.rangeStart, state.rangeEnd)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("Broj mjerenja u razdoblju: ${readings.size}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ReadingChart(readings: List<Reading>, unit: String, first: Long, last: Long) {
    val locale = Locale.getDefault()
    val min = remember(readings) { readings.minOf { it.value } }
    val max = remember(readings) { readings.maxOf { it.value } }
    val date = remember(locale) { SimpleDateFormat("dd.MM. HH:mm", locale) }
    val fullDate = remember(locale) { SimpleDateFormat("dd.MM.yyyy. HH:mm:ss", locale) }
    val lineColor = MaterialTheme.colorScheme.primary
    var zoom by remember { mutableFloatStateOf(1f) }
    var start by remember { mutableFloatStateOf(0f) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = remember(readings, selectedId) { selectedId?.let { id -> readings.firstOrNull { it.id == id } } }
    val visibleWidth = 1f / zoom
    fun normalizedTime(reading: Reading): Float =
        ((reading.timestamp - first).toDouble() / (last - first)).toFloat()
    fun position(reading: Reading, width: Float, height: Float): Offset {
        val x = (normalizedTime(reading) - start) / visibleWidth * width
        val y = if (max == min) height / 2 else height - ((reading.value - min) / (max - min)).toFloat() * height
        return Offset(x, y)
    }
    Text("${String.format(locale, "%.2f", max)} $unit", style = MaterialTheme.typography.labelSmall)
    Canvas(Modifier.fillMaxWidth().height(220.dp).padding(vertical = 8.dp)
        .pointerInput(readings, zoom, start) {
            detectTapGestures { tap ->
                val closest = readings.asSequence().filter { normalizedTime(it) in start..(start + visibleWidth) }
                    .minByOrNull { (position(it, size.width.toFloat(), size.height.toFloat()) - tap).getDistance() }
                selectedId = closest?.takeIf {
                    (position(it, size.width.toFloat(), size.height.toFloat()) - tap).getDistance() <= 32.dp.toPx()
                }?.id
            }
        }
        .pointerInput(readings) {
            detectTransformGestures { centroid, pan, gestureZoom, _ ->
                val anchor = (centroid.x / size.width).coerceIn(0f, 1f)
                val oldWidth = 1f / zoom
                val newZoom = (zoom * gestureZoom).coerceIn(1f, 20f)
                val newWidth = 1f / newZoom
                start = (start + anchor * (oldWidth - newWidth) - pan.x / size.width * newWidth)
                    .coerceIn(0f, 1f - newWidth)
                zoom = newZoom
            }
        }) {
        drawLine(Color.LightGray, Offset(0f, 0f), Offset(0f, size.height), 2f)
        drawLine(Color.LightGray, Offset(0f, size.height), Offset(size.width, size.height), 2f)
        clipRect {
            val path = Path()
            readings.forEachIndexed { index, reading ->
                val point = position(reading, size.width, size.height)
                if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            drawPath(path, lineColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
            if (readings.size <= 100 || zoom > 1f) {
                readings.asSequence().filter { normalizedTime(it) in start..(start + visibleWidth) }.forEach {
                    drawCircle(lineColor, radius = 3.dp.toPx(), center = position(it, size.width, size.height))
                }
            }
            selected?.let {
                val point = position(it, size.width, size.height)
                drawCircle(Color.White, radius = 7.dp.toPx(), center = point)
                drawCircle(lineColor, radius = 5.dp.toPx(), center = point)
            }
        }
    }
    Text("${String.format(locale, "%.2f", min)} $unit", style = MaterialTheme.typography.labelSmall)
    val visibleFirst = first + ((last - first).toDouble() * start).toLong()
    val visibleLast = first + ((last - first).toDouble() * (start + visibleWidth)).toLong()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(date.format(Date(visibleFirst)), style = MaterialTheme.typography.labelSmall)
        Text(date.format(Date(visibleLast)), style = MaterialTheme.typography.labelSmall)
    }
    Spacer(Modifier.height(16.dp))
    if (selected == null) {
        Text("Dodirnite točku za detalje. Približite graf s dva prsta.", style = MaterialTheme.typography.bodySmall)
    } else {
        Text("Odabrano mjerenje", style = MaterialTheme.typography.titleSmall)
        Text("${String.format(locale, "%.2f", selected.value)} $unit · ${fullDate.format(Date(selected.timestamp))}")
    }
}
