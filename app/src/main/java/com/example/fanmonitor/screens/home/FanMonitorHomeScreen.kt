package com.example.fanmonitor.screens.home

import android.net.Uri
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
        item { TitleSection(label = "Uređaji") }
        when {
            error != null -> item { Text("Učitavanje uređaja nije uspjelo: $error") }
            devices == null -> item { CircularProgressIndicator() }
            devices.isEmpty() -> item { Text("Nema uređaja.") }
            else -> items(devices, key = { it.id }) { device ->
                var editing by remember(device.id) { mutableStateOf(false) }
                var name by remember(device.id) { mutableStateOf(device.name) }
                var saving by remember(device.id) { mutableStateOf(false) }
                var saveError by remember(device.id) { mutableStateOf<String?>(null) }
                Card(
                    onClick = {
                        navController.navigate("${FanMonitorScreens.DeviceScreen.name}/${Uri.encode(device.id)}")
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(device.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                name = device.name
                                saveError = null
                                editing = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Preimenuj uređaj", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (device.name != device.id) {
                            Text(device.id, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (editing) {
                    AlertDialog(
                        onDismissRequest = { editing = false },
                        title = { Text("Naziv uređaja") },
                        text = {
                            Column {
                                OutlinedTextField(value = name, onValueChange = { name = it },
                                    label = { Text("Naziv") }, singleLine = true, enabled = !saving)
                                if (name.trim().length > 100) Text("Naziv može imati najviše 100 znakova.")
                                if (saving) Text("Čeka se potvrda spremanja…")
                                saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            }
                        },
                        confirmButton = {
                            TextButton(enabled = !saving && name.trim().isNotEmpty() && name.trim().length <= 100,
                                onClick = {
                                    saving = true
                                    saveError = null
                                    viewModel.renameDevice(device.id, name.trim()) { result ->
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
        }
    }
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

