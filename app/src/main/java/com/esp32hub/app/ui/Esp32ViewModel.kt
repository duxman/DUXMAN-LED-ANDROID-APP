package com.esp32hub.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.esp32hub.app.data.AppSettings
import com.esp32hub.app.data.DeviceRepository
import com.esp32hub.app.model.DeviceRuntimeState
import com.esp32hub.app.model.DiscoveredHost
import com.esp32hub.app.model.EndpointPreset
import com.esp32hub.app.model.Esp32Device
import com.esp32hub.app.network.Esp32Client
import com.esp32hub.app.network.MdnsDiscovery
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab { DEVICES, SCANNER, FIRMWARE, SETTINGS }

data class MainUiState(
    val devices: List<Esp32Device> = emptyList(),
    val runtime: Map<String, DeviceRuntimeState> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    val activeTab: MainTab = MainTab.DEVICES,
    val searchQuery: String = "",
    val activeFilter: String = "all",
    val isRefreshingAll: Boolean = false,
    val scanningIp: Boolean = false,
    val scanProgressText: String = "",
    val mdnsActive: Boolean = false,
    val discoveredHosts: List<DiscoveredHost> = emptyList(),
    val configTarget: Esp32Device? = null,
    val editingDevice: Esp32Device? = null,
    val showEditor: Boolean = false,
    val statusMessage: String? = null
)

class Esp32ViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository(application)
    private val mdnsDiscovery = MdnsDiscovery(application)

    private val _uiState = MutableStateFlow(
        MainUiState(
            devices = repository.loadDevices(),
            settings = repository.loadSettings()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null
    private var ipScanJob: Job? = null
    private var mdnsJob: Job? = null

    init {
        refreshAll()
        restartPolling()
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == MainTab.DEVICES) {
            refreshAll()
        }
    }

    fun updateSearch(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectFilter(filter: String) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun openConfig(device: Esp32Device) {
        _uiState.update { it.copy(configTarget = device) }
    }

    fun closeConfig() {
        val closedDevice = _uiState.value.configTarget
        _uiState.update { it.copy(configTarget = null) }
        if (closedDevice != null) {
            refreshDevice(closedDevice)
        } else {
            refreshAll()
        }
    }

    fun openNewDeviceEditor() {
        _uiState.update { it.copy(editingDevice = null, showEditor = true) }
    }

    fun openEditDeviceEditor(device: Esp32Device) {
        _uiState.update { it.copy(editingDevice = device, showEditor = true) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(showEditor = false, editingDevice = null) }
    }

    fun saveDevice(device: Esp32Device) {
        _uiState.update { state ->
            val exists = state.devices.any { it.id == device.id }
            val updated = if (exists) {
                state.devices.map { if (it.id == device.id) device else it }
            } else {
                state.devices + device
            }
            repository.saveDevices(updated)
            state.copy(
                devices = updated,
                showEditor = false,
                editingDevice = null,
                statusMessage = if (exists) "Dispositivo actualizado" else "Dispositivo añadido"
            )
        }
        refreshDevice(device)
    }

    fun deleteDevice(deviceId: String) {
        _uiState.update { state ->
            val updated = state.devices.filterNot { it.id == deviceId }
            repository.saveDevices(updated)
            state.copy(
                devices = updated,
                runtime = state.runtime - deviceId,
                showEditor = false,
                editingDevice = null,
                statusMessage = "Dispositivo eliminado"
            )
        }
    }

    fun refreshAll() {
        val current = _uiState.value.devices
        if (current.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingAll = true) }
            current.forEach { dev ->
                launch { refreshDevice(dev) }
            }
            delay(350)
            _uiState.update { it.copy(isRefreshingAll = false) }
        }
    }

    fun refreshDevice(device: Esp32Device) {
        viewModelScope.launch {
            _uiState.update { state ->
                val prev = state.runtime[device.id] ?: DeviceRuntimeState()
                state.copy(runtime = state.runtime + (device.id to prev.copy(checking = true)))
            }

            val res = Esp32Client.fetchStatus(device, _uiState.value.settings.timeoutMs)
            _uiState.update { state ->
                val prev = state.runtime[device.id] ?: DeviceRuntimeState()
                val nextRt = res.fold(
                    onSuccess = { parsed ->
                        DeviceRuntimeState(
                            online = true,
                            power = parsed.power,
                            checking = false,
                            rssi = parsed.rssi,
                            temperature = parsed.temperature,
                            uptimeSec = parsed.uptimeSec,
                            brightness = parsed.brightness,
                            effectLabel = parsed.effectLabel,
                            paletteLabel = parsed.paletteLabel,
                            primaryColors = parsed.primaryColors,
                            reactiveToAudio = parsed.reactiveToAudio,
                            lastUpdatedMs = System.currentTimeMillis(),
                            note = ""
                        )
                    },
                    onFailure = { err ->
                        DeviceRuntimeState(
                            online = false,
                            power = null,
                            checking = false,
                            lastUpdatedMs = prev.lastUpdatedMs,
                            note = err.message ?: "Sin conexión en red local"
                        )
                    }
                )
                state.copy(runtime = state.runtime + (device.id to nextRt))
            }
        }
    }

    fun togglePower(device: Esp32Device, targetOn: Boolean) {
        viewModelScope.launch {
            _uiState.update { state ->
                val prev = state.runtime[device.id] ?: DeviceRuntimeState()
                state.copy(runtime = state.runtime + (device.id to prev.copy(busy = true)))
            }

            val res = Esp32Client.setPower(device, targetOn, _uiState.value.settings.timeoutMs)
            _uiState.update { state ->
                val prev = state.runtime[device.id] ?: DeviceRuntimeState()
                res.fold(
                    onSuccess = { parsed ->
                        state.copy(
                            runtime = state.runtime + (device.id to prev.copy(
                                online = true,
                                power = parsed.power ?: targetOn,
                                rssi = parsed.rssi ?: prev.rssi,
                                temperature = parsed.temperature ?: prev.temperature,
                                uptimeSec = parsed.uptimeSec ?: prev.uptimeSec,
                                brightness = parsed.brightness ?: prev.brightness,
                                effectLabel = parsed.effectLabel ?: prev.effectLabel,
                                paletteLabel = parsed.paletteLabel ?: prev.paletteLabel,
                                primaryColors = parsed.primaryColors.ifEmpty { prev.primaryColors },
                                reactiveToAudio = parsed.reactiveToAudio ?: prev.reactiveToAudio,
                                busy = false,
                                lastUpdatedMs = System.currentTimeMillis(),
                                note = ""
                            )),
                            statusMessage = "${device.name}: ${if (targetOn) "Encendido" else "Apagado"}"
                        )
                    },
                    onFailure = { err ->
                        state.copy(
                            runtime = state.runtime + (device.id to prev.copy(busy = false)),
                            statusMessage = "Error en ${device.name}: ${err.message}"
                        )
                    }
                )
            }
        }
    }

    fun toggleAllVisible(turnOn: Boolean, visibleDevices: List<Esp32Device>) {
        visibleDevices.forEach { togglePower(it, turnOn) }
    }

    fun startMdnsDiscovery() {
        mdnsJob?.cancel()
        _uiState.update { it.copy(mdnsActive = true) }
        mdnsJob = viewModelScope.launch {
            runCatching {
                mdnsDiscovery.discoverHttpServices().collect { host ->
                    _uiState.update { state ->
                        val dedup = (state.discoveredHosts + host).distinctBy { it.addressWithPort }
                        state.copy(discoveredHosts = dedup)
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        mdnsActive = false,
                        statusMessage = "mDNS detenido: ${err.message}"
                    )
                }
            }
        }
    }

    fun stopMdnsDiscovery() {
        mdnsJob?.cancel()
        mdnsJob = null
        _uiState.update { it.copy(mdnsActive = false) }
    }

    fun startIpScan(subnet: String, startIp: Int, endIp: Int, port: Int, path: String) {
        ipScanJob?.cancel()
        _uiState.update {
            it.copy(
                scanningIp = true,
                scanProgressText = "Escaneando $subnet.$startIp-$endIp..."
            )
        }
        ipScanJob = viewModelScope.launch {
            try {
                Esp32Client.scanSubnet(
                    subnetPrefix = subnet,
                    startIp = startIp,
                    endIp = endIp,
                    port = port,
                    probePath = path,
                    timeoutMs = 1500,
                    onProgress = { checked, total ->
                        _uiState.update {
                            it.copy(scanProgressText = "$checked / $total IPs comprobadas")
                        }
                    },
                    onFound = { found ->
                        _uiState.update { state ->
                            val dedup = (state.discoveredHosts + found).distinctBy { it.addressWithPort }
                            state.copy(discoveredHosts = dedup)
                        }
                    }
                )
            } finally {
                _uiState.update { it.copy(scanningIp = false) }
            }
        }
    }

    fun stopIpScan() {
        ipScanJob?.cancel()
        ipScanJob = null
        _uiState.update { it.copy(scanningIp = false) }
    }

    fun addDiscoveredHost(host: DiscoveredHost) {
        val newDev = Esp32Device(
            id = "esp32-${System.currentTimeMillis()}",
            name = host.name,
            room = "Red Local",
            host = host.addressWithPort,
            preset = EndpointPreset.V1_STATE
        )
        saveDevice(newDev)
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val next = transform(_uiState.value.settings)
        repository.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
        restartPolling()
        refreshAll()
    }

    fun exportDevicesJson(): String = DeviceRepository.encodeDevicesJson(_uiState.value.devices)

    fun importDevicesJson(json: String) {
        runCatching { DeviceRepository.decodeDevicesJson(json) }
            .onSuccess { imported ->
                repository.saveDevices(imported)
                _uiState.update {
                    it.copy(
                        devices = imported,
                        statusMessage = "Importados ${imported.size} dispositivos"
                    )
                }
                refreshAll()
            }
            .onFailure { err ->
                _uiState.update { it.copy(statusMessage = "JSON inválido: ${err.message}") }
            }
    }

    private fun restartPolling() {
        pollJob?.cancel()
        val interval = _uiState.value.settings.pollIntervalMs
        if (interval <= 0L) return
        pollJob = viewModelScope.launch {
            while (true) {
                delay(interval)
                refreshAll()
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopMdnsDiscovery()
        stopIpScan()
    }
}
