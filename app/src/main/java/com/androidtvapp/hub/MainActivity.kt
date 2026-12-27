package com.androidtvapp.hub

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val statusView = TextView(this).apply {
            text = "AndroidTVapp Hub\nTarget: ZTE B860H V5.0 (Android TV 12)\n\nModul siap dikembangkan:\n- CCTV ONVIF / RTSP\n- Remote HP (HTTP / WebSocket)\n- Video Player\n- Screen Share"
            textSize = 22f
            setPadding(64, 64, 64, 64)
        }

        setContentView(statusView)
    }
}
