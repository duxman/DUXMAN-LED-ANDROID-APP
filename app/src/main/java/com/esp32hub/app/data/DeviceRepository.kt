package com.esp32hub.app.data

import android.content.Context
import com.esp32hub.app.model.DeviceType
import com.esp32hub.app.model.EndpointPreset
import com.esp32hub.app.model.Esp32Device
import org.json.JSONArray
import org.json.JSONObject

data class AppSettings(
    val pollIntervalMs: Long = 15_000L,
    val timeoutMs: Int = 3_500
)

class DeviceRepository(context: Context) {
    private val prefs = context.getSharedPreferences("esp32_hub_prefs", Context.MODE_PRIVATE)

    fun loadDevices(): List<Esp32Device> {
        val raw = prefs.getString(KEY_DEVICES, null)
        if (raw != null) {
            return runCatching { decodeDevicesJson(raw) }.getOrElse { emptyList() }
        }

        val legacyRaw = prefs.getString(LEGACY_KEY_V3, null)
            ?: prefs.getString(LEGACY_KEY_V2, null)
            ?: prefs.getString(LEGACY_KEY_V1, null)

        val migrated = if (legacyRaw != null) {
            runCatching { decodeDevicesJson(legacyRaw) }
                .getOrDefault(emptyList())
                .map { dev ->
                    if (dev.statusPath == "/api/va/state" || dev.onPath == "/api/va/state") {
                        dev.copy(
                            preset = EndpointPreset.V1_STATE,
                            statusPath = "/api/v1/state",
                            onPath = "/api/v1/state",
                            offPath = "/api/v1/state"
                        )
                    } else {
                        dev
                    }
                }
        } else {
            emptyList()
        }
        saveDevices(migrated)
        return migrated
    }

    fun saveDevices(devices: List<Esp32Device>) {
        prefs.edit().putString(KEY_DEVICES, encodeDevicesJson(devices)).apply()
    }

    fun loadSettings(): AppSettings {
        return AppSettings(
            pollIntervalMs = prefs.getLong(KEY_POLL_MS, 15_000L),
            timeoutMs = prefs.getInt(KEY_TIMEOUT_MS, 3_500)
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putLong(KEY_POLL_MS, settings.pollIntervalMs)
            .putInt(KEY_TIMEOUT_MS, settings.timeoutMs)
            .apply()
    }

    companion object {
        private const val LEGACY_KEY_V1 = "devices_json_v1"
        private const val LEGACY_KEY_V2 = "devices_json_v2"
        private const val LEGACY_KEY_V3 = "devices_json_v3"
        private const val KEY_DEVICES = "devices_json_v4"
        private const val KEY_POLL_MS = "poll_ms"
        private const val KEY_TIMEOUT_MS = "timeout_ms"

        fun encodeDevicesJson(devices: List<Esp32Device>): String {
            val arr = JSONArray()
            devices.forEach { d ->
                arr.put(JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("room", d.room)
                    put("host", d.host)
                    put("type", d.type.name)
                    put("configPath", d.configPath)
                    put("preset", d.preset.name)
                    put("statusPath", d.statusPath)
                    put("powerMethod", d.powerMethod)
                    put("onPath", d.onPath)
                    put("offPath", d.offPath)
                    put("onBody", d.onBody)
                    put("offBody", d.offBody)
                })
            }
            return arr.toString(2)
        }

        fun decodeDevicesJson(json: String): List<Esp32Device> {
            val arr = JSONArray(json)
            val result = mutableListOf<Esp32Device>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.optBoolean("isDemo", false)) continue
                val rawPreset = obj.optString("preset", "V1_STATE")
                val normalizedPreset = if (rawPreset == "VA_STATE") "V1_STATE" else rawPreset
                result.add(
                    Esp32Device(
                        id = obj.optString("id", "esp32-$i"),
                        name = obj.optString("name", "ESP32"),
                        room = obj.optString("room", ""),
                        host = obj.optString("host", ""),
                        type = runCatching { DeviceType.valueOf(obj.optString("type", "LIGHT")) }
                            .getOrDefault(DeviceType.LIGHT),
                        configPath = obj.optString("configPath", "/"),
                        preset = runCatching { EndpointPreset.valueOf(normalizedPreset) }
                            .getOrDefault(EndpointPreset.V1_STATE),
                        statusPath = obj.optString("statusPath", "/api/v1/state"),
                        powerMethod = obj.optString("powerMethod", "PATCH"),
                        onPath = obj.optString("onPath", "/api/v1/state"),
                        offPath = obj.optString("offPath", "/api/v1/state"),
                        onBody = obj.optString("onBody", """{"power":true}"""),
                        offBody = obj.optString("offBody", """{"power":false}""")
                    )
                )
            }
            return result
        }
    }
}
