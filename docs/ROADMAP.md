# Roadmap `bimofakot/android-core`

Dokumen ini memetakan arah pengembangan **`android-core`** (100% Kotlin & Jetpack Compose Material 3, lisensi MIT) untuk ekosistem aplikasi Massbim Dev: `mass-print`, `mass-void`, `mass-pdf`, `AdHunter` (*offline-only*), serta proyek baru (termasuk rencana launcher).

Selama seri **`v0.x`**, perubahan mengikuti [Semantic Versioning](https://semver.org/) dengan strategi **dual publish**: **JitPack** sebagai jalur utama tanpa token untuk repositori publik (`com.github.bimofakot.android-core:<modul>:vX.Y.Z`) dan **GitHub Packages (Maven)** sebagai arsip sekunder melalui GitHub Actions (`GITHUB_TOKEN`, `--no-parallel`). Repo konsumen wajib menyertakan filter `includeGroup("com.github.bimofakot")` dan `includeGroup("com.github.bimofakot.android-core")`.

**Standar Toolchain Acuan:** Gradle `9.9.4` · AGP `9.5.3` (Built-in Kotlin) · Kotlin `2.5.0` (`explicitApi()`) · Compose BOM `2026.12.00` · Coroutines `1.11.0` · `minSdk 26` · `targetSdk 37` · `compileSdk 37` (`minorApiLevel = 2`) · JDK `17` *(sebagian CI konsumen memakai JDK 21 untuk Job Summary)*

---

## Ringkasan Fase

| Versi | Status | Fokus Utama |
| :--- | :--- | :--- |
| **`v0.1.0 – v0.4.1`** | Selesai | Fondasi modul (`:core-common`, `:core-network`, `:core-ui`, `:sample`), perbaikan publishing, dan *dual publish*. |
| **`v0.4.2`** | Selesai | Hardening keamanan dasar, kualitas CI (`ktlint` + `detekt`), dan baseline Detekt awal. |
| **`v0.4.3`** | Selesai | Pembersihan 55 temuan Detekt hingga 0, 14 unit test JVM `:core-ui`, audit `consumer-rules.pro`, dan kerapian `sample/`. |
| **`v0.4.4`** | Selesai | Refactor API publik (`BugReportRepository`, error terstruktur `:core-network`, locale `LocaleFormatters`), kontrak `versionTag`, & Compose UI test `:core-ui`. |
| **`v0.5.0`** | Selesai | Modul baru `:core-update` (*UI-agnostic*) + rollout selesai ke 4 aplikasi ekosistem (Fase 0–4). |
| **`v0.5.1`** | Selesai | Hardening keamanan & konsistensi (`ApkVerifier`, `SafeApkDownloader`, `GitHubUpdateClient`, `ApkInstaller`) sesuai ADR-01, ADR-02, ADR-04, dan ADR-05. |
| **`v0.5.2`** | Selesai | `forceRefresh` & evaluasi ulang HTTP 304 (`UpdateChecker`), sinkronisasi alias `version.json`, polish `:core-ui`, pembersihan 3 warning `:core-update`, hapus duplikat `wrapper-validation@v6`, serta `docs/adr/0001–0007`. |
| **`v0.6.0`** | Aktif (Branch ini) | Hapus *in-app install*, alur *open-in-browser* + `enableUpdateCheck` (revisi ADR-06), perapian `settings.gradle.kts` & `libs.versions.toml`, lalu migrasi ke-4 app konsumen. |
| **`v0.7.0 – v0.9.0`** | Terencana (Opsional) | Evaluasi *shared convention plugin*, `:core-settings`, `detekt 2.0` GA, dukungan `abiValidation` (ADR-03), dan *distribution flavor* (sideload vs Google Play). |
| **`v1.0.0`** | Target Stabil | Penguncian kontrak API (`abiValidation` / Metalava), KDoc 100%, stabilitas 4 app, dan evaluasi publikasi ke **Maven Central** (Sonatype Central Publishing Portal). |

---

## Prinsip Modul & *Hard Constraints*

`android-core` bersifat **modular & *opt-in*** — aplikasi hanya memanggil modul yang benar-benar dibutuhkan:

- **`:core-common`** (*offline-only*, aman untuk `AdHunter`): `CrashRecoveryManager`, `suspendRunCatching`, `FileSafeguards`, dan `LocaleFormatters`.
- **`:core-network`** (*online-only*, murni `HttpURLConnection` & `org.json.JSONObject` tanpa OkHttp/Retrofit/`kotlinx.serialization`): `BugReportRepository`, `CloudflareWorkerBugReportTransport`, `SemVerComparator`, `Sha256SumsParser`, dan `GitHubUpdateClient`.
- **`:core-ui`** (Compose Material 3, *stateless*, bilingual `values/` & `values-en/`, `resourcePrefix = "massbim_"`, `api(project(":core-common"))`).
- **`:core-update`** (*UI-agnostic*, `api(project(":core-network"))`, `implementation(project(":core-common"))`, tanpa `:core-ui` dan tanpa `WorkManager` — menyediakan `suspend` API siap panggil dari `CoroutineWorker`).
- **`:sample`** (smoke test & uji R8 `assembleDebug` / `assembleRelease`).

**Larangan Keras:**
- `AdHunter` wajib tetap **100% *offline-only*** (`0 INTERNET`, `0 REQUEST_INSTALL_PACKAGES`; hanya `:core-common`, opsional `:core-ui`).
- Tanpa `-repackageclasses` di `consumer-rules.pro` (ditolak AGP 9).
- Tanpa `.github/workflows/release.yml` di `android-core` (rilis tag manual via `RELEASING.md`).
- Tanpa menimpa tag rilis lama, tanpa *backfill* `v0.1.0–v0.4.0` ke GitHub Packages, dan tanpa *hardcode* token/PAT.

---

## Ringkasan Keputusan Arsitektur (ADR)

| ADR | Status | Keputusan Inti |
| :--- | :--- | :--- |
| **ADR-01** | Superseded (`v0.6.0`) | Tidak mendeklarasikan `UPDATE_PACKAGES_WITHOUT_USER_ACTION` di manifest `:core-update` (*opt-in* di app konsumen). KDoc `ApkInstaller.installApk()` & `installResults` (`SharedFlow(replay = 0)`) diperjelas. |
| **ADR-02** | Superseded (`v0.6.0`) | `ApkVerifier` mempertahankan `GET_SIGNING_CERTIFICATES or GET_SIGNATURES` (API 28+) dan membedakan `hasMultipleSigners()` (cocok penuh multi-signer vs rotasi kunci v3 `signingCertificateHistory`; mencegah *downgrade* multi→single). |
| **ADR-03** | Ditunda | Tunda `kotlin { abiValidation { ... } }` hingga AGP 9.x Built-in Kotlin mendukung upstream (`KT-83410`, Issue `#470109449`, BCV `#312`). Evaluasi ulang atau pakai alternatif (Metalava) menjelang `v1.0.0`. |
| **ADR-04** | Selesai (`v0.5.1`) | `GitHubUpdateClient` memakai `instanceFollowRedirects = false` dan memvalidasi redirect manual maks 5 hop (HTTPS + *allowlist* host GitHub) di setiap hop. |
| **ADR-05** | Selesai (`v0.5.1`) | `GitHubUpdateClient.parseVersionJsonFallback()` disatukan ke skema kanonik 8 field yang sama dengan `VersionJsonParser` (`:core-update`) sambil mempertahankan alias fallback lama. |
| **ADR-06** | Direvisi (`v0.6.0`) | Pemisahan kanal rilis (`github` / `fdroid` / `play`) di level build melalui Gradle `productFlavors` + `githubImplementation` untuk `:core-update` dan tes *merged manifest*. |
| **ADR-07** | Selesai (`v0.5.2`) | Pemusatan CI/Release aplikasi konsumen lewat *reusable workflows* di `bimofakot/.github` (pin full commit SHA, named secrets eksplisit tanpa `secrets: inherit`, anti *script injection* via `env:`). |

---

## Alur Kerja Hybrid & Standar Kualitas Ekosistem

- **CI-First (PC RAM 8 GB):** Gunakan GitHub Actions sebagai runner utama untuk `ktlintCheck`, `detekt`, unit test, dan build R8. Log lokal disimpan di `D:\Android-App\temp\<nama-repo>\`.
- **Strategi Git Solo Dev (Badge `Verified`):** Selalu commit lokal dengan `git commit -S` pada branch fitur, lalu merge di GitHub Web dengan **`Create a merge commit`**.
- **Penggunaan Google AI Studio (Opsional):** Hanya sebagai alat bantu *prototyping* / edit kode cepat — **bukan** sumber validasi akhir. Validasi nyata wajib lewat **GitHub Release & uji langsung di perangkat fisik**. Untuk menjaga badge `Verified` dan mencegah artefak internal masuk ke `main`: **Export ZIP → ekstrak → hapus `.aistudio/` & *managed signingConfig* → commit per konteks dengan `git commit -S` ke branch baru → PR**.
- **Standar Android 17 (API 37) & UX Lintas App:**
  - Kepatuhan **Certificate Transparency (CT)** default, izin `ACCESS_LOCAL_NETWORK`, native libs `.so` *read-only*, dan adaptasi layar besar (`sw >= 600dp`, tanpa mengandalkan *opt-out* orientasi).
  - Edge-to-edge + `WindowInsets`, *reduce motion*, *predictive back*, target sentuh minimal `48.dp`, *contextual permission rationale*, dan *tabular numerals* (`tnum`) untuk angka dinamis.

---

## Riwayat Rilis (`v0.1.0 – v0.5.2`)

- **`v0.1.0 – v0.4.1` (Selesai):** Fondasi `:core-common`, `:core-network`, `:core-ui`, `:sample`, `maven-publish`, `api(project(":core-common"))` di `:core-ui`, pemusatan `group`/`version`, serta *dual publish* (JitPack + GitHub Packages).
- **`v0.4.2 – v0.4.3` (Selesai):** Aktivasi `ktlint`/`detekt`, hardening dasar, pembersihan 55 temuan Detekt hingga 0, 14 unit test JVM `:core-ui`, audit `consumer-rules.pro`, dan kerapian `sample/`.
- **`v0.4.4` (Selesai):** Pemisahan tanggung jawab `BugReportRepository`, error terstruktur `:core-network`, fleksibilitas locale `LocaleFormatters`, kontrak KDoc `versionTag`, dan Compose UI test `:core-ui` (Robolectric).
- **`v0.5.0` (Selesai):** Modul baru `:core-update` (`VersionJsonParser`, `UpdateChecker`, `Sha256Verifier`, `ApkVerifier`, `SafeApkDownloader`, `ApkInstaller`, `UpdateInstallReceiver`, `UpdatePromptMapper` di `:sample`) dan **rollout selesai ke 4 aplikasi konsumen**:
  - `mass-void` — Fase 1 ✅ (`core-common` + `core-update:v0.5.0`)
  - `mass-print` — Fase 2 ✅ (`core-common` + `core-update:v0.5.0`, `version.json` 8 field)
  - `mass-pdf` — Fase 3 ✅ (`core-common:v0.5.0`, `version.properties`, `version.json` 8 field)
  - `AdHunter` — Fase 4 ✅ (**100% *offline-only***, `core-common:v0.5.0`, tanpa `version.json`)
- **`v0.5.1` (Selesai — PR #5, JitPack, GitHub Packages & SonarQube Hijau):**
  - Hardening `GitHubUpdateClient` (ADR-04/05), `SafeApkDownloader` + `SafeApkDownloaderTest` (`FileSafeguards.resolveInside`, validasi `"."`/blank/`\u0000`, `deleteQuietly`, persempit `catch`), `ApkVerifier` (ADR-02 + lolos Detekt `ReturnCount`), dan KDoc `ApkInstaller` (ADR-01 + `SharedFlow(replay = 0)`).
  - Bump versi `0.5.1` di root `build.gradle.kts` & `sample/build.gradle.kts` (+ kenaikan `versionCode`), `CHANGELOG.md`, dan `.github/pull_request_template.md`.
  - Pembaruan `.github/workflows/ci.yml`: `paths-ignore` (`**/*.md`, `docs/**`), label `detekt` `0 baseline`, tips `@dependabot rebase`, dan blok `Warning Kompiler (Non-Mendesak)`.

---

## `v0.6.x` — Upgrade Ekosistem ke `v0.5.2` & Perapian Teknis

Seluruh 4 aplikasi konsumen sudah memakai `v0.5.0`; tahap `v0.6.x` berfokus pada kenaikan ke **`v0.5.2`**, perapian teknis, dan validasi perangkat fisik API 33–37:

- [ ] **`mass-void`:** Upgrade dari `v0.5.1` → `v0.5.2` dan lepas *workaround* HTTP 304 lokal di `AppUpdateCoordinator.kt`.
- [ ] **`mass-print`:** Upgrade ke `v0.5.2`, tinjau adopsi penuh `:core-update` (cek `.updater.InstallStatusReceiver` lokal), dan evaluasi kebutuhan `values-en/`.
- [ ] **`mass-pdf`:** Upgrade ke `v0.5.2` dan evaluasi penggantian updater internal Retrofit/OkHttp/Moshi dengan `:core-update`.
- [ ] **`AdHunter`:** Upgrade khusus **`:core-common:v0.5.2`** (*tetap 100% offline-only*, tanpa `:core-network` maupun `:core-update`).
- [ ] *(Minor `android-core`)* Evaluasi migrasi deprecation `rememberModalBottomSheetState` di `UpdateAvailableSheet.kt:69` (`:core-ui`) setelah signature Compose BOM `2026.12.00` diverifikasi. *(3 warning di `ApkInstaller.kt` & `SafeApkDownloader.kt` sudah selesai di PR #8.)*

---

## `v0.7.0 – v0.9.0` — Evolusi Arsitektur (Opsional)

- [ ] Evaluasi *shared convention plugin* / *version catalog* terpusat lintas repo.
- [ ] Evaluasi modul opsional **`:core-settings`** (DataStore untuk persistensi `ThemeMode.storageKey` dan bahasa).
- [ ] Pantau rilis stabil `detekt 2.0` (ganti `2.0.0-alpha.8` bila sudah GA).
- [ ] Pantau dukungan `abiValidation` di AGP 9.x Built-in Kotlin (ADR-03) atau evaluasi alternatif Metalava.
- [ ] Evaluasi ***distribution flavor*** (GitHub *sideload* vs Google Play tanpa `:core-update` / `REQUEST_INSTALL_PACKAGES`).
- [ ] Evaluasi pembersihan `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` seiring rilis stabil Material 3 Expressive (`1.5.0`).

---

## `v1.0.0` — Rilis Stabil Publik

- [ ] Aktifkan ABI / *public API compatibility check* (*blocking*) sesuai tooling yang mendukung AGP 9+.
- [ ] Lengkapi KDoc publik 100% di seluruh 4 modul (`:core-common`, `:core-network`, `:core-ui`, `:core-update`).
- [ ] Pastikan ke-4 aplikasi konsumen berjalan stabil pada `android-core:v1.0.0` (sesuai batasan *offline-only* `AdHunter`).
- [ ] Opsional: tambahkan Compose Preview Screenshot Testing.
- [ ] Finalisasi panduan integrasi/migrasi & evaluasi publikasi ke **Maven Central** melalui **Sonatype Central Publishing Portal** (menggantikan OSSRH; JitPack tetap didukung sebagai kanal alternatif).

---

## Referensi Proyek

- Panduan instalasi & daftar modul: [`README.md`](../README.md)
- Riwayat perubahan: [`CHANGELOG.md`](../CHANGELOG.md)
- Prosedur & checklist rilis: [`RELEASING.md`](../RELEASING.md)
- Konstitusi agen AI: [`AGENTS.md`](../AGENTS.md)
