# Panduan Rilis `bimofakot/android-core`

Selama masih menggunakan **JitPack (`v0.x`)**, rilis dilakukan secara manual tanpa workflow `.github/workflows/release.yml` — cukup buat Git tag / GitHub Release lalu JitPack akan mem-build otomatis.

## Checklist Sebelum Rilis
1. Pastikan `version` pada modul yang berubah di `build.gradle.kts` sudah dinaikkan.
2. Pastikan GitHub Actions (`CI`) pada branch `main` sudah **hijau**.
3. Buat GitHub Release baru dengan:
   - **Tag:** `v<major>.<minor>.<patch>`
   - **Target:** `main`
   - **Title:** `v<major>.<minor>.<patch>` *(pendek & bersih)*
4. Verifikasi build hijau di `https://jitpack.io/#bimofakot/android-core`.

## Template Release Notes
````markdown
## Added
- **`:nama-modul` — `NamaKomponen`**: Deskripsi singkat 1 baris (`package.lengkap`).

## Changed
- **`:nama-modul`**: Perubahan perilaku yang masih kompatibel (hapus jika tidak ada).

## Fixed
- **`:nama-modul`**: Perbaikan bug atau warning (hapus jika tidak ada).

## Compatibility & Integration
- **Sifat rilis:** `Additive (non-breaking)` / `Breaking change`
- **Koordinat JitPack:**
  ```kotlin
  implementation("com.github.bimofakot.android-core:<nama-modul>:vX.Y.Z")
  ``` 
````
