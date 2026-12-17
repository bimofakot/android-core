# android-core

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

1. Tambahkan repositori JitPack di `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("[https://jitpack.io](https://jitpack.io)")
    }
}
```

2. Tambahkan dependensi modul yang dibutuhkan di `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.bimofakot.android-core:core-common:v0.1.0")
}
```

## Lisensi

Dirilis di bawah lisensi [MIT](LICENSE).