# AyaGo
Aplikasi Android offline: ayat Al-Quran, terjemahan, dan tafsir saat layar HP dibuka.

## Membuat APK
1. Upload seluruh isi folder ini ke repository GitHub (termasuk folder `.github`).
2. Buka tab **Actions**, tunggu "Build APK" selesai.
3. Unduh **AyaGo-apk**, ekstrak, lalu pasang di HP.

Data Quran diunduh saat build dan dimasukkan ke APK, jadi aplikasi tidak butuh internet.
Untuk build di Android Studio, jalankan dulu `python3 tools/fetch_data.py`.

## Di HP
Aktifkan tombol utama dan beri izin "Tampil di atas aplikasi lain".
Xiaomi/Oppo/Vivo: aktifkan juga Autostart, izin pop-up di latar belakang, dan matikan penghemat baterai untuk aplikasi ini.
HP harus memakai kunci layar (minimal geser).

## Sumber
Teks dan terjemahan: alquran.cloud. Font: Amiri Quran (OFL).
Cocokkan teks dengan mushaf resmi (misalnya Quran Kemenag) sebelum disebarluaskan.

## Sumber tafsir
Kemenag ringkas dan lengkap: github.com/gadingnst/quran-api. Jalalain: alquran.cloud.
