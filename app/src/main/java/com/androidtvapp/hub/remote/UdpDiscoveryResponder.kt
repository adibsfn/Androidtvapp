package com.androidtvapp.hub.remote

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress

/**
 * Menjawab siaran UDP discovery dari HP di jaringan Wi-Fi yang sama
 * agar aplikasi pendamping HP bisa menemukan IP STB secara otomatis tanpa input manual.
 */
class UdpDiscoveryResponder(
    private val httpPort: Int,
    private val discoveryPort: Int = DISCOVERY_PORT
) {
    private var socket: DatagramSocket? = null
    private var job: Job? = null

    fun start(scope: CoroutineScope) {
        if (job?.isActive == true) return

        job = scope.launch(Dispatchers.IO) {
            try {
                val udpSocket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(discoveryPort))
                }
                socket = udpSocket

                val buffer = ByteArray(1024)
                while (isActive && !udpSocket.isClosed) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    udpSocket.receive(packet)

                    val message = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                    if (message == DISCOVER_REQUEST) {
                        val ip = NetworkUtils.getLocalIpv4Address().orEmpty()
                        val responseJson = JSONObject()
                            .put("type", DISCOVER_RESPONSE)
                            .put("device", Build.MODEL ?: "Android TV")
                            .put("ip", ip)
                            .put("port", httpPort)
                            .put("url", if (ip.isNotBlank()) "http://$ip:$httpPort" else "")
                            .toString()

                        val responseBytes = responseJson.toByteArray(Charsets.UTF_8)
                        val reply = DatagramPacket(
                            responseBytes,
                            responseBytes.size,
                            packet.address,
                            packet.port
                        )
                        udpSocket.send(reply)
                    }
                }
            } catch (_: Exception) {
                // Socket ditutup saat service dihentikan
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        try {
            socket?.close()
        } catch (_: Exception) {
            // No-op
        }
        socket = null
    }

    companion object {
        const val DISCOVERY_PORT = 8888
        const val DISCOVER_REQUEST = "ANDROIDTVAPP_DISCOVER"
        const val DISCOVER_RESPONSE = "ANDROIDTVAPP_HERE"
    }
}
