package com.androidtvapp.hub

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.androidtvapp.hub.remote.NetworkUtils
import com.androidtvapp.hub.remote.QrCodeGenerator
import com.androidtvapp.hub.remote.RemoteAccessibilityService
import com.androidtvapp.hub.remote.RemoteCommandBus
import com.androidtvapp.hub.remote.RemoteControlService
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var qrImageView: ImageView
    private lateinit var urlTextView: TextView
    private lateinit var mdnsTextView: TextView
    private lateinit var statusTextView: TextView
    private lateinit var clientsTextView: TextView
    private lateinit var lastCommandTextView: TextView
    private lateinit var a11yStatusTextView: TextView
    private lateinit var toggleServerButton: Button

    private var serverRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildTvLayout())

        startRemoteService()
        observeRemoteState()
    }

    override fun onResume() {
        super.onResume()
        updateAccessibilityStatus()
    }

    private fun startRemoteService() {
        val intent = Intent(this, RemoteControlService::class.java).apply {
            action = RemoteControlService.ACTION_START
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopRemoteService() {
        val intent = Intent(this, RemoteControlService::class.java).apply {
            action = RemoteControlService.ACTION_STOP
        }
        startService(intent)
    }

    private fun observeRemoteState() {
        lifecycleScope.launch {
            RemoteCommandBus.state.collectLatest { state ->
                serverRunning = state.isRunning
                val ip = NetworkUtils.getLocalIpv4Address()
                val fallbackUrl = if (!ip.isNullOrBlank()) {
                    "http://$ip:${RemoteControlService.PORT}"
                } else {
                    "Menunggu Wi-Fi / LAN..."
                }
                val displayUrl = state.url.ifBlank { fallbackUrl }

                urlTextView.text = displayUrl
                mdnsTextView.text = if (state.mdnsName.isNotBlank()) {
                    "Atau buka: http://${state.mdnsName}"
                } else {
                    "Auto-discovery mDNS menunggu Wi-Fi..."
                }
                statusTextView.text = when {
                    !state.isRunning -> "● Server Remote NONAKTIF"
                    state.wifiConnected -> "● Terhubung Wi-Fi • Server AKTIF"
                    else -> "● Server AKTIF • Menunggu Wi-Fi"
                }
                statusTextView.setTextColor(
                    when {
                        !state.isRunning -> Color.parseColor("#F87171")
                        state.wifiConnected -> Color.parseColor("#34D399")
                        else -> Color.parseColor("#FBBF24")
                    }
                )
                clientsTextView.text = "HP terhubung: ${state.connectedClients}"
                lastCommandTextView.text = "Perintah terakhir:\n${state.lastCommand}"
                toggleServerButton.text = if (state.isRunning) "Hentikan Server" else "Jalankan Server"

                if (displayUrl.startsWith("http://")) {
                    val qrBitmap = QrCodeGenerator.generate(displayUrl, 360)
                    if (qrBitmap != null) {
                        qrImageView.setImageBitmap(qrBitmap)
                    }
                }
            }
        }
    }

    private fun updateAccessibilityStatus() {
        val enabled = RemoteAccessibilityService.isEnabled()
        a11yStatusTextView.text = if (enabled) {
            "Aksesibilitas (Back/Home global): AKTIF"
        } else {
            "Aksesibilitas (Back/Home global): BELUM AKTIF"
        }
        a11yStatusTextView.setTextColor(
            if (enabled) Color.parseColor("#34D399") else Color.parseColor("#FBBF24")
        )
    }

    private fun buildTvLayout(): LinearLayout {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(56, 44, 56, 44)
        }

        // Panel Kiri: QR Code
        val leftCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = cardBackground("#151E32")
            setPadding(36, 32, 36, 32)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.42f).apply {
                marginEnd = 36
            }
        }

        val qrTitle = TextView(this).apply {
            text = "Scan dari HP"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, 16)
        }

        qrImageView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(300, 300)
            setBackgroundColor(Color.WHITE)
            setPadding(12, 12, 12, 12)
        }

        urlTextView = TextView(this).apply {
            text = "http://IP_STB:${RemoteControlService.PORT}"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#60A5FA"))
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 4)
        }

        mdnsTextView = TextView(this).apply {
            text = "Atau buka: http://androidtvapp-stb.local:${RemoteControlService.PORT}"
            textSize = 13f
            setTextColor(Color.parseColor("#34D399"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 10)
        }

        val qrHint = TextView(this).apply {
            text = "Otomatis aktif saat STB menyala.\nPastikan HP & STB di Wi-Fi yang sama."
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
        }

        leftCard.addView(qrTitle)
        leftCard.addView(qrImageView)
        leftCard.addView(urlTextView)
        leftCard.addView(mdnsTextView)
        leftCard.addView(qrHint)

        // Panel Kanan: Status & Tombol
        val rightPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.58f)
        }

        val appTitle = TextView(this).apply {
            text = "AndroidTVapp Hub"
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }

        val targetSubtitle = TextView(this).apply {
            text = "Web Remote Server • ZTE B860H V5.0 (Android TV 12)"
            textSize = 15f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 4, 0, 24)
        }

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBackground("#151E32")
            setPadding(28, 24, 28, 24)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 24
            }
        }

        statusTextView = TextView(this).apply {
            text = "● Memulai server..."
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#34D399"))
        }

        clientsTextView = TextView(this).apply {
            text = "HP terhubung: 0"
            textSize = 15f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 10, 0, 10)
        }

        a11yStatusTextView = TextView(this).apply {
            text = "Aksesibilitas (Back/Home global): BELUM AKTIF"
            textSize = 14f
            setTextColor(Color.parseColor("#FBBF24"))
            setPadding(0, 0, 0, 14)
        }

        lastCommandTextView = TextView(this).apply {
            text = "Perintah terakhir:\nBelum ada perintah"
            textSize = 15f
            setTextColor(Color.parseColor("#CBD5E1"))
        }

        statusCard.addView(statusTextView)
        statusCard.addView(clientsTextView)
        statusCard.addView(a11yStatusTextView)
        statusCard.addView(lastCommandTextView)

        val buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        toggleServerButton = Button(this).apply {
            text = "Hentikan Server"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = cardBackground("#2563EB")
            setPadding(28, 18, 28, 18)
            setOnClickListener {
                if (serverRunning) stopRemoteService() else startRemoteService()
            }
        }

        val a11yButton = Button(this).apply {
            text = "Pengaturan Aksesibilitas"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = cardBackground("#334155")
            setPadding(28, 18, 28, 18)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = 18
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        buttonsRow.addView(toggleServerButton)
        buttonsRow.addView(a11yButton)

        rightPanel.addView(appTitle)
        rightPanel.addView(targetSubtitle)
        rightPanel.addView(statusCard)
        rightPanel.addView(buttonsRow)

        root.addView(leftCard)
        root.addView(rightPanel)
        return root
    }

    private fun cardBackground(hexColor: String): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(hexColor))
            cornerRadius = 20f
        }
    }
}
