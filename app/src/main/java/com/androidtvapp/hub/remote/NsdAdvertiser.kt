package com.androidtvapp.hub.remote

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo

/**
 * Mendaftarkan STB ke jaringan Wi-Fi lokal menggunakan mDNS / NSD (_http._tcp.)
 * sehingga perangkat di Wi-Fi yang sama bisa menemukan STB secara otomatis.
 */
class NsdAdvertiser(private val context: Context) {

    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var isRegistered = false

    fun register(port: Int, serviceName: String = SERVICE_NAME) {
        if (isRegistered) return

        val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        nsdManager = manager

        val serviceInfo = NsdServiceInfo().apply {
            this.serviceName = serviceName
            this.serviceType = SERVICE_TYPE
            this.port = port
        }

        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                isRegistered = true
                RemoteCommandBus.updateState {
                    it.copy(
                        mdnsName = "${info.serviceName}.local:$port",
                        lastCommand = "Terdaftar di Wi-Fi sebagai ${info.serviceName}.local"
                    )
                }
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                isRegistered = false
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                isRegistered = false
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                isRegistered = false
            }
        }

        registrationListener = listener
        try {
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Exception) {
            isRegistered = false
        }
    }

    fun unregister() {
        val listener = registrationListener ?: return
        try {
            nsdManager?.unregisterService(listener)
        } catch (_: Exception) {
            // Abaikan jika sudah tidak terdaftar
        } finally {
            registrationListener = null
            isRegistered = false
        }
    }

    companion object {
        const val SERVICE_NAME = "androidtvapp-stb"
        const val SERVICE_TYPE = "_http._tcp."
    }
}
