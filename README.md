# iOS 26 Stack Widgets (Android, tanpa KWGT)

Aplikasi Android native yang menyediakan **widget bertumpuk (stack) ala iOS 26** untuk layar utama.
Tidak perlu KWGT / Kustom: widget langsung muncul di daftar widget launcher.
Visual memakai aset dari paket `wg_ios26` (jam, cuaca, catatan, baterai, dll.).

## Fitur
- 2 widget: **Kecil (2×2)** dan **Lebar (4×2)**, ukurannya bisa diubah.
- **Geser atas/bawah** pada widget untuk berganti kartu (StackView bawaan Android, seperti Smart Stack iOS).
- 8 kartu: Jam (analog), Kalender, Cuaca, Baterai, Catatan, Foto, Google, Musik.
- Pilih kartu mana yang aktif dan atur urutannya di aplikasi.
- Mode terang/gelap otomatis mengikuti sistem.
- Cuaca dari [Open-Meteo](https://open-meteo.com) (gratis, tanpa API key, tanpa izin lokasi — cari kota di aplikasi).
- Ketuk kartu untuk membuka aplikasi terkait (jam, kalender, baterai, pencarian, pemutar musik).

## Cara memakai
1. Install APK (lihat bagian *Build*).
2. Buka aplikasi **iOS 26 Widgets**, atur kartu, kota, catatan, dan foto.
3. Tekan lama layar utama → **Widget** → **iOS 26 Widgets** → tarik ke layar. (Atau tekan tombol "Tambah ke layar utama" di aplikasi.)
4. Geser pada widget untuk berpindah kartu.

## Build
### Lewat GitHub Actions (tanpa Android Studio)
1. Push repo ini ke GitHub.
2. Tab **Actions** → workflow **Build APK** (jalan otomatis setiap push) → unduh artifact `ios26-widgets`.
3. Untuk rilis: `git tag v1.0.0 && git push --tags` → APK terlampir di halaman Releases.

### Lokal
Butuh JDK 17 dan Android SDK (API 34).
```
./gradlew assembleRelease
# hasil: app/build/outputs/apk/release/app-release.apk
```
Atau buka folder ini di Android Studio dan tekan Run.

## Struktur
```
app/src/main/
  assets/Widgets/        aset PNG dari paket wg_ios26
  java/com/ios26/widgets/
    CardRenderer.kt      menggambar tiap kartu ke bitmap (pakai aset)
    StackService.kt      pemasok kartu untuk StackView
    WidgetProviders.kt   provider widget kecil/lebar + penjadwal per menit
    Weather.kt           klien Open-Meteo + pemetaan kode cuaca -> ikon
    MainActivity.kt      layar pengaturan
```

## Menambah kartu baru
1. Tambah entri di `enum Card` (`Cards.kt`).
2. Tambah fungsi `drawXxx` di `CardRenderer.kt` dan panggil di `render()`.
3. (Opsional) atur aplikasi tujuan ketukan di `LaunchActivity.kt`.

## Catatan
- Widget Android tidak bisa memakai animasi/blur real-time seperti iOS; kartu digambar sebagai gambar dan disegarkan tiap menit (jam) / 15–30 menit (lainnya). Launcher/OEM tertentu bisa menunda alarm saat hemat baterai.
- Jika launcher kamu tidak menumpuk (jarang), kartu tetap bisa digeser lewat StackView.
- Aset visual berasal dari paket widget buatan pihak lain ("Modified by ShinPou传说"); pastikan kamu berhak mendistribusikannya sebelum menjadikan repo publik.
