package com.esp32hub.app.model

enum class EndpointPreset(val label: String) {
    V1_STATE("DuxmanLedNext (GET/PATCH /api/v1/state)"),
    REST_JSON("REST JSON (/api/status + /api/power)"),
    SIMPLE_GET("Rutas simples GET (/status, /on, /off)"),
    QUERY_GET("Parámetro query (/status, /relay?state=1|0)"),
    CUSTOM("Personalizado")
}

enum class DeviceType(val label: String) {
    CHIP("ESP32 Genérico"),
    LIGHT("Iluminación"),
    PLUG("Enchufe / Relé"),
    FAN("Ventilador / Clima"),
    WATER("Riego / Bomba"),
    SENSOR("Sensor / Estación")
}

data class Esp32Device(
    val id: String,
    val name: String,
    val room: String = "",
    val host: String,
    val type: DeviceType = DeviceType.LIGHT,
    val configPath: String = "/",
    val preset: EndpointPreset = EndpointPreset.V1_STATE,
    val statusPath: String = "/api/v1/state",
    val powerMethod: String = "PATCH",
    val onPath: String = "/api/v1/state",
    val offPath: String = "/api/v1/state",
    val onBody: String = """{"power":true}""",
    val offBody: String = """{"power":false}"""
) {
    fun normalizedHost(): String =
        host.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trimEnd('/')

    fun buildUrl(path: String): String {
        val cleanPath = path.trim().let {
            when {
                it.isEmpty() -> "/"
                it.startsWith("/") -> it
                else -> "/$it"
            }
        }
        return "http://${normalizedHost()}$cleanPath"
    }

    fun configUrl(): String = buildUrl(configPath)
}

data class DeviceRuntimeState(
    val online: Boolean? = null,
    val power: Boolean? = null,
    val checking: Boolean = false,
    val busy: Boolean = false,
    val rssi: Int? = null,
    val temperature: Double? = null,
    val uptimeSec: Long? = null,
    val brightness: Int? = null,
    val effectLabel: String? = null,
    val paletteLabel: String? = null,
    val primaryColors: List<String> = emptyList(),
    val reactiveToAudio: Boolean? = null,
    val lastUpdatedMs: Long? = null,
    val note: String = ""
)

data class ParsedStatus(
    val power: Boolean? = null,
    val rssi: Int? = null,
    val temperature: Double? = null,
    val uptimeSec: Long? = null,
    val deviceName: String? = null,
    val brightness: Int? = null,
    val effectLabel: String? = null,
    val paletteLabel: String? = null,
    val primaryColors: List<String> = emptyList(),
    val reactiveToAudio: Boolean? = null
)

data class DiscoveredHost(
    val name: String,
    val host: String,
    val port: Int = 80,
    val source: String,
    val power: Boolean? = null
) {
    val addressWithPort: String
        get() = if (port == 80) host else "$host:$port"
}
