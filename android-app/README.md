# JOS Mitra Android

Proyek Android native khusus Portal Mitra JOS. Aplikasi membuka portal resmi di:

https://mitra.jasaorangsuruhan.my.id/

## Build APK

Build otomatis tersedia melalui GitHub Actions workflow **Build JOS Mitra APK**. Jalankan workflow secara manual dari tab Actions, lalu unduh artifact `jos-mitra-debug-apk` setelah proses berhasil.

Build lokal (JDK 17 + Android SDK 35):

```bash
cd android-app
gradle assembleDebug
```

APK debug: `app/build/outputs/apk/debug/app-debug.apk`.

## Fitur native

- WebView dengan JavaScript dan penyimpanan sesi web aktif.
- Pemilih foto Android untuk input unggah bukti pekerjaan.
- Izin lokasi hanya diminta ketika portal meminta lokasi.
- Tautan eksternal dibuka melalui aplikasi Android yang sesuai.

Catatan: APK ini adalah kerangka native awal. Uji login, pemilihan foto, GPS, chat, notifikasi, dan unggah bukti di perangkat sebelum menggantikan APK Mitra yang sedang dipakai.
