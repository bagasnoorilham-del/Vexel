# VEXEL — Minimalist Beat-Sync Android Video Editor

**Created & Developed by Duyzz Developer**

- **Package Name:** `com.vexel.studio`
- **Version:** `1.0.0` (`versionCode = 1`)
- **Minimum SDK:** `26` (Android 8.0)
- **Target / Compile SDK:** `34`

---

## Deskripsi VEXEL

VEXEL adalah aplikasi video editor Android native dengan desain **Strict Monochrome Dark** dan alur kerja cepat:

**Import → Choose Music → Mark Beat → Choose Effect → Export**

Pengguna tidak perlu mengatur keyframe manual atau kurva animasi yang rumit. Semua efek dirender secara real-time menggunakan **OpenGL ES 2.0** dan diekspor ke format **MP4 (H.264 + AAC)** menggunakan **Android MediaCodec** dan **MediaMuxer** dengan pipeline evaluasi efek yang deterministik.

---

## Fitur Utama

- **Media Import (Storage Access Framework):** Import video (MP4), gambar (JPG/PNG), dan musik (MP3/WAV/AAC) dengan persistable URI permission.
- **Audio Waveform & Beat Detection:** Dekode audio PCM untuk visualisasi waveform minimalis, tombol manual **MARK BEAT** (dengan Undo & Delete), serta **Auto Beat Detection** berbasis RMS Energy, smoothing, dan adaptive threshold.
- **OpenGL ES 2.0 Shader Engine:**
  - Wave Warp Pro (Horizontal, Vertical, Combined)
  - Edge Mirror / Motion Tile (mencegah tepi hitam saat distorsi/shake)
  - Velocity Shake deterministik mengikuti beat
  - Impact Zoom dengan kurva Cubic Bezier & Easing
  - Directional Motion Blur
  - Chromatic Aberration (RGB Split)
  - Exposure Flash
- **12 One-Tap Presets:** Soft Velocity, Hard Velocity, Bass Impact, Wave Distortion, Vertical Wave, Horizontal Wave, Mirror Shake, Cinematic Blur, RGB Split, Flash Beat, Smooth Zoom, Ultimate Combo.
- **MP4 Export Engine:** Export 720p / 1080p (30 / 60 FPS) langsung ke folder `Movies/Vexel` melalui `MediaStore`.
- **Project Management:** Simpan otomatis (auto-save), daftar Recent Projects, rename, delete, dan restore project lokal (JSON).

---

## Screenshot Section

> Tambahkan screenshot aplikasi pada folder `docs/screenshots/` setelah menjalankan aplikasi di perangkat atau emulator:
> - `home_screen.png` — Halaman Home Monochrome
> - `editor_timeline.png` — Preview OpenGL, Waveform & Beat Markers
> - `effects_presets.png` — Panel 12 One-Tap Presets
> - `export_progress.png` — Sheet Export MP4 ke Movies/Vexel

---

## Technology Stack

- **Language:** Kotlin 2.0.20 + Coroutines & StateFlow
- **UI:** Jetpack Compose (Material 3 Monochrome Dark) + Navigation Compose
- **Graphics:** OpenGL ES 2.0 + GLSL Fragment Shaders + EGL14
- **Media:** Android MediaCodec, MediaExtractor, MediaMuxer, MediaMetadataRetriever, MediaStore
- **Persistence:** Kotlinx Serialization (JSON)
- **Testing:** JUnit 4 + Kotlinx Coroutines Test

---

## Requirements

- Android Studio Koala / Ladybug atau lebih baru
- JDK 17
- Android SDK Platform 34 & Build Tools
- Gradle 8.7

---

## Cara Membuka Project di Android Studio

1. Ekstrak `VEXEL-ANDROID-STUDIO.zip`.
2. Buka Android Studio → **Open** → pilih folder `VEXEL/`.
3. Tunggu proses Gradle Sync selesai (Android Studio akan mengunduh Gradle 8.7 dan dependensi secara otomatis).
4. Jalankan pada perangkat Android minimal Android 8.0 (API 26) yang mendukung OpenGL ES 2.0.

---

## Cara Build APK Secara Lokal

```bash
# Jalankan unit test
gradle testDebugUnitTest

# Build Debug APK
gradle assembleDebug

# Build Release APK
gradle assembleRelease
```

---

## Cara Push ke GitHub & Mengambil APK dari GitHub Actions

1. Inisialisasi git di dalam folder `VEXEL/`:
   ```bash
   git init
   git add .
   git commit -m "Initial commit: VEXEL Android Video Editor"
   git branch -M main
   git remote add origin https://github.com/<username>/<repo>.git
   git push -u origin main
   ```
2. Buka tab **Actions** di repositori GitHub Anda.
3. Workflow **Build VEXEL Android APK** akan berjalan otomatis.
4. Setelah selesai, unduh artifact **VEXEL-debug-apk** atau **VEXEL-release-apk**.

---

## Cara Mengatur Release Signing di GitHub Actions

Tambahkan 4 Repository Secrets di **Settings → Secrets and variables → Actions**:

- `KEYSTORE_BASE64`: Isi file keystore `.jks` yang sudah di-encode Base64 (`base64 -w 0 release.jks`).
- `KEYSTORE_PASSWORD`: Password keystore.
- `KEY_ALIAS`: Alias key di dalam keystore.
- `KEY_PASSWORD`: Password key alias.

Jika secret belum dikonfigurasi, GitHub Actions tetap berhasil membuat **unsigned Release APK** tanpa error.

---

**Created & Developed by Duyzz Developer**
Copyright © 2026 VEXEL.
