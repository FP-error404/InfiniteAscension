# Infinite Ascension — Test Diagnostics Patch

Patch ini hanya mengganti `.github/workflows/android.yml`.

## Tujuan

Build terakhir gagal pada `:core:data:testDebugUnitTest`, tetapi ZIP repository yang dikirim tidak menyertakan HTML/XML test report. Patch ini membuat GitHub Actions:

1. Mencetak nama test yang gagal beserta exception/message dari XML ke log job.
2. Mengunggah HTML dan XML test reports sebagai artifact `infinite-ascension-test-reports`, bahkan ketika test gagal.
3. Mengunggah APK hanya jika seluruh langkah sebelumnya sukses.

## Pemasangan

Ganti hanya file:

`.github/workflows/android.yml`

Jangan ubah file lain.

Setelah commit, jalankan workflow lagi. Jika test tetap gagal, unduh artifact `infinite-ascension-test-reports` dan kirim file ZIP-nya, atau kirim bagian log `FAILED:` yang tercetak.
