# NexSpinTv

**Premium Audio & Video Player** untuk Android berbasis **Kotlin**, **Jetpack Compose + Material 3**, **Media3 ExoPlayer**, **Hilt**, dan **Room** dengan tema **Cyber Dark** (aksen neon ungu & cyan).

## Fitur Utama

1. **Dashboard Beranda (Modular YouTube Scraper)**
   - Feed kategori: **Trending**, **Musik**, dan **Video Populer**.
   - Pencarian konten YouTube dengan state lengkap (`Loading`, `Success`, `Empty`, `Error` + aksi `Retry`).
   - Arsitektur modular melalui interface `YouTubeDataSource` (`YouTubeScraperDataSource` berbasis OkHttp + Jsoup + Kotlinx Serialization), cache Room dengan waktu expiry yang dapat diatur, serta fallback mock data untuk mode demo offline.
2. **Pemutar Audio & Video Premium (Media3 ExoPlayer)**
   - Dukungan audio lokal: `MP3`, `AAC`, `WAV`, `FLAC`, `M4A`, `OGG`.
   - Dukungan video lokal: `MP4`, `MKV`, `WEBM`, `3GP` beserta subtitle sidecar (`.srt` / `.vtt`).
   - Kontrol lengkap: Play/Pause, Next/Previous, Seek, Shuffle, Repeat (`OFF`/`ONE`/`ALL`), Playback Speed (`0.5x`–`2.0x`), dan **Sleep Timer**.
   - **Background playback** menggunakan `MediaSessionService` + notifikasi media controls.
   - **Picture-in-Picture (PiP)** untuk pemutaran video lokal.
   - **Mini Player** persisten di atas bottom navigation dan **Full Player** dengan antrean putar.
3. **Library Lokal & Playlist**
   - Pemindaian otomatis via `MediaStore` (`Songs`, `Videos`, `Folders`).
   - Manajemen **Favorites**, **Recently Played**, dan **Playlist Lokal** (buat, rename, hapus, tambah/hapus item) tersimpan di Room.

## Arsitektur Proyek

- **Pattern**: MVVM + Clean Architecture (`data` / `domain` / `presentation`)
- **DI**: Hilt (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`)
- **Async**: Kotlin Coroutines + StateFlow / Flow
- **Minimum SDK**: 24 | **Target / Compile SDK**: 34

## Cara Build Lokal

## Disclaimer Penggunaan Scraper YouTube

Modul `YouTubeScraperDataSource` mengambil metadata publik (judul, thumbnail, nama channel, durasi, view count, dan `videoId`) hanya untuk keperluan edukasi dan demonstrasi arsitektur modular. Pengguna dan pengembang bertanggung jawab penuh untuk memastikan bahwa setiap penggunaan, modifikasi, atau distribusi aplikasi mematuhi **Terms of Service YouTube** serta hukum hak cipta dan regulasi yang berlaku di wilayah masing-masing. Interface `YouTubeDataSource` dirancang terpisah dari UI dan Repository agar mudah diganti dengan API resmi (misalnya YouTube Data API v3) atau sumber media lain.
