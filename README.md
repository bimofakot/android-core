# android-core

[![JitPack](https://jitpack.io/v/bimofakot/android-core.svg)](https://jitpack.io/#bimofakot/android-core)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![API](https://img.shields.io/badge/API-26%2B-brightgreen.svg)](https://developer.android.com/about/versions/oreo/android-8.0)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg)](https://kotlinlang.org)

Kumpulan modul inti Android (**Kotlin & Jetpack Compose Material 3**) yang digunakan bersama pada ekosistem aplikasi Massbim Dev (`mass-void`, `mass-print`, `mass-pdf`, dan `AdHunter`).

## Daftar Modul

| Modul | Status | Sifat | Keterangan |
| :--- | :--- | :--- | :--- |
| `:core-common` | `v0.1.0` | Offline-only | Utilitas inti tanpa dependensi jaringan/Compose (`CrashRecoveryManager`). Aman untuk aplikasi offline seperti `AdHunter`. |
| `:core-network` | *Planned* (`v0.2.0`) | Online | Pelaporan bug & pengecekan pembaruan (`BugReportRepository`, `UpdateChecker`). |
| `:core-ui` | *Planned* | UI | Tema & komponen Jetpack Compose Material 3 bersama. |

## Standar Teknis

- **Gradle:** `9.9.4`
- **AGP:** `9.5.3` (Built-in Kotlin)
- **Kotlin:** `2.5.0`
- **SDK:** `minSdk 26` / `targetSdk 37` / `compileSdk 37`
- **JDK:** `17`

## Cara Pemasangan (JitPack)

1. Tambahkan repositori JitPack di `settings.gradle.kts` (dengan *content filtering* agar Gradle hanya mencari grup library ini ke JitPack):

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.bimofakot.android-core")
            }
        }
    }
}
```

2. Tambahkan dependensi modul yang dibutuhkan di `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.bimofakot.android-core:core-common:v0.1.0")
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
val report = CrashRecoveryManager.readPendingCrashReport(cacheDir)
if (report != null) {
    // Tampilkan dialog / tawarkan kirim laporan bug
    CrashRecoveryManager.clearPendingCrashReport(cacheDir)
}
```

## Lisensi

Dirilis di bawah lisensi [MIT](LICENSE).
