# Gambar Aplikasi

Letakkan file **asli** gambar di folder ini. Saat coding, gambar disalin ke `android/app/src/main/res/` karena aplikasi Android hanya membaca gambar dari sana.

| Nama file | Layar | Isi |
|---|---|---|
| `illustration_login` | A1 Login | Rumah, galon, dan keranjang belanja |
| `illustration_register` | A2 Daftar | Papan daftar dan kardus barang rumah |
| `illustration_start` | A3 Mulai | Rumah bersama dan kotak barang |
| `illustration_join` | A5 Gabung Household | Amplop undangan berisi kunci |
| `empty_shopping` | C1 kosong | Keranjang dengan centang |
| `empty_history` | C3 kosong | Struk polos |
| `empty_balance` | D1 kosong | Dompet, koin, dan centang |
| `state_error` | Semua layar error | Kardus terbuka dengan tanda seru |
| `state_waiting` | "Menyiapkan server…" | Rak barang dan jam |
| `logo` | Ikon aplikasi dan A1 | Logo Stockify |

- Format: SVG lebih disarankan. Jika PNG atau WebP, lebar minimal 1080 px (logo 1024 × 1024 px).
- Nama file memakai huruf kecil, angka, dan garis bawah saja. Ini aturan Android.
- Ilustrasi kartu berasio 2:1, ilustrasi keadaan kosong, error, dan menunggu 1:1. Latarnya transparan.
- Jika sebuah SVG diubah, perbarui juga vector drawable bernama sama di `res/drawable`.
- Pakai gambar buatan sendiri atau yang lisensinya mengizinkan, dan catat sumbernya di bawah.

## Sumber Gambar

| File | Sumber / lisensi |
|---|---|
| `logo.svg` | Dibuat untuk Stockify. Versi aplikasinya `res/drawable/ic_logo.xml` |
| `logo_biru.png`, `logo_putih.png`, `logo_nama.png` | Dibuat untuk Stockify, untuk README dan laporan. Tidak dipakai aplikasi. Latarnya tidak transparan |
| `illustration_*.svg`, `empty_*.svg`, `state_*.svg` | Dibuat untuk Stockify. Versi aplikasinya bernama sama di `res/drawable` |
