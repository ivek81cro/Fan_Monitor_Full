package com.example.fanmonitor.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.fanmonitor.R
import com.example.fanmonitor.navigation.FanMonitorScreens
import com.example.fanmonitor.model.Sensor
import com.google.firebase.auth.FirebaseAuth

@Composable
fun FanMonitorHomeScreen(navController: NavController) {
    Scaffold(
        topBar = { FanMonitorTopAppBar(title = "Sensor Monitor", navController = navController) },
        floatingActionButton = { FABContent {} }
    ) { padding ->
        Surface(modifier = Modifier.fillMaxSize().padding(padding)) { HomeContent(navController) }
    }
}

@Composable
fun HomeContent(navController: NavController) {
    val viewModel: HomeViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val state by viewModel.state.collectAsState()
    val devices = state.devices
    val error = state.error
    LazyColumn(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        item { TitleSection(label = "Senzori") }
        if (error != null) item { Text("Učitavanje uređaja nije uspjelo: $error") }
        else if (devices == null) item { CircularProgressIndicator() }
        else if (devices.isEmpty()) item { Text("Nema uređaja.") }
        devices?.let { list -> items(list, key = { it.id }) { device ->
            if (device.sensors.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("Nema registriranih senzora.", modifier = Modifier.padding(16.dp))
                }
            }
            device.sensors.forEach { sensor -> SensorContent(device.id, sensor, state.readings[SensorKey(device.id, sensor.id)], viewModel) {
                navController.navigate("${FanMonitorScreens.DetailsScreen.name}/${android.net.Uri.encode(device.id)}/${android.net.Uri.encode(sensor.id)}")
            } }
        } }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FanMonitorTopAppBar(
    title: String,
    showProfile: Boolean = true,
    navController: NavController
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showProfile) {
                    Image(
                        painter = painterResource(R.drawable.sensor_icon),
                        contentDescription = "Sensor icon",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .size(45.dp)
                            .padding(start = 5.dp, end = 5.dp)
                    )
                }
                Text(
                    text = title,
                    color = Color.Black.copy(alpha = 0.7f),
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 25.sp)
                )
                Spacer(modifier = Modifier.width(150.dp))
            }
        },
        //Sign out button
        actions = {
            IconButton(
                onClick = {
                    FirebaseAuth.getInstance().signOut().run {
                        navController.navigate(FanMonitorScreens.LoginScreen.name) {
                            popUpTo(FanMonitorScreens.HomeScreen.name) { inclusive = true }
                        }
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.Clear,
                    contentDescription = "Favorites"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF92CBDF),
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun TitleSection(modifier: Modifier = Modifier, label: String) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 5.dp)
    ) {
        Column(modifier = Modifier.background(Color(0xFF92CBDF))) {
            Text(
                text = label,
                style = TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = 25.sp,
                    fontStyle = FontStyle.Normal
                ),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 15.dp, bottom = 15.dp)
            )
        }
    }
}

@Composable
fun FABContent(onTap: () -> Unit) {
    FloatingActionButton(
        onClick = { onTap() },
        shape = RoundedCornerShape(50.dp),
        containerColor = Color(0xFF92CBDF)
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Add Fan",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

