# Changelog

Semua perubahan penting pada proyek `bimofakot/android-core` dicatat di file ini.

Format mengikuti [Keep a Changelog](https://keepachangelog.com/id-ID/1.1.0/), dan penomoran versi mengikuti [Semantic Versioning](https://semver.org/).

## [0.3.1] - 2026-12-18

### Added
- **`:core-common` — `LocaleFormatters`**: Utilitas pemformatan ukuran file, persentase, dan kunci internal lintas aplikasi dengan `displayLocale` opsional (`id-ID` default, `Locale.ROOT` internal) (`com.massbim.core.common.util`).
- Unit test untuk `LocaleFormatters` (`LocaleFormattersTest`).

### Maintenance & Documentation
- Menambahkan `RELEASING.md` sebagai panduan dan template standar rilis.
- Menambahkan dan kemudian menyederhanakan `.github/release.yml` (rilis manual via `RELEASING.md`).

[0.3.1]: https://github.com/bimofakot/android-core/compare/v0.3.0...v0.3.1

## [0.3.0] - 2026-12-18

### Added
- **`:core-common` — `suspendRunCatching`**: Helper coroutine aman yang melempar ulang `CancellationException` agar pembatalan *structured concurrency* tidak tertelan (`com.massbim.core.common.coroutine`).
- **`:core-common` — `FileSafeguards`**: Pembungkus operasi file (`ensureDirectoryExists`, `safeCreateNewFile`, `safeDelete`, `safeRename`, `safeDeleteRecursively`, `safeMoveFileOrDirectory`, `safeCopyAndVerify`) dengan nilai balik `Boolean` eksplisit untuk kepatuhan *Unused Return Value Checker* Kotlin 2.5.0 (`com.massbim.core.common.util`).
- Unit test untuk `FileSafeguards` (`FileSafeguardsTest`).

[0.3.0]: https://github.com/bimofakot/android-core/compare/v0.2.0...v0.3.0

## [0.2.0] - 2026-12-18

### Added
- **`:core-network`**: Modul jaringan online-only murni `HttpURLConnection` tanpa OkHttp/Retrofit.
  - `BugReportRepository` & `CloudflareWorkerBugReportTransport` (format JSON ke Cloudflare Worker).
  - `SemVerComparator`, `Sha256SumsParser`, dan `GitHubUpdateClient` berbasis `org.json.JSONObject`.
- Unit test untuk utilitas update (`UpdateUtilsTest`).

[0.2.0]: https://github.com/bimofakot/android-core/compare/v0.1.0...v0.2.0

## [0.1.0] - 2026-12-17

### Added
- **`:core-common`**: Rilis awal modul offline-only tanpa dependensi jaringan maupun Jetpack Compose.
  - `CrashRecoveryManager` (tangkap *uncaught exception* lokal ke `cacheDir/last_crash.txt`, sanitasi path).
- **`:sample`**: APK dummy pengujian internal & verifikasi R8 (`assembleDebug` / `assembleRelease`).

[0.1.0]: https://github.com/bimofakot/android-core/releases/tag/v0.1.0
