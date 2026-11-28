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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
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
    var editing by remember(deviceId, sensorId) { mutableStateOf(false) }
    var editedName by remember(deviceId, sensorId) { mutableStateOf("") }
    var saving by remember(deviceId, sensorId) { mutableStateOf(false) }
    var saveError by remember(deviceId, sensorId) { mutableStateOf<String?>(null) }
    Scaffold(topBar = {
        TopAppBar(title = { Text(name) }, navigationIcon = {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Natrag")
            }
        }, actions = {
            IconButton(onClick = { editedName = name; saveError = null; editing = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Postavke senzora")
            }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        state.latestLoading -> CircularProgressIndicator()
                        state.latestError != null -> Text("Očitavanje nije uspjelo: ${state.latestError}", color = MaterialTheme.colorScheme.error)
                        state.latest == null -> Text("Nema valjanog očitanja.")
                        else -> {
                            val latest = state.latest!!
                            Text("${String.format(Locale.getDefault(), "%.2f", latest.value)} $unit", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            val time = SimpleDateFormat("dd.MM.yyyy. HH:mm:ss", Locale.getDefault()).format(Date(latest.timestamp))
                            Text("Zadnje očitanje: $time", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Minimum i maksimum · ${range.label}", style = MaterialTheme.typography.labelMedium)
                    when {
                        state.historyError != null -> Text("Podaci nisu dostupni", style = MaterialTheme.typography.bodyMedium)
                        readings == null -> Text("Učitavanje…", style = MaterialTheme.typography.bodyMedium)
                        readings.isEmpty() -> Text("Nema mjerenja", style = MaterialTheme.typography.bodyMedium)
                        else -> {
                            val minValue = readings.minOf { it.value }
                            val maxValue = readings.maxOf { it.value }
                            val fontSize = MaterialTheme.typography.displaySmall.fontSize * 0.5f
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                Text("Min ${String.format(Locale.getDefault(), "%.2f", minValue)} $unit", fontSize = fontSize)
                                Text("Max ${String.format(Locale.getDefault(), "%.2f", maxValue)} $unit", fontSize = fontSize)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
              Column(Modifier.padding(16.dp)) {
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
    }
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Postavke senzora") },
            text = {
                Column {
                    OutlinedTextField(value = editedName, onValueChange = { editedName = it }, label = { Text("Naziv senzora") }, singleLine = true, enabled = !saving)
                    if (editedName.trim().length > 100) Text("Naziv može imati najviše 100 znakova.")
                    if (saving) Text("Čeka se potvrda spremanja…")
                    saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving && editedName.trim().isNotEmpty() && editedName.trim().length <= 100, onClick = {
                    saving = true
                    saveError = null
                    viewModel.renameSensor(editedName.trim()) { result ->
                        saving = false
                        result.onSuccess { editing = false }.onFailure { saveError = "Spremanje nije uspjelo. Provjerite vezu i dopuštenja." }
                    }
                }) { Text("Spremi") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(if (saving) "Zatvori" else "Odustani") } }
        )
    }
}

@Composable
private fun ReadingChart(readings: List<Reading>, unit: String, first: Long, last: Long) {
    val locale = Locale.getDefault()
    val min = remember(readings) { readings.minOf { it.value } }
    val max = remember(readings) { readings.maxOf { it.value } }
    val margin = if (max > min) (max - min) * 0.1 else maxOf(kotlin.math.abs(max) * 0.1, 0.01)
    val chartMin = min - margin
    val chartMax = max + margin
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
        val y = height - ((reading.value - chartMin) / (chartMax - chartMin)).toFloat() * height
        return Offset(x, y)
    }
    Text("${String.format(locale, "%.2f", chartMax)} $unit", style = MaterialTheme.typography.labelSmall)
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
    Text("${String.format(locale, "%.2f", chartMin)} $unit", style = MaterialTheme.typography.labelSmall)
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
