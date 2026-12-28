# ADR-0006: Pemisahan Multi-Kanal via Gradle `productFlavors`

- **Status:** Diterima
- **Tanggal:** 2026-12-28

## Konteks
Aplikasi dalam ekosistem Massbim Dev dapat dirilis ke beberapa kanal distribusi (`github`, `fdroid`, dan `play`). Google Play dan F-Droid memiliki aturan ketat terhadap izin `REQUEST_INSTALL_PACKAGES` serta mekanisme *in-app self-update*.

## Keputusan
Pemisahan antar kanal **wajib** dilakukan di level build menggunakan Gradle `productFlavors` dan pemisahan dependensi/sourceSet (`githubImplementation` untuk `:core-update`), disertai pengujian *merged manifest*. Runtime flag tidak boleh digunakan bila tetap menyelipkan izin pemasangan APK ke build F-Droid atau Play.

## Konsekuensi
- Build `fdroid` dan `play` bebas dari `REQUEST_INSTALL_PACKAGES` dan kode updater GitHub.
- Kanal `github` tetap dapat memakai `:core-update` secara penuh.
- Menggantikan usulan lama "Opsi B" (menghapus total *in-app install*).
