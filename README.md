# AndroidTVapp (ZTE B860H V5.0 Hub)

Aplikasi hub untuk **Android TV / STB ZTE B860H V5.0 (Android TV 12)** dengan fitur:
- **CCTV ONVIF / RTSP** (Media3 ExoPlayer)
- **Remote dari HP** (Web Remote lokal lewat Wi-Fi/LAN + tombol pintas YouTube, Vidio, dll.)
- **Pemutar Video** (MP4/HLS dari URL, USB/penyimpanan STB, atau kirim dari HP)
- **Screen Share dari HP** (rencana tahap lanjut: Android `MediaProjection` + WebRTC)

## Struktur Folder

```text
AndroidTVapp/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/web-remote/
│       │   └── index.html          # UI Web Remote untuk dibuka di browser HP
│       └── java/com/androidtvapp/hub/
│           ├── MainActivity.kt     # Entry point Android TV
│           ├── cctv/               # Modul ONVIF discovery & RTSP player
│           ├── remote/             # Server HTTP/WebSocket lokal
│           ├── player/             # Pemutar video lokal / URL
│           └── screenshare/        # Penerima screen share (tahap lanjut)
├── docs/
│   └── ROADMAP.md
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
└── .gitignore
```

## Menyimpan di `E:\Project\AndroidTVapp` (Windows)

Setelah repository ini di-push ke GitHub, jalankan perintah berikut di Windows (PowerShell / CMD):

```powershell
mkdir E:\Project -Force
cd E:\Project
git clone https://github.com/adibsfn/Androidtvapp.git AndroidTVapp
```

Lalu buka folder `E:\Project\AndroidTVapp` di **Android Studio**.

## Install (Sideload) ke STB ZTE B860H V5.0

1. Di STB: **Setelan → Tentang → klik Nomor Build 7×** untuk membuka *Opsi Developer*.
2. Aktifkan **Debugging USB / Jaringan**.
3. Dari PC yang satu jaringan Wi-Fi/LAN dengan STB:
   ```powershell
   adb connect <IP_STB>:5555
   adb install app\build\outputs\apk\debug\app-debug.apk
   ```
