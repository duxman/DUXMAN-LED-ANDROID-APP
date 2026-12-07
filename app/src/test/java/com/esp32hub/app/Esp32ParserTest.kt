package com.esp32hub.app

import com.esp32hub.app.data.DeviceRepository
import com.esp32hub.app.model.EndpointPreset
import com.esp32hub.app.model.Esp32Device
import com.esp32hub.app.network.Esp32Client
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class Esp32ParserTest {

    @Test
    fun parsesDuxmanLedNextV1StatePayload() {
        val sampleJson = """
            {
              "power": true,
              "brightness": 150,
              "effectId": 14,
              "effect": "random_color_pop",
              "effectLabel": "Random color pop",
              "paletteId": 7,
              "palette": "golden_hour",
              "paletteLabel": "Golden Hour",
              "reactiveToAudio": false,
              "primaryColors": ["#FF7F11", "#FFB627", "#FFE17D"],
              "backgroundColor": "#000000"
            }
        """.trimIndent()

        val parsed = Esp32Client.parseStatusPayload(sampleJson)
        assertEquals(true, parsed.power)
        assertEquals(150, parsed.brightness)
        assertEquals("Random color pop", parsed.effectLabel)
        assertEquals("Golden Hour", parsed.paletteLabel)
        assertEquals(false, parsed.reactiveToAudio)
        assertEquals(listOf("#FF7F11", "#FFB627", "#FFE17D"), parsed.primaryColors)
    }

    @Test
    fun parsesPlainTextStates() {
        assertTrue(Esp32Client.parseStatusPayload("ON").power == true)
        assertFalse(Esp32Client.parseStatusPayload("off").power == true)
        assertTrue(Esp32Client.parseStatusPayload("1").power == true)
        assertNull(Esp32Client.parseStatusPayload("unknown").power)
    }

    @Test
    fun normalizesDeviceHostAndUrlsAndUsesV1StateDefaults() {
        val dev = Esp32Device(
            id = "1",
            name = "Test",
            host = "http://192.168.1.50/",
            configPath = "config"
        )
        assertEquals("192.168.1.50", dev.normalizedHost())
        assertEquals("http://192.168.1.50/config", dev.configUrl())
        assertEquals(EndpointPreset.V1_STATE, dev.preset)
        assertEquals("/api/v1/state", dev.statusPath)
        assertEquals("PATCH", dev.powerMethod)
        assertEquals("/api/v1/state", dev.onPath)
        assertEquals("/api/v1/state", dev.offPath)
        assertEquals("""{"power":true}""", dev.onBody)
        assertEquals("""{"power":false}""", dev.offBody)
        assertEquals("http://192.168.1.50/api/v1/state", dev.buildUrl(dev.statusPath))
    }

    @Test
    fun sendsGetAndPatchV1StateRequests() = runBlocking {
        var currentPower = false
        val recordedRequests = mutableListOf<String>()
        val recordedBodies = mutableListOf<String>()

        val serverSocket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            while (!serverSocket.isClosed) {
                val client = runCatching { serverSocket.accept() }.getOrNull() ?: break
                client.use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val requestLine = reader.readLine() ?: return@use
                    recordedRequests.add(requestLine)
                    var contentLength = 0
                    while (true) {
                        val header = reader.readLine() ?: break
                        if (header.isEmpty()) break
                        if (header.lowercase().startsWith("content-length:")) {
                            contentLength = header.substringAfter(":").trim().toIntOrNull() ?: 0
                        }
                    }
                    if (contentLength > 0) {
                        val chars = CharArray(contentLength)
                        var read = 0
                        while (read < contentLength) {
                            val n = reader.read(chars, read, contentLength - read)
                            if (n <= 0) break
                            read += n
                        }
                        val body = String(chars, 0, read)
                        recordedBodies.add(body)
                        if (body.contains("true")) currentPower = true
                        if (body.contains("false")) currentPower = false
                    }
                    val json = """{"power":$currentPower,"brightness":150,"effectLabel":"Random color pop","paletteLabel":"Golden Hour"}"""
                    val response = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: application/json\r\n")
                        append("Content-Length: ${json.toByteArray(Charsets.UTF_8).size}\r\n")
                        append("Connection: close\r\n\r\n")
                        append(json)
                    }
                    socket.getOutputStream().write(response.toByteArray(Charsets.UTF_8))
                    socket.getOutputStream().flush()
                }
            }
        }

        try {
            val dev = Esp32Device(
                id = "t1",
                name = "LedNext",
                host = "127.0.0.1:${serverSocket.localPort}"
            )

            val initial = Esp32Client.fetchStatus(dev, 2000).getOrThrow()
            assertEquals(false, initial.power)
            assertEquals(150, initial.brightness)
            assertEquals("Random color pop", initial.effectLabel)
            assertEquals("Golden Hour", initial.paletteLabel)

            val turnedOn = Esp32Client.setPower(dev, true, 2000).getOrThrow()
            assertEquals(true, turnedOn.power)

            val turnedOff = Esp32Client.setPower(dev, false, 2000).getOrThrow()
            assertEquals(false, turnedOff.power)

            assertEquals(
                listOf(
                    "GET /api/v1/state HTTP/1.1",
                    "PATCH /api/v1/state HTTP/1.1",
                    "PATCH /api/v1/state HTTP/1.1"
                ),
                recordedRequests
            )
            assertEquals(listOf("""{"power":true}""", """{"power":false}"""), recordedBodies)
        } finally {
            serverSocket.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun ignoresLegacyDemoDevicesWhenDecodingJson() {
        val legacyJson = """
            [
              {"id":"demo-1","name":"Demo","host":"192.168.1.41","isDemo":true},
              {"id":"real-1","name":"Led Salón","host":"192.168.1.99","isDemo":false}
            ]
        """.trimIndent()
        val decoded = DeviceRepository.decodeDevicesJson(legacyJson)
        assertEquals(1, decoded.size)
        assertEquals("real-1", decoded.first().id)
        assertEquals("/api/v1/state", decoded.first().statusPath)
    }
}
