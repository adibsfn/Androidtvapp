package com.androidtvapp.hub.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.KeyEvent
import com.androidtvapp.hub.MainActivity
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

class RemoteControlService : Service() {

    private var server: ApplicationEngine? = null
    private val connectedClients = AtomicInteger(0)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var nsdAdvertiser: NsdAdvertiser
    private lateinit var udpResponder: UdpDiscoveryResponder
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        nsdAdvertiser = NsdAdvertiser(applicationContext)
        udpResponder = UdpDiscoveryResponder(httpPort = PORT)
        registerNetworkMonitor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopServer()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification("Menunggu koneksi Wi-Fi / LAN..."))
        startServer()
        return START_STICKY
    }

    private fun startServer() {
        if (server != null) {
            refreshNetworkInfo()
            return
        }

        server = embeddedServer(CIO, port = PORT, host = "0.0.0.0") {
            install(WebSockets)

            routing {
                get("/") {
                    try {
                        val html = assets.open("web-remote/index.html")
                            .bufferedReader()
                            .use { it.readText() }
                        call.respondText(html, ContentType.Text.Html)
                    } catch (e: Exception) {
                        call.respondText(
                            "Gagal memuat halaman remote: ${e.message}",
                            status = HttpStatusCode.InternalServerError
                        )
                    }
                }

                get("/manifest.json") {
                    try {
                        val manifest = assets.open("web-remote/manifest.json")
                            .bufferedReader()
                            .use { it.readText() }
                        call.respondText(manifest, ContentType.Application.Json)
                    } catch (e: Exception) {
                        call.respondText("{}", ContentType.Application.Json)
                    }
                }

                get("/api/apps") {
                    call.respondText(
                        TvAppLauncher.getInstalledAppsJson(applicationContext),
                        ContentType.Application.Json
                    )
                }

                get("/api/status") {
                    val ip = NetworkUtils.getLocalIpv4Address().orEmpty()
                    val statusJson = JSONObject()
                        .put("device", Build.MODEL ?: "Android TV")
                        .put("androidVersion", Build.VERSION.RELEASE ?: "12")
                        .put("ip", ip)
                        .put("port", PORT)
                        .put("mdnsName", "${NsdAdvertiser.SERVICE_NAME}.local:$PORT")
                        .put("accessibilityEnabled", RemoteAccessibilityService.isEnabled())
                        .put("clients", connectedClients.get())
                        .toString()
                    call.respondText(statusJson, ContentType.Application.Json)
                }

                webSocket("/ws") {
                    val count = connectedClients.incrementAndGet()
                    RemoteCommandBus.updateState { it.copy(connectedClients = count) }
                    send(
                        Frame.Text(
                            JSONObject()
                                .put("type", "connected")
                                .put("device", Build.MODEL ?: "Android TV")
                                .put("accessibilityEnabled", RemoteAccessibilityService.isEnabled())
                                .toString()
                        )
                    )

                    try {
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                val text = frame.readText()
                                if (text == "ping") {
                                    send(Frame.Text("pong"))
                                } else {
                                    val response = handleCommand(text)
                                    send(Frame.Text(response))
                                }
                            }
                        }
                    } finally {
                        val remaining = connectedClients.decrementAndGet().coerceAtLeast(0)
                        RemoteCommandBus.updateState { it.copy(connectedClients = remaining) }
                    }
                }
            }
        }.start(wait = false)

        nsdAdvertiser.register(PORT)
        udpResponder.start(serviceScope)
        refreshNetworkInfo()
    }

    private fun stopServer() {
        nsdAdvertiser.unregister()
        udpResponder.stop()
        server?.stop(gracePeriodMillis = 300, timeoutMillis = 1000)
        server = null
        connectedClients.set(0)
        RemoteCommandBus.updateState {
            it.copy(
                isRunning = false,
                connectedClients = 0,
                lastCommand = "Server dihentikan"
            )
        }
    }

    private fun registerNetworkMonitor() {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = manager

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshNetworkInfo()
                if (server != null) {
                    nsdAdvertiser.unregister()
                    nsdAdvertiser.register(PORT)
                }
            }

            override fun onLost(network: Network) {
                refreshNetworkInfo()
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                refreshNetworkInfo()
            }
        }

        networkCallback = callback
        try {
            manager.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            // Abaikan jika gagal mendaftar callback
        }
    }

    private fun unregisterNetworkMonitor() {
        val callback = networkCallback ?: return
        try {
            connectivityManager?.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
            // No-op
        } finally {
            networkCallback = null
        }
    }

    private fun refreshNetworkInfo() {
        val ip = NetworkUtils.getLocalIpv4Address()
        val connected = !ip.isNullOrBlank()
        val url = if (connected) "http://$ip:$PORT" else "Menunggu Wi-Fi / LAN..."
        val notificationText = if (connected) {
            "Aktif di $url (${NsdAdvertiser.SERVICE_NAME}.local)"
        } else {
            "Menunggu koneksi Wi-Fi / LAN..."
        }

        updateNotification(notificationText)
        RemoteCommandBus.updateState {
            it.copy(
                isRunning = server != null,
                wifiConnected = connected,
                url = url,
                mdnsName = if (connected) "${NsdAdvertiser.SERVICE_NAME}.local:$PORT" else "",
                lastCommand = if (connected && it.lastCommand == "Belum ada perintah") {
                    "Otomatis aktif di $url"
                } else {
                    it.lastCommand
                }
            )
        }
    }

    private fun handleCommand(raw: String): String {
        return try {
            val json = JSONObject(raw)
            val action = json.optString("action")
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

            when (action) {
                "launch_app" -> {
                    val pkg = json.optString("package")
                    val ok = pkg.isNotBlank() && TvAppLauncher.launchApp(applicationContext, pkg)
                    val msg = if (ok) "Membuka aplikasi: $pkg" else "Aplikasi tidak ditemukan: $pkg"
                    RemoteCommandBus.emitCommand(msg)
                    ack(ok, msg)
                }

                "volume_up" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    RemoteCommandBus.emitCommand("Volume +")
                    ack(true, "Volume dinaikkan")
                }

                "volume_down" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI
                    )
                    RemoteCommandBus.emitCommand("Volume -")
                    ack(true, "Volume diturunkan")
                }

                "volume_mute" -> {
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_TOGGLE_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    RemoteCommandBus.emitCommand("Mute / Unmute")
                    ack(true, "Mute diubah")
                }

                "media_play_pause" -> {
                    val now = SystemClock.uptimeMillis()
                    audioManager.dispatchMediaKeyEvent(
                        KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                    )
                    audioManager.dispatchMediaKeyEvent(
                        KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 0)
                    )
                    RemoteCommandBus.emitCommand("Media Play/Pause")
                    ack(true, "Play/Pause dikirim")
                }

                "key_event" -> {
                    val key = json.optString("key")
                    handleNavigationKey(key)
                }

                "open_hub" -> {
                    val hubIntent = Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(hubIntent)
                    RemoteCommandBus.emitCommand("Membuka AndroidTVapp Hub")
                    ack(true, "Hub dibuka")
                }

                "open_cctv" -> {
                    RemoteCommandBus.emitCommand("Permintaan: Buka CCTV ONVIF (Tahap 1)")
                    ack(true, "Modul CCTV ONVIF belum dipasang")
                }

                "open_player" -> {
                    RemoteCommandBus.emitCommand("Permintaan: Buka Video Player (Tahap 1)")
                    ack(true, "Modul Video Player belum dipasang")
                }

                else -> {
                    RemoteCommandBus.emitCommand("Perintah tidak dikenal: $action")
                    ack(false, "Perintah tidak dikenal: $action")
                }
            }
        } catch (e: Exception) {
            ack(false, "Format perintah tidak valid: ${e.message}")
        }
    }

    private fun handleNavigationKey(key: String): String {
        val accessibility = RemoteAccessibilityService.instance
        return when (key) {
            "back" -> {
                val ok = accessibility?.performBack() ?: false
                val msg = if (ok) "Tombol Back" else "Aktifkan Aksesibilitas di STB untuk tombol Back global"
                RemoteCommandBus.emitCommand(msg)
                ack(ok, msg)
            }

            "home" -> {
                val ok = accessibility?.performHome() ?: false
                val msg = if (ok) "Tombol Home" else "Aktifkan Aksesibilitas di STB untuk tombol Home global"
                RemoteCommandBus.emitCommand(msg)
                ack(ok, msg)
            }

            "recents" -> {
                val ok = accessibility?.performRecents() ?: false
                val msg = if (ok) "Tombol Recents" else "Aktifkan Aksesibilitas di STB untuk tombol Recents global"
                RemoteCommandBus.emitCommand(msg)
                ack(ok, msg)
            }

            else -> {
                val msg = "Tombol D-Pad: $key"
                RemoteCommandBus.emitCommand(msg)
                ack(true, msg)
            }
        }
    }

    private fun ack(ok: Boolean, message: String): String {
        return JSONObject()
            .put("type", "ack")
            .put("ok", ok)
            .put("message", message)
            .toString()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "STB Web Remote Server",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("AndroidTVapp Remote Aktif")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        unregisterNetworkMonitor()
        stopServer()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val PORT = 8080
        const val ACTION_START = "com.androidtvapp.hub.remote.START"
        const val ACTION_STOP = "com.androidtvapp.hub.remote.STOP"
        private const val CHANNEL_ID = "remote_control_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
