# ADR-0006: Pemisahan Multi-Kanal & Alur Pembaruan Open-in-Browser (`v0.6.0`)

- **Status:** Diterima (direvisi untuk `v0.6.0`)
- **Tanggal:** 2027-01-02

## Konteks
Aplikasi dalam ekosistem Massbim Dev dapat dirilis ke beberapa kanal distribusi (`github`, `fdroid`, dan `play`). Google Play dan F-Droid membatasi izin `REQUEST_INSTALL_PACKAGES` serta mekanisme *in-app self-update*.

## Keputusan
1. **Hapus total *in-app install* di `android-core:v0.6.0`:** Tidak ada `ApkInstaller`, `ApkVerifier`, `SafeApkDownloader`, `UpdateInstallReceiver`, maupun izin `REQUEST_INSTALL_PACKAGES` / `UPDATE_PACKAGES_WITHOUT_USER_ACTION` di modul `:core-update`.
2. **Alur update baru (*open-in-browser*):** Pengecekan pembaruan tetap melalui GitHub Releases / fallback `version.json` (`UpdateChecker`), lalu mengarahkan pengguna membuka halaman rilis atau tautan unduhan di browser (dengan validasi allowlist HTTPS `github.com` / `*.githubusercontent.com`).
3. **Flag multi-kanal `enableUpdateCheck: Boolean`:** Default `true` untuk build GitHub Releases, dan `false` untuk build F-Droid / Play Store agar panggilan jaringan pengecekan otomatis dimatikan. Bila dirilis lintas kanal (`github`, `fdroid`, `play`), tetap pisahkan lewat Gradle `productFlavors` disertai tes *merged manifest*.

## Konsekuensi
- Menggantikan `ADR-01` dan `ADR-02` mulai `v0.6.0`.
- `:core-update` menjadi jauh lebih ringan dan bebas izin pemasangan APK.
- Perubahan bersifat *breaking change* selama seri `0.x`; seluruh aplikasi konsumen wajib beradaptasi saat upgrade ke `v0.6.0`.
