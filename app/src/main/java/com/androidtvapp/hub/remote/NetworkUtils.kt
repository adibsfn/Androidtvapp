package com.androidtvapp.hub.remote

import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {
    /**
     * Mengambil alamat IPv4 lokal STB (prioritas eth0 / wlan0) agar bisa diakses HP dalam satu Wi-Fi/LAN.
     */
    fun getLocalIpv4Address(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<String, String>>()

            for (networkInterface in interfaces) {
                if (!networkInterface.isUp || networkInterface.isLoopback) continue
                for (address in networkInterface.inetAddresses.toList()) {
                    if (address is Inet4Address && !address.isLoopbackAddress) {
                        val hostAddress = address.hostAddress ?: continue
                        candidates.add(networkInterface.name.lowercase() to hostAddress)
                    }
                }
            }

            candidates.firstOrNull { it.first.startsWith("eth") }?.second
                ?: candidates.firstOrNull { it.first.startsWith("wlan") }?.second
                ?: candidates.firstOrNull()?.second
        } catch (_: Exception) {
            null
        }
    }
}
