# ADR-01: Izin `UPDATE_PACKAGES_WITHOUT_USER_ACTION` Opt-In di App Konsumen

- **Status:** Selesai (`v0.5.1`)
- **Konteks:** Manifest modul library `:core-update` otomatis di-merge ke seluruh aplikasi konsumen. Izin `android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION` bersifat sensitif dan hanya relevan untuk distribusi *sideload* non-Play Store yang benar-benar menginginkan *silent self-update* pada Android 12+ (API 31+).
- **Keputusan:** **Jangan** mendeklarasikan `UPDATE_PACKAGES_WITHOUT_USER_ACTION` di `core-update/src/main/AndroidManifest.xml` (prinsip *least privilege*).
- **Konsekuensi:**
  - `ApkInstaller.installApk()` tetap menyetel `setRequireUserAction(USER_ACTION_NOT_REQUIRED)` pada API 31+.
  - Tanpa izin *opt-in* di manifest aplikasi konsumen (dan selama `REQUEST_INSTALL_PACKAGES` belum aktif), sistem tetap menampilkan dialog konfirmasi melalui `STATUS_PENDING_USER_ACTION`.
  - KDoc `installResults` menegaskan perilaku `SharedFlow(replay = 0)` saat tidak ada *collector* aktif atau terjadi *process death*.
