# Stockify

Aplikasi Android untuk mencatat stok barang habis pakai di rumah, menyusun daftar belanja bersama, dan membagi tagihan belanja antar penghuni. Final project mata kuliah Android (Kotlin).

## Masalah dan kaitannya dengan SDG 12

Di rumah atau kos yang dihuni beberapa orang, barang yang sama sering dibeli dobel ("kukira kamu yang beli") atau tidak dibeli sama sekali. Utang kecil dari patungan juga mudah terlupa. Alat yang biasa dipakai (grup chat, catatan, aplikasi pembagi tagihan, aplikasi daftar belanja) masing-masing hanya mengurus satu bagian dari alur ini.

Stockify menyatukan alurnya: stok menipis, barang masuk Shopping List, seorang anggota mengklaim "Aku yang beli", pembelian dicatat, tagihan terbagi otomatis, lalu pelunasan dicatat.

Kaitannya dengan **SDG 12 (Responsible Consumption and Production), target 12.5**, yaitu mengurangi limbah lewat pencegahan:

- Jumlah stok dan status barang menunjukkan apa yang masih ada, sehingga orang membeli sesuai kebutuhan.
- Klaim di Shopping List mencegah barang yang sama dibeli dua kali.
- Barang bersama dan pembagian tagihan membuat berbagi barang lebih mudah daripada membeli sendiri-sendiri.

Aplikasi ini hanya **mencatat**. Stockify tidak memproses atau menyimpan uang; transfer dilakukan di luar aplikasi.

## Fitur

- **Akun:** daftar, masuk, ubah nama dan avatar, ganti password (sesi di HP lain berakhir).
- **Household:** dibuat oleh satu orang (owner) dan dimasuki lewat kode undangan 6 karakter. Owner bisa mengganti nama, mengganti kode, mengeluarkan anggota, menyerahkan peran owner, dan menghapus household. Pengguna yang tinggal sendiri memakai household berisi satu orang.
- **Stok:** barang bersama atau pribadi. Barang yang tidak dilacak memakai status Aman / Hampir Habis / Habis. Barang yang dilacak punya jumlah, satuan, dan batas minimum; tombol "-1 Pakai" mengurangi jumlah dan status berubah sendiri. Scan barcode mengisi nama barang di form (dari data Open Food Facts).
- **Shopping List:** barang yang hampir habis atau habis masuk sendiri; entri bebas bisa ditambah. Anggota mengklaim entri dengan "Aku yang beli".
- **Pembelian dan split bill:** satu struk berisi beberapa barang, pembayar, dan peserta. Tagihan dibagi rata ke rupiah terakhir (sisa pembulatan ditanggung pembayar), barang pribadi dibebankan ke pemiliknya. Stok dan Shopping List ikut berubah.
- **Saldo dan pelunasan:** saldo utang-piutang per orang. Pelunasan diajukan pembayar dan dikonfirmasi penerima, atau dicatat langsung oleh penerima untuk pembayaran tunai. Bukti transfer (gambar) bisa dilampirkan.
- **Keluar dari household:** anggota yang keluar tetapi masih punya utang-piutang tetap bisa melihat dan melunasi saldonya, tanpa melihat stok.

## Teknologi

| Bagian | Yang dipakai |
|---|---|
| Android | Kotlin, Jetpack Compose (Material 3), Navigation Compose, ViewModel + StateFlow, Retrofit + OkHttp + kotlinx.serialization, DataStore, Photo Picker, Google Code Scanner. minSdk 26 |
| Backend | NestJS 12 (TypeScript, ESM), Prisma 7, JWT, bcrypt, class-validator, Swagger (`@nestjs/swagger`) |
| Database | PostgreSQL (Supabase, dipakai sebagai Postgres biasa) |
| File | Supabase Storage, bucket private, hanya diakses server |
| Hosting | Vercel (region Singapura) |
| Tes | Vitest + Supertest (backend, memakai Postgres sementara), JUnit (Android) |

## Arsitektur

```text
Android ──Retrofit──► NestJS (Vercel) ──► PostgreSQL + Storage (Supabase)
   └─────Retrofit──► Open Food Facts (nama barang dari barcode)
```

- Aplikasi dan server adalah dua proyek terpisah di satu repository; keduanya hanya terhubung lewat REST API.
- Android: layar (Compose) → ViewModel → Repository → API. Server: satu modul NestJS per fitur (controller, service, DTO), dengan guard login global dan guard keanggotaan household.
- Aplikasi hanya bekerja online dan tidak berbicara ke Supabase secara langsung. Kunci database dan Storage hanya ada di server.
- Perubahan yang menyentuh beberapa tabel berjalan dalam satu transaksi, dan aksi di satu household diantrekan supaya tidak saling menimpa. Pembelian dan pelunasan memakai ID buatan aplikasi, jadi kiriman ulang tidak mencatat dua kali.
- Setiap tabel memakai Row Level Security tanpa policy sebagai lapisan kedua; server masuk sebagai pemilik tabel.

## Diagram ERD

```mermaid
erDiagram
    users ||--o{ household_members : "anggota"
    households ||--o{ household_members : "punya"
    households ||--o{ items : "punya"
    categories ||--o{ items : "mengelompokkan"
    users |o--o{ items : "pemilik (barang pribadi)"
    items ||--o{ item_status_logs : "riwayat status"
    users ||--o{ item_status_logs : "pengubah"
    households ||--o{ shopping_list_entries : "punya"
    items |o--o{ shopping_list_entries : "barang"
    users |o--o{ shopping_list_entries : "pengklaim"
    households ||--o{ purchases : "punya"
    users ||--o{ purchases : "pembayar"
    purchases ||--o{ purchase_items : "baris"
    items |o--o{ purchase_items : "barang"
    purchases ||--o{ purchase_shares : "bagian"
    users ||--o{ purchase_shares : "penanggung"
    households ||--o{ settlements : "punya"
    users ||--o{ settlements : "pengirim dan penerima"

    users {
        uuid id PK
        text name
        text email UK
        text password_hash
        text avatar_key
        int token_version
        timestamptz created_at
    }
    households {
        uuid id PK
        text name
        text invite_code UK
        timestamptz created_at
    }
    household_members {
        uuid id PK
        uuid household_id FK
        uuid user_id FK
        member_role role
        timestamptz joined_at
        timestamptz left_at
    }
    categories {
        int id PK
        text name UK
    }
    items {
        uuid id PK
        uuid household_id FK
        int category_id FK
        uuid owner_user_id FK
        uuid created_by FK
        text name
        text icon_key
        item_status status
        int quantity
        text unit
        int low_threshold
        timestamptz created_at
    }
    item_status_logs {
        uuid id PK
        uuid item_id FK
        uuid user_id FK
        item_status from_status
        item_status to_status
        timestamptz created_at
    }
    shopping_list_entries {
        uuid id PK
        uuid household_id FK
        uuid item_id FK
        text name
        uuid claimed_by FK
        uuid created_by FK
        timestamptz created_at
    }
    purchases {
        uuid id PK
        uuid household_id FK
        uuid payer_id FK
        uuid created_by FK
        timestamptz purchased_at
    }
    purchase_items {
        uuid id PK
        uuid purchase_id FK
        uuid item_id FK
        text name
        int price
        int quantity
        text unit
        uuid owner_user_id FK
    }
    purchase_shares {
        uuid purchase_id PK, FK
        uuid user_id PK, FK
        int amount
    }
    settlements {
        uuid id PK
        uuid household_id FK
        uuid from_user_id FK
        uuid to_user_id FK
        int amount
        settlement_status status
        text proof_path
        uuid created_by FK
        timestamptz created_at
        timestamptz responded_at
        text reject_reason
    }
    rate_limits {
        text key PK
        int count
        timestamptz reset_at
    }
```

Nilai enum: `member_role` = owner, member; `item_status` = aman, hampir_habis, habis; `settlement_status` = pending, confirmed, rejected. `rate_limits` menyimpan hitungan percobaan login dan kode undangan di database, karena server di Vercel tidak boleh menyimpannya di memori. Constraint CHECK dan indeks parsial ada di `backend/prisma/migrations`.

## API yang dipakai

- **REST API Stockify** (buatan sendiri, di folder `backend/`).
- **Open Food Facts** (API publik, tanpa kunci): aplikasi memanggil `GET https://world.openfoodfacts.org/api/v2/product/{barcode}?product_type=all&fields=product_name` untuk mengisi nama barang dari barcode. Barcode tidak disimpan.

## Alamat server

- API: `https://stockify-api.vercel.app/api/v1/`
- Dokumentasi Swagger: `https://stockify-api.vercel.app/api/v1/docs` (spesifikasi JSON di `/api/v1/docs-json`). Semua endpoint butuh token dari `POST /auth/login` kecuali `/health`, `/auth/register`, dan `/auth/login`; isi token lewat tombol Authorize.

Server di Vercel berjalan hanya saat ada permintaan, jadi permintaan pertama setelah lama diam bisa lambat beberapa detik. Aplikasi menampilkan "Menyiapkan server…" selama menunggu.

## Struktur folder

```text
android/                  Aplikasi Android (satu modul)
  app/src/main/java/com/stockify/app/
    data/                   remote/ (Retrofit, OkHttp, dto), repository/, local/ (DataStore)
    model/                  model dan aturan yang dipakai layar
    ui/                     theme/, components/, navigation/, dan satu folder per fitur
                            (auth, start, household, stock, shopping, purchase, balance, profile)
  app/src/test/             tes unit
backend/                  Server NestJS
  src/                      satu folder per fitur: auth, households, items, shopping-list,
                            purchases, balances, settlements, storage, catalog, health;
                            common/ (error, guard, validasi), prisma/
  prisma/                   schema.prisma, migrations/, seed.sql
  test/                     tes backend
  scripts/seed-demo.mjs     data contoh untuk demo
assets/images/            file asli gambar
```

## Menjalankan backend

Butuh Node.js 24 dan sebuah database PostgreSQL (mis. project Supabase).

```powershell
cd backend
npm install
Copy-Item .env.example .env   # isi DATABASE_URL dan JWT_SECRET (minimal 32 karakter)
npm run db:setup              # migrasi dan seed kategori; aman diulang
npm start                     # http://localhost:3000/api/v1/health
```

`SUPABASE_URL` dan `SUPABASE_SECRET_KEY` di `.env` hanya dibutuhkan untuk bukti transfer; tanpa keduanya fitur lain tetap jalan. Perhatikan bahwa `npm start`, `npm run db:setup`, dan `npx prisma …` memakai database yang tertulis di `.env`. Swagger ada di `http://localhost:3000/api/v1/docs`.

## Menjalankan aplikasi Android

Butuh Android Studio (JDK dan Android SDK 37 ikut terpasang) dan emulator atau HP Android 8.0 ke atas. Scan barcode butuh Google Play services.

Dari folder `android`, memakai server di Vercel (bawaan):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat installDebug
```

Memakai server di laptop (emulator membaca laptop lewat `10.0.2.2`; emulator Android 17 memblokirnya, jadi pakai `adb reverse tcp:3000 tcp:3000` dan alamat `127.0.0.1`):

```powershell
.\gradlew.bat installDebug "-Pstockify.apiUrl=http://10.0.2.2:3000/api/v1/"
```

## APK yang dikumpulkan

APK yang dikumpulkan adalah **APK debug**, memakai server Vercel:

```powershell
cd android
.\gradlew.bat assembleDebug   # hasil: app\build\outputs\apk\debug\app-debug.apk
```

Memasang di HP Android 8.0 ke atas:

1. Salin `app-debug.apk` ke HP, lalu buka file itu.
2. Izinkan pemasangan dari luar Play Store untuk aplikasi yang dipakai membuka file (Android akan menawarkannya). Play Protect mungkin memberi peringatan karena aplikasi tidak berasal dari Play Store; pilih untuk tetap memasang.
3. Buka Stockify. HP harus terhubung ke internet. Permintaan pertama bisa lambat beberapa detik.

Tanda tangan debug berbeda di tiap laptop. Jika aplikasi yang sama sudah terpasang dari build laptop lain (atau dari APK rilis), hapus dulu sebelum memasang.

### APK rilis bertanda tangan (opsional)

Belum dibuat; bagian ini hanya untuk jika kelak dibutuhkan. Kunci penandatanganan dibuat dan disimpan sendiri di luar repository (`*.jks` dan `android/keystore.properties` diabaikan git). Salin `android/keystore.properties.example` menjadi `android/keystore.properties` lalu isi. Tanpa file itu, build debug dan tes tetap jalan, tetapi build rilis menghasilkan APK tanpa tanda tangan.

```powershell
cd android
.\gradlew.bat assembleRelease lintRelease   # hasil: app\build\outputs\apk\release\app-release.apk
```

Pembaruan aplikasi harus ditandatangani dengan kunci yang sama, jadi simpan kuncinya dan passwordnya baik-baik. APK rilis dan APK debug berbeda tanda tangan: hapus yang lama sebelum memasang yang lain.

## Menjalankan tes

```powershell
cd backend
npm test        # Postgres sementara dinyalakan otomatis; tidak menyentuh database di .env
npm run lint

cd ..\android
.\gradlew.bat testDebugUnitTest lintDebug
```

## Data contoh untuk demo

`backend/scripts/seed-demo.mjs` membuat satu household ("Kos Melati") dengan tiga anggota, barang yang dilacak dan tidak, Shopping List dengan klaim, empat pembelian, satu pelunasan tunai, dan saldo yang belum lunas. Datanya dibuat lewat API, jadi aturan aplikasi yang sama berlaku. Alamat server harus ditulis; password ketiga akun demo diberikan lewat `DEMO_PASSWORD` dan tidak disimpan di repository. Jika salah satu emailnya sudah terdaftar, skrip berhenti tanpa mengubah apa pun yang sudah ada.

```powershell
cd backend
$env:DEMO_PASSWORD = "isi-sendiri"
node scripts/seed-demo.mjs http://localhost:3000/api/v1
```

Akun yang dibuat: `ani.demo@example.com` (owner), `budi.demo@example.com`, `citra.demo@example.com`.

## Batasan yang diketahui

- Hanya online; tidak ada mode offline dan tidak ada pembaruan real-time. Data dimuat saat layar dibuka, setelah aksi, atau lewat tarik-untuk-memuat-ulang.
- Hanya Android, tanpa tema gelap. Tampilan layar mendatar tidak dirancang khusus.
- Bukti transfer: JPG, PNG, atau WebP, maksimal 4 MB (HEIC dan GIF ditolak). Gambar bisa dipalsukan, jadi penerima tetap harus mengecek mutasinya sendiri.
- Pelunasan yang sudah dikonfirmasi tidak bisa dibatalkan. Koreksinya dengan mencatat pembelian baru.
- Pembelian tidak bisa diedit, hanya dihapus lalu dicatat ulang. Satu pengguna hanya bisa berada di satu household pada satu waktu.
- Jika anggota yang berpiutang menghilang, utang kepadanya tidak bisa dilunasi lewat aplikasi, sehingga pengutang tidak bisa keluar dari household.
- Scan barcode butuh Google Play services dan hanya mengisi nama dari data Open Food Facts; produk yang tidak ada di sana diisi manual.
- Server dan database memakai paket gratis: permintaan pertama bisa lambat, dan project Supabase gratis bisa dijeda jika lama tidak dipakai.
- Belum diuji: bukti transfer lewat server Vercel, pembacaan barcode dengan kamera sungguhan, TalkBack, dan HP Android fisik. Pengujian dilakukan di emulator.
