# Changelog

Semua perubahan penting pada proyek `bimofakot/android-core` dicatat di file ini.

Format mengikuti [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/), dan penomoran versi mengikuti [Semantic Versioning](https://semver.org/).

## [0.6.0] - 2027-01-02

### BREAKING CHANGE
- **`:core-update` — Hapus total *in-app install* (ADR-0006, menggantikan ADR-01 & ADR-02):** Menghapus langsung `ApkInstaller.kt`, `ApkVerifier.kt`, `SafeApkDownloader.kt`, dan `UpdateInstallReceiver.kt` (+ unit test terkait), izin `REQUEST_INSTALL_PACKAGES` & `<receiver>` di `core-update/src/main/AndroidManifest.xml`, serta keep rule `UpdateInstallReceiver` di `core-update/consumer-rules.pro`.
- **`:core-ui` (`UpdatePromptState` & `UpdateAvailableSheet`):** Menghapus state *in-app install* (`Downloading`, `Verifying`, `PermissionRequired`, `ReadyToInstall`) dan menyederhanakan `UpdateAvailableSheet` ke alur **buka di browser** (`onOpenReleasePageClick`, `onRetryClick`, `onDismiss`, opsional `onOpenChangelogClick`).

### Ditambahkan
- **`:core-update` (`UpdateChecker`):** Menambahkan flag multi-kanal `enableUpdateCheck: Boolean = true` dan hasil `UpdateCheckResult.Disabled` agar build F-Droid / Play Store dapat mematikan pengecekan pembaruan jaringan.

### Diubah
- **`:core-ui` (`strings.xml` ID/EN):** Mengubah label aksi utama menjadi *"Unduh di Browser"* / *"Download in Browser"* dan menghapus string *in-app install* yang tidak terpakai.
- **Konfigurasi Gradle:** Menghapus repo `maven("https://jitpack.io")` yang tidak terpakai dan menambahkan filter `content {}` pada `google()` di `settings.gradle.kts`, serta menyeragamkan gaya `[libraries]` di `gradle/libs.versions.toml` ke format `module = "..."`.
- **`:sample` & versi rilis:** Menaikkan `version` terpusat ke `0.6.0` dan `:sample` ke `versionCode = 4` / `versionName = "0.6.0"`.

### Dokumentasi
- Memperbarui `docs/adr/0001` & `0002` (*superseded*), merevisi `docs/adr/0006` (*open-in-browser* + `enableUpdateCheck`), serta menyinkronkan `AGENTS.md`, `README.md`, dan `docs/ROADMAP.md`.

[0.6.0]: https://github.com/bimofakot/android-core/compare/v0.5.2...v0.6.0

## [0.5.2] - 2026-12-28

### Diperbaiki
- **`:core-update` (`UpdateChecker`):** Menambahkan parameter `forceRefresh: Boolean = false` (default *backward-compatible*) untuk melewati pengiriman ETag pada pengecekan manual, serta mengevaluasi ulang `NotModified` (HTTP 304) terhadap `cachedReleaseJson` agar aplikasi konsumen tidak terjebak status *up-to-date* palsu.
- **`:core-update` (`VersionJsonParser`):** Menyelaraskan seluruh alias fallback `version.json` agar konsisten dengan `GitHubUpdateClient.parseVersionJsonFallback()` (ADR-05).
- **`:core-ui` (`BugReportForm` & `UpdateAvailableSheet`):** Merapikan tampilan tombol *disabled* (< 10 kata) di `BugReportForm` dan pemisah ukuran APK di `UpdateAvailableSheet`.

### Diubah
- **CI (`.github/workflows/ci.yml`):** Menghapus step duplikat `gradle/actions/wrapper-validation@v6` karena sudah dicakup oleh `gradle/actions/setup-gradle@v6` (PR #9).
- **Pemeliharaan Kode (`:core-update`):** Membersihkan 3 warning kompiler (`w:`) non-mendesak di `ApkInstaller.kt` dan `SafeApkDownloader.kt` (PR #8).
- **Versi rilis:** Menaikkan `version` terpusat di root `build.gradle.kts` ke `0.5.2`.

### Dokumentasi
- Menambahkan **`docs/adr/0001–0005`** (PR #6) serta **`docs/adr/0006-multi-channel-product-flavors.md`** dan **`docs/adr/0007-centralized-reusable-workflows.md`** (PR #7).

[0.5.2]: https://github.com/bimofakot/android-core/compare/v0.5.1...v0.5.2
[0.5.1]: https://github.com/bimofakot/android-core/compare/v0.5.0...v0.5.1
## [0.5.1] - 2026-12-22

### Diperbaiki
- **`:core-update` (`ApkVerifier` — ADR-02):** Membedakan `signingInfo.hasMultipleSigners()` pada API 28+ sehingga *multi-signer* wajib cocok penuh (bukan sekadar irisan), mendukung rotasi kunci APK Signature Scheme v3 lewat `signingCertificateHistory`, mencegah *downgrade* diam-diam dari *multi-signer* ke *single-signer*, serta mengekstrak `isSigningCertTrusted` untuk unit test deterministik.
- **`:core-network` (`GitHubUpdateClient` — ADR-04):** Menonaktifkan auto-redirect (`instanceFollowRedirects = false`) pada koneksi pengunduhan dan fallback `version.json`, lalu mengikuti redirect secara manual maksimal 5 hop dengan validasi HTTPS dan allowlist host GitHub di setiap hop.
- **`:core-network` (`GitHubUpdateClient` — ADR-05):** Menyatukan `parseVersionJsonFallback()` ke skema kanonik 8 field yang sama dengan `VersionJsonParser` di `:core-update`, sambil tetap mempertahankan alias fallback lama (`latestVersion`, `tag`, `version`, `tag_name`, `url`, `apkUrl`, `download_url`, `title`, `body`, `releaseNotes`, `published_at`, `apk_name`, `size`).
- **`:core-update` (`SafeApkDownloader`):** Memperketat validasi `isSafeFileName()` (menolak `"."`, string blank, dan null byte `\u0000`), memakai `FileSafeguards.resolveInside()` untuk membangun `partFile`/`finalFile`, mempersempit blok `catch` di `fetchExpectedSha256()`, serta menangani nilai balik `delete()`.

### Diubah
- **`:sample` & versi rilis:** Menaikkan `version` di root `build.gradle.kts` dan `versionName` di `sample/build.gradle.kts` ke `0.5.1` (beserta kenaikan `versionCode`).
- **CI (`.github/workflows/ci.yml`):** Menambahkan `paths-ignore` untuk `**/*.md` dan `docs/**`, memperbarui label `detekt` menjadi `0 baseline`, menambahkan tips `@dependabot rebase`, serta menambahkan blok `Warning Kompiler (Non-Mendesak)` siap *copy-paste* pada ringkasan CI hijau maupun gagal.

### Dokumentasi
- **`:core-update` (`ApkInstaller` — ADR-01):** Menjelaskan di KDoc bahwa `UPDATE_PACKAGES_WITHOUT_USER_ACTION` bersifat *opt-in* di manifest aplikasi konsumen dan jalur fallback `PendingUserAction` tetap wajib ditangani, serta mencatat perilaku `SharedFlow(replay = 0)` saat tidak ada collector aktif atau terjadi *process death*.

## [0.5.0] - 2026-12-21

### Added
- **`:core-update`**: Modul baru *UI-agnostic* untuk siklus *self-update* APK (`Sha256Verifier`, `ApkVerifier`, `VersionJsonParser`, `UpdateChecker`, `SafeApkDownloader`, `ApkInstaller`, `UpdateInstallReceiver`, dan `consumer-rules.pro`).
- **`:sample`**: Menambahkan dependensi `:core-update` dan `UpdatePromptMapper` sebagai contoh pemetaan `ReleaseUpdateInfo` ke `UpdatePromptState.Available`.

### Changed
- **CI (`.github/workflows/ci.yml`)**: Menjalankan `ktlint`, `detekt`, dan `unit-tests` dengan `continue-on-error: true` agar seluruh error tertangkap sekaligus, serta memperbarui ringkasan gagal untuk menampilkan semua tahap yang gagal.
- **Publish (`.github/workflows/publish-packages.yml`)**: Menambahkan publikasi `:core-update` ke GitHub Packages beserta ringkasan dan panduan debug-nya.
- Menaikkan versi terpusat di root `build.gradle.kts` ke `0.5.0` serta menyinkronkan `README.md` dan `docs/ROADMAP.md`.

[0.5.0]: https://github.com/bimofakot/android-core/compare/v0.4.4...v0.5.0

## [0.4.4] - 2026-12-21

### Added
- **`:core-common` — `LocaleFormatters`**: Menambahkan overload tanpa `Context` serta memastikan parameter `locale` dihormati pada pemformatan ukuran file dan persentase.
- **`:core-network`**: Menambahkan tipe error terstruktur pada `GitHubUpdateClient` (`UpdateCheckErrorReason`, `UpdateDownloadErrorReason`, serta properti `reason` pada `GitHubReleaseCheckResult.IncompleteRelease` & `NetworkError`) dan `BugReportRepository` (`BugReportValidationError`, `BugReportSubmitError`, `BugReportValidationResult.Invalid`, `BugReportSubmitOutcome.Failed`).

### Changed
- **`:core-network`**: Memecah tanggung jawab `BugReportRepository` menjadi komponen terpisah di paket `com.massbim.core.network.report`: `BugReportTransport` (`CloudflareWorkerBugReportTransport`), `BugReportAttachmentProcessor`, `BugReportPayloadBuilder`, `BugReportEmailIntentFactory`, dan `BugReportRepository`.
- **`:core-ui`**: Menetapkan kontrak KDoc pada `UpdatePromptState.versionTag` bahwa nilai versi harus tanpa prefix `"v"` (mis. `"0.5.0"`) karena resource string menambahkan prefix `"v"` secara langsung.

### Tests
- **`:core-common`**: Menambahkan unit test lintas locale pada `LocaleFormattersTest`.
- **`:core-network`**: Memperluas cakupan unit test pada `BugReportRepositoryTest` dan `UpdateUtilsTest`.
- **`:core-ui`**: Menambahkan 12 Compose UI test berbasis Robolectric (berjalan di JVM tanpa emulator) untuk `ChangelogCategoryBadge`, `ChangelogGreetingDialog`, `ChangelogTimeline`, `BugReportForm`, dan `UpdateAvailableSheet` sehingga total unit test `:core-ui` menjadi 26 dan seluruhnya lolos.

### Maintenance & Documentation
- Memperbarui `AGENTS.md`, `docs/ROADMAP.md`, dan `README.md`, serta menaikkan versi terpusat ke `0.4.4`.

[0.4.4]: https://github.com/bimofakot/android-core/compare/v0.4.3...v0.4.4

## [0.4.3] - 2026-12-20

### Added
- **`:core-ui`**: Menambahkan 14 unit test JVM untuk memverifikasi perilaku logika dan utilitas komponen UI.

### Changed
- **`:core-network`**: Membersihkan seluruh 55 temuan Detekt hingga 0 item di 4 file baseline (`Sha256SumsParser.kt`, `SemVerComparator.kt`, `GitHubUpdateClient.kt`, dan `BugReportRepository.kt`) tanpa mengubah kontrak API publik.

### Maintenance & Documentation
- Mengaudit `consumer-rules.pro` di seluruh modul (memastikan tanpa opsi global seperti `-repackageclasses`) serta mengonfirmasi kerapian penamaan folder `sample/`.
- Memperbarui infrastruktur CI, template PR (`.github/pull_request_template.md`), konfigurasi `.github/release.yml`, dan panduan kerja `AGENTS.md`.
- Menaikkan versi terpusat ke `0.4.3` dan memperbarui `docs/ROADMAP.md`, `README.md`, serta `CHANGELOG.md`.

[0.4.3]: https://github.com/bimofakot/android-core/compare/v0.4.2...v0.4.3

## [0.4.2] - 2026-12-19

### Added
- **`:core-common` — `FileSafeguards`**: Menambahkan helper `sanitizeFileName` dan `resolveInside` untuk perlindungan terhadap *path traversal*.
- **`:core-network` — `GitHubUpdateClient`**: Menambahkan fallback otomatis ke `releases/latest/download/version.json` saat GitHub REST API terkena batas (HTTP `403`/`429`), *allowlist* host HTTPS (`isAllowedHttpsUrl`), serta batas ukuran unduhan checksum (256 KB) dan APK (250 MB).
- **`:core-network` — `SemVerComparator`**: Menambahkan dukungan perbandingan suffix pre-release (`-alpha`, `-beta`, `-rc`) sesuai SemVer 2.0.
- **CI & Kualitas**: Mengaktifkan `detekt` dan `ktlint` di seluruh subproject serta menambah `:core-ui:testDebugUnitTest` di `.github/workflows/ci.yml`.

### Changed
- **`:core-common` — `CrashRecoveryManager`**: Memindahkan lokasi penyimpanan crash log dari `cacheDir` ke `noBackupFilesDir` agar tidak dibersihkan sistem, serta memperluas sanitasi path ke `/storage/...`, `content://...`, dan pesan `Caused by`.
- **`:core-network` — `BugReportRepository`**: Menggunakan `Bitmap.Config.RGB_565` saat kompresi JPEG untuk menghemat RAM, mematikan redirect pada request `POST` (`instanceFollowRedirects = false`), membatasi ukuran total payload JSON (2 MB), dan menjadikan `fileProviderAuthority` opsional di `BugReportConfig`.
- **`:sample`**: Menghubungkan `MainActivity` ke `MassbimTheme` dan `CrashReportDialog` agar R8 ikut memverifikasi `:core-ui`.

### Maintenance & Documentation
- Menaikkan versi terpusat ke `0.4.2` dan memperbarui `README.md` serta `CHANGELOG.md`.

[0.4.2]: https://github.com/bimofakot/android-core/compare/v0.4.1...v0.4.2

## [0.4.1] - 2026-12-19

### Added
- **Dual Publish (GitHub Packages Maven)**: Menambahkan workflow `.github/workflows/publish-packages.yml` untuk mempublikasikan artefak `:core-common`, `:core-network`, dan `:core-ui` ke GitHub Packages setiap GitHub Release diterbitkan (JitPack tetap menjadi jalur utama tanpa token untuk semua APK).

### Changed
- **Versi terpusat di root `build.gradle.kts`**: Mengatur `group` dan `version` sekali di blok `subprojects` agar seluruh modul selalu sinkron.
- **`:core-common`**: Menyeragamkan `compileSdk` ke API 37 `minorApiLevel = 2`.
- **`:core-ui`**: Mengubah dependensi `:core-common` dari `implementation` menjadi `api` karena `CrashRecoveryReport` diekspos pada API publik.

### Fixed
- **`:core-network`**: Menambahkan plugin `maven-publish`, `singleVariant("release")`, dan blok `publishing` agar modul terbit di JitPack & GitHub Packages.
- **`:core-network` — `BugReportRepository`**: Menangkap `IllegalArgumentException` dari validasi HTTPS di `submitReport` agar tidak menyebabkan crash.

### Maintenance & Documentation
- Memperbarui `README.md`, `CHANGELOG.md` (termasuk entri `v0.4.0`), dan `RELEASING.md`.

[0.4.1]: https://github.com/bimofakot/android-core/compare/v0.4.0...v0.4.1

## [0.4.0] - 2026-12-19

### Added
- **`:core-ui`**: Modul komponen UI Jetpack Compose Material 3 bersama (`resourcePrefix = "massbim_"`, `explicitApi()`, `consumer-rules.pro`, bilingual `values/` & `values-en/`).
  - `theme/`: `MassbimTheme`, `ThemeMode`, `MassbimShapes`, `MotionAndAccessibility`, `LocalMassbimSemanticColors`.
  - `components/`: `MassbimEmptyState`, `MassbimErrorState`, `MassbimShimmerBox`.
  - `update/`: `UpdatePromptState` & `UpdateAvailableSheet`.
  - `crash/`: `CrashReportDialog`.
  - `changelog/`: `ChangelogTimeline` & `ChangelogGreetingDialog`.
  - `report/`: `BugReportForm`.

[0.4.0]: [https://github.com/bimofakot/android-core/compare/v0.3.1...v0.4.0](https://github.com/bimofakot/android-core/compare/v0.3.1...v0.4.0)

## [0.3.1] - 2026-12-18

### Added
- **`:core-common` — `LocaleFormatters`**: Utilitas pemformatan ukuran file, persentase, dan kunci internal lintas aplikasi dengan `displayLocale` opsional (`id-ID` default, `Locale.ROOT` internal) (`com.massbim.core.common.util`).
- Unit test untuk `LocaleFormatters` (`LocaleFormattersTest`).

### Maintenance & Documentation
- Menambahkan `RELEASING.md` sebagai panduan dan template standar rilis.
- Menambahkan dan kemudian menyederhanakan `.github/release.yml` (rilis manual via `RELEASING.md`).

[0.3.1]: [https://github.com/bimofakot/android-core/compare/v0.3.0...v0.3.1](https://github.com/bimofakot/android-core/compare/v0.3.0...v0.3.1)

## [0.3.0] - 2026-12-18

### Added
- **`:core-common` — `suspendRunCatching`**: Helper coroutine aman yang melempar ulang `CancellationException` agar pembatalan *structured concurrency* tidak tertelan (`com.massbim.core.common.coroutine`).
- **`:core-common` — `FileSafeguards`**: Pembungkus operasi file (`ensureDirectoryExists`, `safeCreateNewFile`, `safeDelete`, `safeRename`, `safeDeleteRecursively`, `safeMoveFileOrDirectory`, `safeCopyAndVerify`) dengan nilai balik `Boolean` eksplisit untuk kepatuhan *Unused Return Value Checker* Kotlin 2.5.0 (`com.massbim.core.common.util`).
- Unit test untuk `FileSafeguards` (`FileSafeguardsTest`).

[0.3.0]: [https://github.com/bimofakot/android-core/compare/v0.2.0...v0.3.0](https://github.com/bimofakot/android-core/compare/v0.2.0...v0.3.0)

## [0.2.0] - 2026-12-18

### Added
- **`:core-network`**: Modul jaringan online-only murni `HttpURLConnection` tanpa OkHttp/Retrofit.
  - `BugReportRepository` & `CloudflareWorkerBugReportTransport` (format JSON ke Cloudflare Worker).
  - `SemVerComparator`, `Sha256SumsParser`, dan `GitHubUpdateClient` berbasis `org.json.JSONObject`.
- Unit test untuk utilitas update (`UpdateUtilsTest`).

[0.2.0]: [https://github.com/bimofakot/android-core/compare/v0.1.0...v0.2.0](https://github.com/bimofakot/android-core/compare/v0.1.0...v0.2.0)

## [0.1.0] - 2026-12-17

### Added
- **`:core-common`**: Rilis awal modul offline-only tanpa dependensi jaringan maupun Jetpack Compose.
  - `CrashRecoveryManager` (tangkap *uncaught exception* lokal ke `cacheDir/last_crash.txt`, sanitasi path).
- **`:sample`**: APK dummy pengujian internal & verifikasi R8 (`assembleDebug` / `assembleRelease`).

[0.1.0]: [https://github.com/bimofakot/android-core/releases/tag/v0.1.0](https://github.com/bimofakot/android-core/releases/tag/v0.1.0)
