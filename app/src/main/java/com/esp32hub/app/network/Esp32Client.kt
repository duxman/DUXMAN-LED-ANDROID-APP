package com.esp32hub.app.network

import com.esp32hub.app.model.DiscoveredHost
import com.esp32hub.app.model.Esp32Device
import com.esp32hub.app.model.ParsedStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object Esp32Client {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val baseClient = OkHttpClient.Builder().build()

    suspend fun fetchStatus(device: Esp32Device, timeoutMs: Int): Result<ParsedStatus> =
        request(device.buildUrl(device.statusPath), "GET", null, timeoutMs)
            .map { parseStatusPayload(it) }

    suspend fun setPower(device: Esp32Device, turnOn: Boolean, timeoutMs: Int): Result<ParsedStatus> {
        val path = if (turnOn) device.onPath else device.offPath
        val body = if (turnOn) device.onBody else device.offBody
        val method = device.powerMethod.uppercase()
        return request(device.buildUrl(path), method, body.ifBlank { null }, timeoutMs)
            .map { parseStatusPayload(it) }
    }

    suspend fun scanSubnet(
        subnetPrefix: String,
        startIp: Int,
        endIp: Int,
        port: Int,
        probePath: String,
        timeoutMs: Int,
        onProgress: (checked: Int, total: Int) -> Unit,
        onFound: (DiscoveredHost) -> Unit
    ) = coroutineScope {
        val cleanSubnet = subnetPrefix.trim().trimEnd('.')
        val start = startIp.coerceIn(1, 254)
        val end = endIp.coerceIn(start, 254)
        val total = end - start + 1
        val semaphore = Semaphore(16)
        var completed = 0

        (start..end).map { octet ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val host = "$cleanSubnet.$octet"
                    val base = if (port == 80) host else "$host:$port"
                    val cleanPath = if (probePath.startsWith("/")) probePath else "/$probePath"
                    val res = request("http://$base$cleanPath", "GET", null, timeoutMs)
                    if (res.isSuccess) {
                        val parsed = parseStatusPayload(res.getOrDefault(""))
                        onFound(
                            DiscoveredHost(
                                name = parsed.deviceName ?: "ESP32 ($host)",
                                host = host,
                                port = port,
                                source = "Escáner IP",
                                power = parsed.power
                            )
                        )
                    }
                    synchronized(this@coroutineScope) {
                        completed++
                        onProgress(completed, total)
                    }
                }
            }
        }.awaitAll()
    }

    suspend fun request(
        urlString: String,
        method: String,
        body: String?,
        timeoutMs: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val client = baseClient.newBuilder()
                .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .writeTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .build()

            val normalizedMethod = method.trim().uppercase()
            val reqBody = if (normalizedMethod != "GET" && normalizedMethod != "HEAD") {
                (body ?: "").toRequestBody(jsonMediaType)
            } else {
                null
            }

            val req = Request.Builder()
                .url(urlString)
                .header("Accept", "application/json, text/plain, */*")
                .method(normalizedMethod, reqBody)
                .build()

            client.newCall(req).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}")
                }
                text
            }
        }
    }

    fun parseStatusPayload(raw: String): ParsedStatus {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ParsedStatus()

        if (trimmed.startsWith("{")) {
            val parsedJson = runCatching {
                val obj = JSONObject(trimmed)
                val rawPower: Any? = when {
                    obj.has("power") -> obj.get("power")
                    obj.has("state") -> obj.get("state")
                    obj.has("on") -> obj.get("on")
                    obj.has("relay") -> obj.get("relay")
                    obj.has("status") -> obj.get("status")
                    obj.has("led") -> obj.get("led")
                    else -> null
                }

                val power = parsePowerValue(rawPower)
                val rssi = if (obj.has("rssi") && !obj.isNull("rssi")) obj.optInt("rssi") else null
                val temp = when {
                    obj.has("temp") && !obj.isNull("temp") -> obj.optDouble("temp")
                    obj.has("temperature") && !obj.isNull("temperature") -> obj.optDouble("temperature")
                    else -> null
                }
                val uptime = if (obj.has("uptime") && !obj.isNull("uptime")) obj.optLong("uptime") else null
                val name = obj.optString("name").takeIf { it.isNotBlank() }
                val brightness = if (obj.has("brightness") && !obj.isNull("brightness")) obj.optInt("brightness") else null
                val effectLabel = obj.optString("effectLabel").takeIf { it.isNotBlank() }
                    ?: obj.optString("effect").takeIf { it.isNotBlank() }
                val paletteLabel = obj.optString("paletteLabel").takeIf { it.isNotBlank() }
                    ?: obj.optString("palette").takeIf { it.isNotBlank() }
                val reactiveToAudio = if (obj.has("reactiveToAudio") && !obj.isNull("reactiveToAudio")) {
                    obj.optBoolean("reactiveToAudio")
                } else {
                    null
                }
                val colors = buildList {
                    val arr = obj.optJSONArray("primaryColors")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val c = arr.optString(i).trim()
                            if (c.isNotEmpty()) add(c)
                        }
                    }
                }

                ParsedStatus(
                    power = power,
                    rssi = rssi,
                    temperature = temp,
                    uptimeSec = uptime,
                    deviceName = name,
                    brightness = brightness,
                    effectLabel = effectLabel,
                    paletteLabel = paletteLabel,
                    primaryColors = colors,
                    reactiveToAudio = reactiveToAudio
                )
            }
            if (parsedJson.isSuccess) return parsedJson.getOrThrow()
        }

        return ParsedStatus(power = parsePowerValue(trimmed))
    }

    private fun parsePowerValue(value: Any?): Boolean? = when (value) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> when (value.trim().lowercase()) {
            "1", "on", "true", "encendido", "high", "active" -> true
            "0", "off", "false", "apagado", "low", "inactive" -> false
            else -> null
        }
        else -> null
    }
}
