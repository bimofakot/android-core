# ADR-01: Izin `UPDATE_PACKAGES_WITHOUT_USER_ACTION` Opt-In di App Konsumen

- **Status:** Superseded oleh [`ADR-0006`](./0006-multi-channel-product-flavors.md) pada `v0.6.0` (histori `v0.5.1–v0.5.2`)
- **Konteks:** Pada `v0.5.1–v0.5.2`, modul `:core-update` menyediakan mekanisme *in-app install*. Izin `android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION` bersifat sensitif dan tidak dideklarasikan di manifest library.
- **Keputusan (v0.6.0):** Seluruh kode *in-app install* (`ApkInstaller`, `ApkVerifier`, `SafeApkDownloader`, `UpdateInstallReceiver`) beserta izin `REQUEST_INSTALL_PACKAGES` telah dihapus langsung di `v0.6.0`. Aplikasi konsumen kini menggunakan alur buka halaman rilis di browser.
