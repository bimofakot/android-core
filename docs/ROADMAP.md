# Roadmap `bimofakot/android-core`

Dokumen ini memetakan arah pengembangan **`android-core`** (100% Kotlin & Jetpack Compose Material 3, lisensi MIT) untuk ekosistem aplikasi Massbim Dev: `mass-print`, `mass-void`, `mass-pdf`, `AdHunter` (*offline-only*), serta proyek baru (termasuk rencana launcher).

Selama seri **`v0.x`**, perubahan mengikuti [Semantic Versioning](https://semver.org/) dengan strategi **dual publish**: **JitPack** sebagai jalur utama tanpa token untuk repositori publik (`com.github.bimofakot.android-core:<modul>:vX.Y.Z`) dan **GitHub Packages (Maven)** sebagai arsip sekunder melalui GitHub Actions (`GITHUB_TOKEN`).

**Standar Toolchain Acuan:** Gradle `9.9.4` · AGP `9.5.3` (Built-in Kotlin) · Kotlin `2.5.0` (`explicitApi()`) · Compose BOM `2026.12.00` · Coroutines `1.11.0` · `minSdk 26` · `targetSdk 37` · `compileSdk 37` (`minorApiLevel = 2`) · JDK `17`

---

## Ringkasan Fase

| Versi | Status | Fokus Utama |
| :--- | :--- | :--- |
| **`v0.1.0 – v0.4.1`** | Selesai | Fondasi modul (`:core-common`, `:core-network`, `:core-ui`, `:sample`), perbaikan publishing, dan *dual publish*. |
| **`v0.4.2`** | Selesai | Hardening keamanan dasar, kualitas CI (`ktlint` + `detekt`), dan baseline Detekt awal. |
| **`v0.4.3`** | Selesai | Pembersihan 55 temuan Detekt hingga 0, 14 unit test JVM `:core-ui`, audit `consumer-rules.pro`, dan kerapian `sample/`. |
| **`v0.4.4`** | Selesai | Refactor API publik (`BugReportRepository`, error terstruktur `:core-network`, locale `LocaleFormatters`), kontrak `versionTag`, & Compose UI test `:core-ui`. |
| **`v0.5.0`** | Selesai | Modul baru `:core-update` (*UI-agnostic*) untuk siklus *self-update* APK. |
| **`v0.6.0`** | Terencana | Pilot integrasi nyata ke 1 aplikasi (`v0.6.x`), lalu migrasi ke seluruh ekosistem. |
| **`v1.0.0`** | Target Stabil | Penguncian kontrak API (`abiValidation`), dokumentasi publik, dan standar integrasi lintas repo. |

---

## Riwayat Rilis Singkat (`v0.1.0 – v0.4.1`)

- **`v0.1.0 – v0.4.0` (Selesai):**
  - `:core-common` (*offline-only*, aman untuk `AdHunter`): `CrashRecoveryManager`, `suspendRunCatching`, `FileSafeguards`, dan `LocaleFormatters`.
  - `:core-network` (*online-only*, murni `HttpURLConnection` & `org.json.JSONObject` tanpa OkHttp/Retrofit/`kotlinx.serialization`): `BugReportRepository`, `CloudflareWorkerBugReportTransport`, `SemVerComparator`, `Sha256SumsParser`, dan `GitHubUpdateClient`.
  - `:core-ui` (Compose Material 3, bilingual `values/` & `values-en/`, `resourcePrefix = "massbim_"`): `MassbimTheme`, `ThemeMode`, komponen state, `UpdateAvailableSheet`, `CrashReportDialog`, `ChangelogTimeline`, `ChangelogGreetingDialog`, dan `BugReportForm`.
  - `:sample` (aplikasi uji internal & verifikasi R8), CI dasar, dan Dependabot.
- **`v0.4.1` (Selesai — Hijau di JitPack & GitHub Packages):**
  - Menambahkan `maven-publish` dan `singleVariant("release")` di `:core-network`.
  - Mengubah dependensi `:core-ui` ke `api(project(":core-common"))` (karena mengekspos `CrashRecoveryReport`).
  - Menangkap `IllegalArgumentException` dari validasi HTTPS di `BugReportRepository.submitReport`.
  - Memusatkan `group` & `version` di root `build.gradle.kts`, menyeragamkan `compileSdk 37` (`minorApiLevel = 2`), menyiapkan `.github/workflows/publish-packages.yml`, serta menyinkronkan `README.md`, `CHANGELOG.md` (termasuk `0.4.0`), dan `RELEASING.md`.

---

## `v0.4.2` — Hardening, Kualitas CI & Penyelesaian Detekt

**Status saat ini:** Selesai — CI hijau dan seluruh 55 temuan Detekt pada baseline awal telah dibersihkan hingga 0 pada `v0.4.3`.

**Cakupan perubahan:**
- Mengaktifkan `detekt` dan `ktlint` di seluruh subproject serta `.github/workflows/ci.yml`, dan menghubungkan `:core-ui` ke `:sample` (uji R8).
- **`:core-common`:** menyimpan crash log di `noBackupFilesDir`, memperluas sanitasi `/storage/...`, `content://`, dan pesan *cause* di `CrashRecoveryManager`; menambahkan `sanitizeFileName`, `resolveInside` (proteksi *path traversal*), dan memperjelas nilai balik `safeDelete` di `FileSafeguards`.
- **`:core-network`:** kompresi gambar `RGB_565`, `instanceFollowRedirects = false` untuk request POST, batas payload JSON 2 MB, dan `fileProviderAuthority` opsional di `BugReportRepository`; fallback `version.json` saat HTTP 403/429, *allowlist* host HTTPS (`github.com`, `*.githubusercontent.com`), serta batas ukuran unduhan di `GitHubUpdateClient`; dukungan perbandingan pre-release SemVer 2.0 (`-alpha`, `-beta`, `-rc`) di `SemVerComparator`.

**Checklist penyelesaian `v0.4.2`:**
- [x] `ktlintCheck` lolos di CI (commit `e8c0584`).
- [x] Menambahkan *Detekt baseline* sementara untuk 55 temuan lama di 4 file `:core-network` (tanpa membungkam temuan baru):
  - `BugReportRepository.kt` (`MagicNumber`, `LongMethod`, `CyclomaticComplexMethod`, `ReturnCount`, `MaxLineLength`)
  - `GitHubUpdateClient.kt` (`MaxLineLength`, `CyclomaticComplexMethod`, `LongMethod`, `MagicNumber`, `TooGenericExceptionCaught`, `ReturnCount`, `ComplexCondition`, `LoopWithTooManyJumpStatements`)
  - `SemVerComparator.kt` (`CyclomaticComplexMethod`, `ReturnCount`, `StringShouldBeRawString`)
  - `Sha256SumsParser.kt` (`ReturnCount`, `LoopWithTooManyJumpStatements`)
- [x] Memastikan seluruh task CI di `main` hijau (`ktlintCheck`, `detekt`, unit test, `:sample:assembleDebug`, `:sample:assembleRelease`).
- [x] Memperbarui dokumentasi rilis, menerbitkan GitHub Release `v0.4.2`, dan memverifikasi build hijau di JitPack serta GitHub Packages.

---

## `v0.4.3` — Pembersihan Detekt, Unit Test `:core-ui` & Audit Rilis

Menyelesaikan temuan audit dan utang teknis **tanpa mengubah kontrak API publik**:

- [x] Membersihkan seluruh 55 temuan Detekt hingga 0 item di 4 file baseline `:core-network`:
  1. `Sha256SumsParser.kt` & `SemVerComparator.kt`
  2. `GitHubUpdateClient.kt` (pecah helper parsing/unduhan, ganti tangkapan *exception* generik, hilangkan *magic number*)
  3. `BugReportRepository.kt` (ekstrak konstanta batas ukuran/HTTP/cooldown, pisahkan validasi dan kompresi)
- [x] Menambahkan 14 unit test JVM untuk `:core-ui`.
- [x] Mengaudit `consumer-rules.pro` di seluruh modul (bebas opsi global seperti `-repackageclasses`).
- [x] Mengonfirmasi kerapian penamaan folder `sample/` (`com/massbim/sample/`).

---

## `v0.4.4` — Refactor API Publik & Compose UI Test

Seluruh item refactor API publik, kontrak KDoc `versionTag` (tanpa prefix `v`), dan Compose UI test `:core-ui` telah selesai:

- [x] Memisahkan tanggung jawab di `BugReportRepository` (jaringan, kompresi gambar, dan pembuatan intent email).
- [x] Mengembalikan tipe error terstruktur dari `:core-network` agar UI dapat memetakan pesan sesuai bahasa (ID/EN).
- [x] Menambahkan fleksibilitas dukungan locale di luar `id-ID` pada `LocaleFormatters`.
- [x] Menambahkan Compose UI test untuk `:core-ui` (Robolectric di JVM, tanpa emulator).

---

## `v0.5.0` — Modul Baru `:core-update` (*UI-Agnostic*)

Menyatukan siklus *self-update* APK ke dalam modul khusus (`online` + API sistem Android, hanya bergantung pada `:core-network` dan `:core-common`, tanpa `:core-ui` dan tanpa `WorkManager` — menyediakan `suspend` API yang siap dipanggil dari `CoroutineWorker` aplikasi):

- [x] Pengecekan versi via GitHub REST API, `ETag`, dan skema kanonik `version.json` + alias fallback (`VersionJsonParser`, `UpdateChecker`).
- [x] `Sha256Verifier` berbasis `MessageDigest` (melengkapi `Sha256SumsParser`).
- [x] Verifikasi *package name*, `versionCode`, dan sertifikat penandatangan APK sebelum pemasangan (`ApkVerifier`).
- [x] Pola unduh aman ke file sementara `.part`, lalu *rename* setelah lolos verifikasi (`SafeApkDownloader`).
- [x] Integrasi `PackageInstaller` session dan `BroadcastReceiver` (`ApkInstaller`, `UpdateInstallReceiver`) *(catatan Android 11: dialog konfirmasi pemasangan sistem tetap muncul pada setiap pembaruan)*.
- [x] Kelengkapan `consumer-rules.pro` untuk `:core-update`.
- [x] Contoh pemetaan `ReleaseUpdateInfo` → `UpdatePromptState.Available` di `:sample` (`UpdatePromptMapper`) yang menormalisasi `versionTag` (tanpa prefix `v`) dengan `SemVerComparator.normalizeVersionTag`, sesuai kontrak KDoc `UpdatePromptState.versionTag`.

---

## `v0.6.0` — Pilot Integrasi Ekosistem Massbim Dev

Integrasi nyata dilakukan **sebelum** mengunci API di `v1.0.0`. Pada tahap ini, aplikasi konsumen juga dimigrasikan dari koordinat lama (`com.github.bimofakot:android-core:v0.1.0`) ke koordinat multi-modul (`com.github.bimofakot.android-core:<modul>:vX.Y.Z`).

- [ ] **Tahap 1 — Pilot (1 Aplikasi):** Integrasikan ke satu aplikasi terlebih dahulu (`mass-print` atau rencana launcher baru). Catat dan selesaikan seluruh gesekan API, tema, dan alur pada rilis `v0.6.x`.
- [ ] **Tahap 2 — Migrasi Penuh:** Terapkan ke seluruh aplikasi ekosistem:
  - `mass-void`
  - `mass-pdf`
  - `AdHunter` *(tetap offline-only: hanya memakai `:core-common` dan/atau `:core-ui`, tanpa `:core-network` maupun `:core-update`)*

---

## `v1.0.0` — Stabilisasi API & `abiValidation`

Dirilis setelah seluruh aplikasi ekosistem berjalan stabil tanpa perubahan besar pada kontrak API:

- [ ] Mengaktifkan `abiValidation` (`.api` check bawaan Kotlin `2.5.0`) untuk menjaga stabilitas API publik lintas aplikasi.
- [ ] Melengkapi KDoc pada seluruh API publik di semua modul.
- [ ] Opsional: menambahkan Compose Preview Screenshot Testing.
- [ ] Menyusun checklist dan template integrasi lintas repositori (termasuk evaluasi *convention plugins* dan *reusable workflow* GitHub Actions).

---

## Pasca-`v1.0.0` (Kandidat)

- Evaluasi migrasi distribusi ke **Maven Central** sebagai alternatif publik tanpa token selain JitPack.
- Kandidat modul tambahan:
  - `:core-settings` — penyimpanan preferensi (DataStore) seperti `ThemeMode` dan bahasa.
  - `:core-testing` — utilitas pengujian bersama lintas aplikasi.

---

## Referensi Proyek

- Panduan instalasi & daftar modul: [`README.md`](../README.md)
- Riwayat perubahan: [`CHANGELOG.md`](../CHANGELOG.md)
- Prosedur & checklist rilis: [`RELEASING.md`](../RELEASING.md)