# Roadmap Pengembangan

1. **Tahap 1 — MVP**
   - Kerangka Android TV app (`MainActivity`, Leanback launcher)
   - Pemutar CCTV RTSP (input URL manual) & pemutar video MP4/HLS dengan Media3/ExoPlayer
2. **Tahap 2 — Web Remote dari HP**
   - Ktor HTTP + WebSocket server dalam `ForegroundService`
   - QR code di layar TV agar HP langsung membuka `web-remote/index.html`
   - Tombol pintas aplikasi (YouTube, Vidio, dll.) & kontrol play/pause video
3. **Tahap 3 — ONVIF & Navigasi Global**
   - ONVIF WS-Discovery (UDP multicast port 3702)
   - Kontrol D-Pad/Home/Back global via `AccessibilityService` atau ADB lokal
4. **Tahap 4 — Screen Share**
   - Aplikasi pendamping Android di HP (`MediaProjection` + WebRTC)
   - Penerima WebRTC di STB (`SurfaceView`)
