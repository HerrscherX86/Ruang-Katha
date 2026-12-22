<div align="center">
  <img src="docs/ruang-katha.svg" alt="Logo Ruang Katha" width="112">

  <h1>Ruang Katha</h1>
  <p>Ruang pribadi untuk setiap cerita.</p>

  <p>
    <img src="https://img.shields.io/badge/Android-13%2B-3DDC84?logo=android&logoColor=white" alt="Android 13+">
    <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.2">
    <img src="https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  </p>
</div>

Ruang Katha adalah aplikasi pembaca EPUB untuk ponsel dan tablet Android dengan pendekatan *local-first*. Buku, posisi baca, catatan, dan pengaturan tersimpan di perangkat sehingga aplikasi dapat digunakan secara luring tanpa akun, server, atau sinkronisasi cloud.

Proyek portofolio ini dikembangkan secara native menggunakan Kotlin dan Jetpack Compose, dengan mesin pembaca dan parser EPUB yang dikembangkan sendiri, arsitektur modular, serta antarmuka glassmorphism berbasis PrismalAGSL.

## Tampilan

![Konsep Bookplate untuk Ruang Katha](docs/bookplate-overview.png)

Ilustrasi di atas merupakan prototipe desain Bookplate yang mendasari antarmuka aplikasi. Prototipe interaktif tersedia di [docs/bookplate.html](docs/bookplate.html).

## Fitur

- **Perpustakaan pribadi** — impor EPUB melalui pemilih berkas Android atau menu berbagi, ekstraksi metadata dan sampul, tampilan grid/list, pencarian, pengurutan, filter status baca, serta akses cepat ke buku terakhir.
- **Pengalaman membaca** — pilihan halaman atau gulir kontinu, navigasi daftar isi, indikator progres, penyimpanan posisi baca, dan mode fokus untuk menyembunyikan kontrol.
- **Personalisasi** — pengaturan jenis dan ukuran huruf, jarak baris, margin, tema terang, gelap, sepia, dan OLED. Pengaturan dapat berlaku secara global atau khusus per buku.
- **Notebook** — pencarian bookmark, highlight berwarna, dan catatan dari seluruh koleksi. Pratinjau catatan menjaga posisi baca hingga pengguna memilih untuk melanjutkan dari bagian tersebut.
- **Ilustrasi** — tekan lama gambar dalam buku untuk menyimpan gambar asli ke galeri.
- **Cadangan lokal** — ekspor dan pemulihan koleksi, progres, dan anotasi melalui berkas `.ruangkatha`. Catatan juga dapat diekspor menjadi teks biasa atau Markdown.
- **Glassmorphism** — empat preset tampilan, yaitu Minimal, Frosted, Liquid, dan Crystal.

## Teknologi

| Komponen | Teknologi |
| --- | --- |
| Bahasa dan UI | Kotlin, Jetpack Compose, Material 3 |
| Arsitektur | MVI dan Clean Architecture |
| Dependency injection | Hilt, KSP |
| Penyimpanan data | Room, Preferences DataStore |
| Asinkron | Kotlin Coroutines, Flow |
| Pemrosesan EPUB | Parser Kotlin/JVM internal untuk EPUB 2 dan EPUB 3 |
| Efek kaca | PrismalAGSL |
| Build dan pengujian | Gradle, JUnit 4, Compose UI Test, Android Lint |

### Struktur proyek

```text
app/                 # Aplikasi Android dan Activity
core/
  common/            # Utilitas dan coroutine dispatcher
  domain/            # Model, kontrak repository, dan use case
  data/              # Room, penyimpanan berkas, dan repository
  epub-parser/       # Parser EPUB berbasis Kotlin/JVM
  ui/                # Tema, komponen UI, dan integrasi PrismalAGSL
feature/
  library/           # Perpustakaan dan Notebook
  reader/            # Pembaca, navigasi, dan anotasi
  settings/          # Pengaturan, cadangan, dan penyimpanan
  tts/               # Modul placeholder
```

Lapisan domain dan parser dapat diuji di JVM tanpa framework Android. Setiap fitur menggunakan aliran state satu arah melalui intent, ViewModel, dan UI state. Parser EPUB diakses melalui lapisan data, sedangkan integrasi PrismalAGSL terpusat di modul UI.

## Menjalankan proyek

### Persyaratan

- Android Studio yang mendukung Android Gradle Plugin 9.2.1.
- JDK 21.
- Android SDK Platform 37.0 dan Build Tools 37.0.0.
- Perangkat atau emulator Android 13 (API 33) atau lebih baru.
- Koneksi internet untuk mengunduh dependensi pada build pertama, termasuk PrismalAGSL melalui JitPack.

### Build

Buka folder proyek di Android Studio, pilih JDK 21 sebagai Gradle JDK, lalu lakukan Gradle Sync. Pasang komponen SDK yang diperlukan melalui SDK Manager.

Dari direktori utama proyek, jalankan:

```bash
./gradlew assembleDebug
```

Pada Windows, gunakan `gradlew.bat assembleDebug`.

APK debug akan tersedia di `app/build/outputs/apk/debug/app-debug.apk`. Jalankan aplikasi melalui Android Studio atau pasang APK tersebut pada perangkat Android yang kompatibel. ID aplikasi adalah `id.my.f1zz.ruangkatha`.

## Pengujian

```bash
# Unit test seluruh modul
./gradlew test

# Pengujian parser dengan korpus EPUB lokal
./gradlew :core:epub-parser:test

# Pemeriksaan lint Android
./gradlew lint

# Pengujian UI pada perangkat atau emulator API 33+
./gradlew :core:ui:connectedDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

Workflow GitHub Actions di `.github/workflows/ci.yml` menjalankan lint dan unit test. Korpus pengujian parser disertakan agar pengujian dapat berjalan secara luring setelah dependensi tersedia. Sumber dan ketentuan lisensi berkas pengujian tercatat pada [dokumentasi korpus](core/epub-parser/src/test/resources/corpus/README.md).

## Penyimpanan dan privasi

Buku dan data pengguna tersimpan dalam penyimpanan privat aplikasi. Cadangan mencakup koleksi buku, metadata, posisi baca, pengaturan per buku, dan anotasi. Berkas cadangan memiliki checksum dan disimpan tanpa enkripsi, sehingga sebaiknya disimpan pada lokasi pribadi.

Ruang Katha sebelumnya bernama BacaWok. Pengguna versi lama dapat mengekspor cadangan `.bacawok`, lalu mengimpornya melalui menu **Settings → Backup & restore** di Ruang Katha. Perubahan ID aplikasi membuat kedua aplikasi terpasang secara terpisah.

## Status pengembangan

Fitur pembaca EPUB dan desain Bookplate telah diimplementasikan. Pada verifikasi build terakhir, 97 unit test berhasil dan lint tidak menemukan error. Pemeriksaan visual, gestur, dan kelancaran animasi pada perangkat masih berlangsung.

Pengembangan selanjutnya direncanakan mencakup dukungan komik dan manga berformat CBZ, audiobook, serta penyempurnaan antarmuka dan performa.

## Dokumentasi

- [PRD pembaca EPUB](epub-reader-prd.md)
- [Desain dan implementasi Bookplate](docs/bookplate.md)
- [Dokumentasi parser EPUB](core/epub-parser/README.md)
- [Panduan pengujian perangkat](docs/phase-6-checks.md)
- [Panduan pengembangan proyek](AGENTS.md)

## Kredit dan lisensi

- [PrismalAGSL](https://github.com/styropyr0/PrismalAGSL) untuk efek kaca berbasis AGSL.
- [Liberation Fonts](core/ui/src/main/assets/Liberation-LICENSE.txt) untuk huruf yang disertakan dalam aplikasi, dengan lisensi SIL Open Font License.
- Project Gutenberg dan IDPF untuk sampel EPUB pengujian, sesuai ketentuan masing-masing.

Lisensi untuk kode sumber Ruang Katha belum ditentukan.
