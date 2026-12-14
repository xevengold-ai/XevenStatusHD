# XEVEN STATUS HD — proyek Android

## Fitur dalam versi ini
- Pilih video dari galeri dan transcode dengan target tinggi maksimum 720p memakai AndroidX Media3 Transformer.
- Pilih foto dari galeri, perkecil dimensi foto besar hingga sisi terpanjang maksimum sekitar 2560 piksel, koreksi rotasi EXIF, lalu simpan sebagai JPEG kualitas 86.
- Proses foto dijalankan pada worker thread agar antarmuka tidak membeku.
- Bagikan hasil melalui menu berbagi Android; pengguna memilih WhatsApp atau aplikasi lain dan mengirim sendiri.
- Riwayat lokal sederhana menampilkan hingga 30 hasil terbaru dan memungkinkan hasil dibagikan ulang.
- File hasil disimpan di direktori aplikasi `Movies/XevenStatusHD`.

## Status build
Ini adalah **proyek sumber**, bukan APK. Kode belum berhasil dikompilasi atau diuji pada perangkat dalam lingkungan ini. Build memerlukan Android SDK 35, JDK yang sesuai, Gradle, dan koneksi internet untuk mengambil dependensi.

## Batasan yang perlu diketahui
- Target video 720p bukan jaminan ukuran file tertentu atau selalu lebih kecil; bitrate/codec sumber memengaruhi hasil.
- Kompresi foto mengubah hasil menjadi JPEG; transparansi PNG tidak dipertahankan. Ukuran akhir bergantung pada foto sumber.
- Pemrosesan file besar membutuhkan RAM dan ruang penyimpanan. Perangkat lama mungkin membutuhkan waktu lebih lama.
- Riwayat disimpan lokal dalam direktori privat aplikasi; menghapus data aplikasi dapat menghapus hasil tersebut.
- Tidak ada batas penggunaan buatan, tetapi kemampuan HP, ruang kosong, format yang didukung, dan sistem Android tetap menjadi batas teknis.
- Aplikasi tidak mengirim pesan WhatsApp otomatis atau diam-diam, dan tidak menggunakan server/kode aktivasi PureStatus HD.

## Cara build
Buka folder proyek di Android Studio pada komputer, sinkronkan Gradle, lalu build APK. Build langsung di HP biasanya berat; jangan memasang IDE besar di HP yang performanya terbatas hanya untuk proyek ini.

## Build APK melalui GitHub Actions (tanpa membebani HP)
1. Unggah seluruh isi folder proyek ini ke sebuah repositori GitHub milik pengguna.
2. Buka tab **Actions** pada repositori dan jalankan workflow **Build XEVEN STATUS HD APK** (atau push ke branch `main`/`master`).
3. Setelah workflow berstatus berhasil, buka hasil run dan unduh artifact `XEVEN-STATUS-HD-debug-apk`.
4. Ekstrak artifact, lalu pasang `app-debug.apk` pada Android. Android mungkin meminta izin memasang aplikasi dari sumber tersebut.

Workflow menggunakan JDK 17 dan Gradle 8.9 untuk membangun APK debug. APK debug cocok untuk uji coba pribadi, bukan rilis Play Store. Untuk distribusi publik diperlukan proses signing release dengan keystore yang dijaga aman.

## Status pengujian
Workflow build otomatis telah disiapkan, tetapi belum dijalankan karena proyek belum berada di repositori GitHub yang dapat diakses. Karena itu belum ada APK terverifikasi dari pipeline ini.


## Build APK melalui GitHub Actions (tanpa membebani HP)
1. Unggah seluruh isi folder proyek ini ke sebuah repositori GitHub milik pengguna.
2. Buka tab **Actions** pada repositori dan jalankan workflow **Build XEVEN STATUS HD APK** (atau push ke branch `main`/`master`).
3. Setelah workflow berstatus berhasil, buka hasil run dan unduh artifact `XEVEN-STATUS-HD-debug-apk`.
4. Ekstrak artifact, lalu pasang `app-debug.apk` pada Android. Android mungkin meminta izin memasang aplikasi dari sumber tersebut.

Workflow menggunakan JDK 17 dan Gradle 8.9 untuk membangun APK debug. APK debug cocok untuk uji coba pribadi, bukan rilis Play Store. Untuk distribusi publik diperlukan proses signing release dengan keystore yang dijaga aman.

## Status pengujian
Workflow build otomatis telah disiapkan, tetapi belum dijalankan karena proyek belum berada di repositori GitHub yang dapat diakses. Karena itu belum ada APK terverifikasi dari pipeline ini.
