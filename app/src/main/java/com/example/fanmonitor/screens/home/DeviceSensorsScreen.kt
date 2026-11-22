package com.example.fanmonitor.screens.home

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.fanmonitor.model.Sensor
import com.example.fanmonitor.navigation.FanMonitorScreens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceSensorsScreen(navController: NavController, deviceId: String, viewModel: HomeViewModel) {
    val state by viewModel.state.collectAsState()
    val device = state.devices?.find { it.id == deviceId }
    DisposableEffect(viewModel, deviceId) {
        viewModel.showDevice(deviceId)
        onDispose { viewModel.showDevice(null) }
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(device?.name ?: deviceId) }, navigationIcon = {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Natrag")
            }
        })
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(8.dp)) {
            item { TitleSection(label = "Senzori") }
            when {
                state.error != null -> item { Text("Učitavanje uređaja nije uspjelo: ${state.error}") }
                state.devices == null -> item { CircularProgressIndicator() }
                device == null -> item { Text("Uređaj više nije dostupan.") }
                device.sensors.isEmpty() -> item { Text("Nema registriranih senzora.") }
                else -> items(device.sensors, key = { it.id }) { sensor ->
                    SensorContent(deviceId, sensor, state.readings[SensorKey(deviceId, sensor.id)], viewModel) {
                        navController.navigate("${FanMonitorScreens.DetailsScreen.name}/${Uri.encode(deviceId)}/${Uri.encode(sensor.id)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SensorContent(deviceId: String, sensor: Sensor, readingState: ReadingState?, viewModel: HomeViewModel, onOpen: () -> Unit) {
    var editing by remember(deviceId, sensor.id) { mutableStateOf(false) }
    var name by remember(deviceId, sensor.id) { mutableStateOf(sensor.name) }
    var saving by remember(deviceId, sensor.id) { mutableStateOf(false) }
    var saveError by remember(deviceId, sensor.id) { mutableStateOf<String?>(null) }
    val readingText = when {
        readingState?.error != null -> "Pogreška čitanja: ${readingState.error}"
        readingState == null || readingState.loading -> "Učitavanje…"
        readingState.reading == null -> "Nema valjanog očitanja."
        else -> formatReading(readingState.reading, sensor.unit)
    }
    SensorCard(name = sensor.name, reading = readingText, onClick = onOpen, onRename = {
        name = sensor.name
        saveError = null
        editing = true
    })
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Naziv senzora") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Naziv") },
                        singleLine = true,
                        enabled = !saving
                    )
                    if (name.trim().length > 100) Text("Naziv može imati najviše 100 znakova.")
                    if (saving) Text("Čeka se potvrda spremanja…")
                    saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving && name.trim().isNotEmpty() && name.trim().length <= 100, onClick = {
                    saving = true
                    saveError = null
                    viewModel.renameSensor(SensorKey(deviceId, sensor.id), name.trim()) { result ->
                        saving = false
                        result.onSuccess { editing = false }
                            .onFailure { saveError = "Spremanje nije uspjelo. Provjerite vezu i dopuštenja." }
                    }
                }) { Text("Spremi") }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) { Text(if (saving) "Zatvori" else "Odustani") }
            }
        )
    }
}

private fun formatReading(reading: com.example.fanmonitor.model.Reading, unit: String): String {
    val locale = java.util.Locale.getDefault()
    val time = java.text.SimpleDateFormat("dd.MM.yyyy. HH:mm:ss", locale).format(java.util.Date(reading.timestamp))
    val value = String.format(locale, "%.2f", reading.value)
    return "$value $unit · $time"
}
