# Roadmap Pengembangan

1. **Tahap 2 — Web Remote dari HP (Selesai — siap diuji di STB)**
   - Ktor HTTP + WebSocket server dalam `ForegroundService` (`RemoteControlService`)
   - QR code di layar TV (`MainActivity`) agar HP langsung membuka `http://<IP_STB>:8080`
   - Tombol pintas aplikasi (YouTube, Vidio, Netflix, Hub) + daftar semua aplikasi TV dari `/api/apps`
   - Kontrol volume (`+`, `-`, mute), media Play/Pause, D-Pad & tombol global Back/Home/Recents via `RemoteAccessibilityService`
2. **Tahap 1 — MVP CCTV & Video Player (Berikutnya)**
   - Pemutar CCTV RTSP (input URL manual) & pemutar video MP4/HLS dengan Media3/ExoPlayer
   - Hubungkan tombol `CCTV ONVIF` dan `Putar Video` dari Web Remote
3. **Tahap 3 — ONVIF Auto-Discovery & Navigasi D-Pad Global**
   - ONVIF WS-Discovery (UDP multicast port 3702)
   - Navigasi D-Pad global (mis. via ADB lokal bila diperlukan)
4. **Tahap 4 — Screen Share**
   - Aplikasi pendamping Android di HP (`MediaProjection` + WebRTC)
   - Penerima WebRTC di STB (`SurfaceView`)
