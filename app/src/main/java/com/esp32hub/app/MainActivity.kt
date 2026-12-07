package com.esp32hub.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.esp32hub.app.model.DeviceRuntimeState
import com.esp32hub.app.model.DeviceType
import com.esp32hub.app.model.DiscoveredHost
import com.esp32hub.app.model.Esp32Device
import com.esp32hub.app.ui.ConfigWebViewScreen
import com.esp32hub.app.ui.DeviceEditorDialog
import com.esp32hub.app.ui.Esp32HubTheme
import com.esp32hub.app.ui.Esp32ViewModel
import com.esp32hub.app.ui.HubColors
import com.esp32hub.app.ui.MainTab
import com.esp32hub.app.ui.MainUiState

class MainActivity : ComponentActivity() {
    private val viewModel: Esp32ViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Esp32HubTheme {
                Esp32HubApp(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Esp32HubApp(vm: Esp32ViewModel) {
    val state by vm.uiState.collectAsState()
    val snackbarHost = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHost.showSnackbar(msg)
            vm.clearStatusMessage()
        }
    }

    val configTarget = state.configTarget
    if (configTarget != null) {
        ConfigWebViewScreen(
            device = configTarget,
            onClose = vm::closeConfig
        )
        return
    }

    Scaffold(
        containerColor = HubColors.Background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = HubColors.Surface,
                        titleContentColor = HubColors.TextPrimary
                    ),
                    title = {
                        DuxmanLedNextHeaderLogo()
                    },
                    actions = {
                        IconButton(onClick = vm::refreshAll) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Actualizar",
                                tint = HubColors.AccentCyan
                            )
                        }
                    }
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(HubColors.SpectrumBrush)
                )
            }
        },
        floatingActionButton = {
            if (state.activeTab == MainTab.DEVICES) {
                FloatingActionButton(
                    onClick = vm::openNewDeviceEditor,
                    containerColor = HubColors.SpectrumCyan,
                    contentColor = Color(0xFF041926),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Añadir ESP32")
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = HubColors.Surface) {
                NavigationBarItem(
                    selected = state.activeTab == MainTab.DEVICES,
                    onClick = { vm.selectTab(MainTab.DEVICES) },
                    icon = { Icon(Icons.Default.Devices, contentDescription = null) },
                    label = { Text("Dispositivos") }
                )
                NavigationBarItem(
                    selected = state.activeTab == MainTab.SCANNER,
                    onClick = { vm.selectTab(MainTab.SCANNER) },
                    icon = { Icon(Icons.Default.Radar, contentDescription = null) },
                    label = { Text("Escáner") }
                )
                NavigationBarItem(
                    selected = state.activeTab == MainTab.FIRMWARE,
                    onClick = { vm.selectTab(MainTab.FIRMWARE) },
                    icon = { Icon(Icons.Default.Code, contentDescription = null) },
                    label = { Text("ESP32") }
                )
                NavigationBarItem(
                    selected = state.activeTab == MainTab.SETTINGS,
                    onClick = { vm.selectTab(MainTab.SETTINGS) },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Ajustes") }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (state.activeTab) {
                MainTab.DEVICES -> DevicesScreen(state, vm)
                MainTab.SCANNER -> ScannerScreen(state, vm)
                MainTab.FIRMWARE -> FirmwareGuideScreen()
                MainTab.SETTINGS -> SettingsScreen(state, vm)
            }
        }
    }

    if (state.showEditor) {
        DeviceEditorDialog(
            initialDevice = state.editingDevice,
            timeoutMs = state.settings.timeoutMs,
            onDismiss = vm::closeEditor,
            onSave = vm::saveDevice,
            onDelete = vm::deleteDevice
        )
    }
}

@Composable
private fun DevicesScreen(state: MainUiState, vm: Esp32ViewModel) {
    val rooms = remember(state.devices) {
        state.devices.mapNotNull { it.room.takeIf { r -> r.isNotBlank() } }.distinct()
    }
    val filtered = remember(state.devices, state.runtime, state.searchQuery, state.activeFilter) {
        val q = state.searchQuery.trim().lowercase()
        state.devices.filter { dev ->
            val rt = state.runtime[dev.id]
            val passFilter = when {
                state.activeFilter == "on" -> rt?.power == true
                state.activeFilter == "online" -> rt?.online == true
                state.activeFilter == "offline" -> rt?.online == false
                state.activeFilter.startsWith("room:") -> dev.room == state.activeFilter.removePrefix("room:")
                else -> true
            }
            val passSearch = q.isEmpty() ||
                dev.name.lowercase().contains(q) ||
                dev.host.lowercase().contains(q) ||
                dev.room.lowercase().contains(q)
            passFilter && passSearch
        }
    }

    val onlineCount = state.devices.count { state.runtime[it.id]?.online == true }
    val onCount = state.devices.count { state.runtime[it.id]?.power == true }
    val offlineCount = state.devices.count { state.runtime[it.id]?.online == false }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiFilterCard(
                    title = "Todos",
                    value = state.devices.size.toString(),
                    accentColor = HubColors.TextPrimary,
                    selected = state.activeFilter == "all",
                    onClick = { vm.selectFilter("all") },
                    modifier = Modifier.weight(1f)
                )
                KpiFilterCard(
                    title = "Online",
                    value = onlineCount.toString(),
                    accentColor = HubColors.Emerald,
                    selected = state.activeFilter == "online",
                    onClick = {
                        vm.selectFilter(if (state.activeFilter == "online") "all" else "online")
                    },
                    modifier = Modifier.weight(1f)
                )
                KpiFilterCard(
                    title = "Activos",
                    value = onCount.toString(),
                    accentColor = HubColors.SpectrumCyan,
                    selected = state.activeFilter == "on",
                    onClick = {
                        vm.selectFilter(if (state.activeFilter == "on") "all" else "on")
                    },
                    modifier = Modifier.weight(1f)
                )
                KpiFilterCard(
                    title = "Offline",
                    value = offlineCount.toString(),
                    accentColor = HubColors.Rose,
                    selected = state.activeFilter == "offline",
                    onClick = {
                        vm.selectFilter(if (state.activeFilter == "offline") "all" else "offline")
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = vm::updateSearch,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HubColors.AccentCyan) },
                placeholder = { Text("Buscar por nombre, IP o zona...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (rooms.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rooms.forEach { room ->
                        val key = "room:$room"
                        FilterChip(
                            selected = state.activeFilter == key,
                            onClick = {
                                vm.selectFilter(if (state.activeFilter == key) "all" else key)
                            },
                            label = { Text(room, maxLines = 1) }
                        )
                    }
                }
            }
        }

        if (filtered.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { vm.toggleAllVisible(true, filtered) },
                        border = BorderStroke(1.dp, HubColors.SpectrumCyan.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Encender todos", maxLines = 1, softWrap = false, color = HubColors.SpectrumCyan)
                    }
                    OutlinedButton(
                        onClick = { vm.toggleAllVisible(false, filtered) },
                        border = BorderStroke(1.dp, HubColors.Rose.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Apagar todos", maxLines = 1, softWrap = false, color = HubColors.Rose)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = HubColors.Card),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No hay dispositivos visibles", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pulsa + para añadir un ESP32 o usa el Escáner mDNS/IP.",
                            color = HubColors.TextMuted,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { device ->
                DeviceCard(
                    device = device,
                    runtime = state.runtime[device.id] ?: DeviceRuntimeState(),
                    onToggle = { vm.togglePower(device, !(state.runtime[device.id]?.power == true)) },
                    onOpenConfig = { vm.openConfig(device) },
                    onRefresh = { vm.refreshDevice(device) },
                    onEdit = { vm.openEditDeviceEditor(device) }
                )
            }
        }
    }
}

@Composable
private fun DuxmanLedNextHeaderLogo() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "duxman-led",
                    style = TextStyle(
                        brush = HubColors.SpectrumBrush,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic
                    )
                )
                Text(
                    text = "next »",
                    style = TextStyle(
                        brush = HubColors.SpectrumBrush,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic
                    )
                )
            }
            Text(
                text = "1.0.0-beta2 · Hub",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = HubColors.VersionTeal,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun KpiFilterCard(
    title: String,
    value: String,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(70.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) HubColors.CardElevated else HubColors.Card,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else HubColors.CardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accentColor else HubColors.TextMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun DeviceCard(
    device: Esp32Device,
    runtime: DeviceRuntimeState,
    onToggle: () -> Unit,
    onOpenConfig: () -> Unit,
    onRefresh: () -> Unit,
    onEdit: () -> Unit
) {
    val isOn = runtime.power == true
    val borderColor = if (isOn) HubColors.AccentCyan.copy(alpha = 0.55f) else HubColors.CardBorder

    val statusText: String
    val statusColor: Color
    when {
        runtime.checking -> {
            statusText = "Comprobando..."
            statusColor = HubColors.Amber
        }
        runtime.online == true -> {
            statusText = "En línea"
            statusColor = HubColors.Emerald
        }
        runtime.online == false -> {
            statusText = "Sin conexión"
            statusColor = HubColors.Rose
        }
        else -> {
            statusText = "Pendiente"
            statusColor = HubColors.TextMuted
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isOn) HubColors.CardElevated else HubColors.Card
        ),
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isOn) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(HubColors.SpectrumBrush)
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenConfig,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isOn) HubColors.AccentCyan.copy(alpha = 0.18f) else HubColors.Background.copy(alpha = 0.7f),
                    border = BorderStroke(
                        1.dp,
                        if (isOn) HubColors.AccentCyan.copy(alpha = 0.55f) else HubColors.CardBorder
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = deviceTypeIcon(device.type),
                            contentDescription = "Abrir web del dispositivo",
                            tint = if (isOn) HubColors.AccentCyan else HubColors.TextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(device.normalizedHost())
                            if (device.room.isNotBlank()) append(" · ${device.room}")
                        },
                        color = HubColors.TextMuted,
                        fontSize = 13.sp
                    )
                }

                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = HubColors.Background.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("ESTADO ACTUAL", fontSize = 11.sp, color = HubColors.TextMuted)
                        Text(
                            text = when (runtime.power) {
                                true -> "ENCENDIDO"
                                false -> "APAGADO"
                                null -> "DESCONOCIDO"
                            },
                            fontWeight = FontWeight.Bold,
                            color = if (isOn) HubColors.AccentCyan else HubColors.TextPrimary
                        )
                    }

                    Button(
                        onClick = onToggle,
                        enabled = !runtime.busy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOn) HubColors.Emerald else HubColors.AccentBlue,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (runtime.busy) "Enviando..." else if (isOn) "Apagar" else "Encender")
                    }
                }
            }

            val ledSummary = listOfNotNull(
                runtime.effectLabel,
                runtime.paletteLabel,
                runtime.brightness?.let { "Brillo $it" }
            )
            if (ledSummary.isNotEmpty() || runtime.primaryColors.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (runtime.primaryColors.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            runtime.primaryColors.take(4).forEach { hex ->
                                val swatchColor = parseHexColorOrNull(hex)
                                if (swatchColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(swatchColor)
                                    )
                                }
                            }
                        }
                    }
                    if (ledSummary.isNotEmpty()) {
                        Text(
                            text = ledSummary.joinToString(" · "),
                            color = HubColors.AccentCyan.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val telemetry = buildList {
                runtime.rssi?.let { add("Wi-Fi $it dBm") }
                runtime.temperature?.let { add("%.1f °C".format(it)) }
                runtime.uptimeSec?.takeIf { it > 0 }?.let { sec ->
                    val h = sec / 3600
                    val m = (sec % 3600) / 60
                    add(if (h > 0) "Activo ${h}h ${m}m" else "Activo ${m}m")
                }
            }
            if (telemetry.isNotEmpty()) {
                Text(
                    text = telemetry.joinToString("  •  "),
                    color = HubColors.TextMuted,
                    fontSize = 12.sp
                )
            }
            if (runtime.note.isNotBlank()) {
                Text(runtime.note, color = HubColors.Rose, fontSize = 12.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenConfig,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.SettingsApplications, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Abrir configuración")
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Actualizar")
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar")
                }
            }
            }
        }
    }
}

@Composable
private fun ScannerScreen(state: MainUiState, vm: Esp32ViewModel) {
    var subnet by remember { mutableStateOf("192.168.1") }
    var startIp by remember { mutableStateOf("1") }
    var endIp by remember { mutableStateOf("254") }
    var port by remember { mutableStateOf("80") }
    var probePath by remember { mutableStateOf("/api/v1/state") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HubColors.Card)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Descubrimiento mDNS nativo (_http._tcp)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        "Android NsdManager busca automáticamente ESP32 que publiquen servicios HTTP en tu Wi-Fi.",
                        color = HubColors.TextMuted,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = { if (state.mdnsActive) vm.stopMdnsDiscovery() else vm.startMdnsDiscovery() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (state.mdnsActive) "Detener búsqueda mDNS" else "Buscar dispositivos mDNS")
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = HubColors.Card)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Escáner HTTP por subred", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = subnet,
                        onValueChange = { subnet = it },
                        label = { Text("Subred") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startIp,
                            onValueChange = { startIp = it },
                            label = { Text("IP inicio") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endIp,
                            onValueChange = { endIp = it },
                            label = { Text("IP fin") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = port,
                            onValueChange = { port = it },
                            label = { Text("Puerto") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = probePath,
                        onValueChange = { probePath = it },
                        label = { Text("Ruta de prueba") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (state.scanningIp) {
                                vm.stopIpScan()
                            } else {
                                vm.startIpScan(
                                    subnet = subnet,
                                    startIp = startIp.toIntOrNull() ?: 1,
                                    endIp = endIp.toIntOrNull() ?: 254,
                                    port = port.toIntOrNull() ?: 80,
                                    path = probePath
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (state.scanningIp) "Detener escaneo" else "Escanear subred")
                    }
                    if (state.scanProgressText.isNotBlank()) {
                        Text(state.scanProgressText, color = HubColors.TextMuted, fontSize = 12.sp)
                    }
                }
            }
        }

        items(state.discoveredHosts, key = { it.addressWithPort }) { host ->
            DiscoveredHostRow(
                host = host,
                alreadyAdded = state.devices.any { it.normalizedHost() == host.addressWithPort },
                onAdd = { vm.addDiscoveredHost(host) }
            )
        }
    }
}

@Composable
private fun DiscoveredHostRow(host: DiscoveredHost, alreadyAdded: Boolean, onAdd: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = HubColors.Card)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(host.name, fontWeight = FontWeight.Bold)
                Text("${host.addressWithPort} · ${host.source}", color = HubColors.TextMuted, fontSize = 12.sp)
            }
            Button(enabled = !alreadyAdded, onClick = onAdd) {
                Text(if (alreadyAdded) "Añadido" else "+ Añadir")
            }
        }
    }
}

@Composable
private fun FirmwareGuideScreen() {
    val clipboard = LocalClipboardManager.current
    val snippet = remember {
        """
        #include <WiFi.h>
        #include <WebServer.h>
        #include <ESPmDNS.h>

        WebServer server(80);
        const int RELAY_PIN = 2;
        bool powerState = false;

        void handleStatus() {
          String json = "{\"name\":\"ESP32 Salon\",\"power\":" +
                        String(powerState ? "true" : "false") +
                        ",\"rssi\":" + String(WiFi.RSSI()) +
                        ",\"uptime\":" + String(millis() / 1000) + "}";
          server.send(200, "application/json", json);
        }

        void handlePower() {
          String body = server.arg("plain");
          if (body.indexOf("true") >= 0) powerState = true;
          else if (body.indexOf("false") >= 0) powerState = false;
          digitalWrite(RELAY_PIN, powerState ? HIGH : LOW);
          handleStatus();
        }

        void setup() {
          pinMode(RELAY_PIN, OUTPUT);
          WiFi.begin("TU_WIFI", "TU_PASSWORD");
          while (WiFi.status() != WL_CONNECTED) delay(300);
          MDNS.begin("esp32-salon");
          MDNS.addService("http", "tcp", 80); // Detectable por Android NsdManager
          server.on("/", HTTP_GET, [](){ server.send(200, "text/html", "<h1>Config ESP32</h1>"); });
          server.on("/api/v1/state", HTTP_GET, handleStatus);
          server.on("/api/v1/state", HTTP_PATCH, handlePower);
          server.begin();
        }

        void loop() { server.handleClient(); }
        """.trimIndent()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Integración nativa con ESP32", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(
            "Al ser una app Android nativa con permisos de red local, no necesitas cabeceras CORS ni proxy en tu ESP32. Añade MDNS.addService(\"http\", \"tcp\", 80) si quieres autodescubrimiento.",
            color = HubColors.TextMuted,
            fontSize = 14.sp
        )
        Button(onClick = { clipboard.setText(AnnotatedString(snippet)) }) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copiar código Arduino")
        }
        Surface(
            color = Color(0xFF060A14),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, HubColors.CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = snippet,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = Color(0xFFCBD5E1),
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun SettingsScreen(state: MainUiState, vm: Esp32ViewModel) {
    val clipboard = LocalClipboardManager.current
    var importText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Ajustes", fontWeight = FontWeight.Bold, fontSize = 18.sp)

        Card(colors = CardDefaults.cardColors(containerColor = HubColors.Card)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Actualización automática", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0L to "Manual", 5000L to "5 s", 15000L to "15 s", 30000L to "30 s").forEach { (ms, label) ->
                        FilterChip(
                            selected = state.settings.pollIntervalMs == ms,
                            onClick = { vm.updateSettings { it.copy(pollIntervalMs = ms) } },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = HubColors.Card)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Copia de seguridad JSON", fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(vm.exportDevicesJson())) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Copiar JSON") }
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Pegar JSON para importar") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = importText.isNotBlank(),
                    onClick = {
                        vm.importDevicesJson(importText)
                        importText = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Importar lista") }
            }
        }
    }
}

private fun deviceTypeIcon(type: DeviceType) = when (type) {
    DeviceType.LIGHT -> Icons.Default.Lightbulb
    DeviceType.PLUG -> Icons.Default.Power
    DeviceType.FAN -> Icons.Default.Air
    DeviceType.WATER -> Icons.Default.WaterDrop
    DeviceType.SENSOR -> Icons.Default.Sensors
    DeviceType.CHIP -> Icons.Default.Memory
}

private fun parseHexColorOrNull(hex: String): Color? = runCatching {
    Color(android.graphics.Color.parseColor(hex.trim()))
}.getOrNull()
