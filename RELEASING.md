# Panduan Rilis `bimofakot/android-core`

Selama masih menggunakan **JitPack (`v0.x`)**, pembuatan Git tag & GitHub Release dilakukan secara manual (tanpa `.github/workflows/release.yml`). Setelah GitHub Release dipublikasikan, JitPack akan mem-build otomatis dan workflow `.github/workflows/publish-packages.yml` akan menyalin artefak ke **GitHub Packages (Maven)**.

## Checklist Sebelum Rilis
1. Pastikan `version` terpusat di root `build.gradle.kts` (`subprojects { ... }`) sudah dinaikkan.
2. Perbarui `CHANGELOG.md` dan `README.md`.
3. Pastikan GitHub Actions (`CI`) pada branch `main` sudah **hijau**.
4. Buat GitHub Release baru dengan:
   - **Tag:** `v<major>.<minor>.<patch>`
   - **Target:** `main`
   - **Title:** `v<major>.<minor>.<patch>` *(pendek & bersih, tanpa sub-judul tambahan di body)*
5. Isi deskripsi menggunakan **Template Release Notes** di bawah ini.
6. Verifikasi build **hijau** di [JitPack](https://jitpack.io/#bimofakot/android-core) dan workflow **Publish GitHub Packages** di tab Actions.

## Template Release Notes
```markdown
## Added
- **`:nama-modul` — `NamaKomponen`**: Deskripsi singkat 1 baris (`package.lengkap`).

## Changed
- **`:nama-modul`**: Perubahan perilaku atau penyesuaian yang masih kompatibel (hapus bagian ini jika tidak ada).

## Fixed
- **`:nama-modul`**: Perbaikan bug atau warning (hapus bagian ini jika tidak ada).

## Maintenance & Documentation
- Ringkasan pembaruan dokumen, konfigurasi, atau dependensi (hapus bagian ini jika tidak ada).

## Compatibility & Integration
- **Sifat rilis:** `Additive (non-breaking)` / `Breaking change`
- **Koordinat JitPack (utama):**
  `implementation("com.github.bimofakot.android-core:<nama-modul>:vX.Y.Z")`

**Full Changelog**: https://github.com/bimofakot/android-core/compare/vPREV...vX.Y.Z
```
