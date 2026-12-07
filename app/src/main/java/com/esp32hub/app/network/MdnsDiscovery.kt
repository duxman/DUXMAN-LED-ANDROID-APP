package com.esp32hub.app.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.esp32hub.app.model.DiscoveredHost
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MdnsDiscovery(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    /**
     * Descubre servicios HTTP locales (_http._tcp.) publicados mediante mDNS (p.ej. MDNS.addService("http", "tcp", 80) en ESP32).
     */
    fun discoverHttpServices(): Flow<DiscoveredHost> = callbackFlow {
        val multicastLock = wifiManager.createMulticastLock("esp32_hub_mdns").apply {
            setReferenceCounted(true)
            acquire()
        }

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                close(IllegalStateException("Error iniciando mDNS: $errorCode"))
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val hostAddress = info.host?.hostAddress ?: return
                        trySend(
                            DiscoveredHost(
                                name = info.serviceName ?: "ESP32 mDNS",
                                host = hostAddress,
                                port = info.port.takeIf { it > 0 } ?: 80,
                                source = "mDNS (_http._tcp)"
                            )
                        )
                    }
                })
            }
        }

        nsdManager.discoverServices("_http._tcp.", NsdManager.PROTOCOL_DNS_SD, discoveryListener)

        awaitClose {
            runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
            if (multicastLock.isHeld) {
                runCatching { multicastLock.release() }
            }
        }
    }
}
