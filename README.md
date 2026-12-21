# android-core

[![JitPack](https://jitpack.io/v/bimofakot/android-core.svg)](https://jitpack.io/#bimofakot/android-core)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![API](https://img.shields.io/badge/API-26%2B-brightgreen.svg)](https://developer.android.com/about/versions/oreo/android-8.0)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg)](https://kotlinlang.org)

Kumpulan modul inti Android (**Kotlin & Jetpack Compose Material 3**) yang digunakan bersama pada ekosistem aplikasi Massbim Dev (`mass-void`, `mass-print`, `mass-pdf`, `AdHunter`, dan proyek baru).

## Daftar Modul

| Modul | Status | Sifat | Keterangan |
| :--- | :--- | :--- | :--- |
| `:core-common` | `v0.5.0` | Offline-only | Utilitas inti tanpa dependensi jaringan/Compose (`CrashRecoveryManager`, `suspendRunCatching`, `FileSafeguards`, `LocaleFormatters`). Aman untuk aplikasi offline seperti `AdHunter`. |
| `:core-network` | `v0.5.0` | Online-only | Pelaporan bug & pengecekan pembaruan murni `HttpURLConnection` tanpa OkHttp/Retrofit (`BugReportRepository`, `SemVerComparator`, `Sha256SumsParser`, `GitHubUpdateClient`). |
| `:core-ui` | `v0.5.0` | UI (Compose M3) | Tema & komponen Jetpack Compose Material 3 bersama (`MassbimTheme`, `UpdateAvailableSheet`, `CrashReportDialog`, `ChangelogTimeline`, `BugReportForm`) dengan `resourcePrefix = "massbim_"` dan bilingual ID/EN. |
| `:core-update` | `v0.5.0` | Online-only (*UI-agnostic*) | Siklus *self-update* APK (*suspend* API siap `CoroutineWorker`): `UpdateChecker`, `VersionJsonParser`, `SafeApkDownloader`, `Sha256Verifier`, `ApkVerifier`, `ApkInstaller`, dan `UpdateInstallReceiver`. |
| `:sample` | Internal | APK Dummy | Smoke test & uji R8 (`assembleDebug` / `assembleRelease`) untuk `:core-common`, `:core-network`, `:core-ui`, dan `:core-update` sebelum rilis tag. |

## Standar Teknis

- **Gradle:** `9.9.4`
- **AGP:** `9.5.3` (Built-in Kotlin)
- **Kotlin:** `2.5.0` (`explicitApi()` aktif)
- **Compose BOM:** `2026.12.00` (Material 3)
- **Coroutines:** `1.11.0`
- **SDK:** `minSdk 26` / `targetSdk 37` / `compileSdk 37` (`minorApiLevel = 2`)
- **JDK:** `17`

## Distribusi & Cara Pemasangan

Repository ini menerapkan **Dual Publish** mulai `v0.4.1`:
- **JitPack (Utama — direkomendasikan):** Digunakan oleh seluruh aplikasi Massbim Dev karena tidak memerlukan token untuk repo `Public`.
- **GitHub Packages Maven (Sekunder):** Cerminan/arsip rilis di tab *Packages* profil GitHub (mewajibkan `PAT` `read:packages`).

1. Tambahkan repositori JitPack di `settings.gradle.kts` (dengan *content filtering*):

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.bimofakot")
                includeGroup("com.github.bimofakot.android-core")
            }
        }
    }
}
```

2. Tambahkan dependensi modul yang dibutuhkan di `build.gradle.kts` (selalu gunakan versi spesifik, hindari `+`, `latest`, atau `SNAPSHOT`):

```kotlin
dependencies {
    // Offline-only (aman untuk semua aplikasi, termasuk AdHunter)
    implementation("com.github.bimofakot.android-core:core-common:v0.5.0")

    // Online-only (untuk Bug Report & Update Checker)
    implementation("com.github.bimofakot.android-core:core-network:v0.5.0")

    // UI Compose Material 3 bersama (bilingual ID/EN)
    implementation("com.github.bimofakot.android-core:core-ui:v0.5.0")

    // Self-update APK (online-only, UI-agnostic)
    implementation("com.github.bimofakot.android-core:core-update:v0.5.0")
}
```

## Contoh Pemakaian Singkat (`:core-common`)

Pasang `CrashRecoveryManager` di `Application.onCreate()` (atau di `MainActivity` sebelum UI utama):

```kotlin
import com.massbim.core.common.crash.CrashRecoveryManager

CrashRecoveryManager.install(
    context = this,
    appName = "MassPrint",
    versionName = BuildConfig.VERSION_NAME,
    versionCode = BuildConfig.VERSION_CODE,
)
```

Pada peluncuran berikutnya, cek apakah ada laporan *crash* yang tersimpan:

```kotlin
val report = CrashRecoveryManager.readPendingCrashReport(noBackupFilesDir)
if (report != null) {
    // Tampilkan dialog / tawarkan kirim laporan bug
    CrashRecoveryManager.clearPendingCrashReport(noBackupFilesDir)
}
```

## Alur Rilis

Panduan checklist dan template standar *Release Notes* tersedia di [`RELEASING.md`](RELEASING.md).

## Lisensi

Dirilis di bawah lisensi [MIT](LICENSE).
