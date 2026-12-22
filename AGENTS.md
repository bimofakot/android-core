# AGENTS.md — `bimofakot/android-core`

Panduan kerja lintas agen AI di repositori `bimofakot/android-core` (Massbim Dev, MIT). Instruksi eksplisit user selalu mengalahkan file ini.
> Referensi: [`README.md`](./README.md) | [`docs/ROADMAP.md`](./docs/ROADMAP.md) | [`CHANGELOG.md`](./CHANGELOG.md) | [`RELEASING.md`](./RELEASING.md) | [`docs/adr/`](./docs/adr/)

## 1. Verify Commands (Run from Repo Root)
```bash
# Verifikasi penuh (CI GitHub Actions — harus hijau sebelum merge/rilis)
./gradlew ktlintCheck detekt :core-common:testDebugUnitTest :core-network:testDebugUnitTest :core-ui:testDebugUnitTest :core-update:testDebugUnitTest :sample:assembleDebug :sample:assembleRelease --continue --stacktrace

# Auto-format ktlint & cek per modul (selektif lokal)
./gradlew ktlintFormat && ./gradlew ktlintCheck
./gradlew :core-update:detekt :core-update:testDebugUnitTest --continue --no-daemon

# Cek publish Maven lokal
./gradlew publishToMavenLocal
```
- Di Windows PowerShell gunakan `.\gradlew` dengan `JAVA_HOME` JDK 17. Jika RAM terbatas, jalankan `.\gradlew --stop` setelah selesai.
- **PC lokal RAM terbatas (~8 GB) — CI-First:** Jangan wajibkan full build atau `:sample:assembleRelease` secara lokal. Andalkan GitHub Actions (`.github/workflows/ci.yml`) via branch PR. Jika CI gagal, gunakan blok `Konteks Ringkas` dari Job Summary; simpan log lokal di `D:\Android-App\temp\<nama-repo>\`.
- **Toolchain:** Gradle `9.9.4` · AGP `9.5.3` (**Built-in Kotlin**, jangan pasang `org.jetbrains.kotlin.android`) · Kotlin `2.5.0` (`explicitApi()`) · Compose BOM `2026.12.00` · Coroutines `1.11.0` · `minSdk 26` · `compileSdk`/`targetSdk 37` (`minorApiLevel = 2`) · JDK `17`. Versi dependency terpusat di `gradle/libs.versions.toml` dan `version` di root `build.gradle.kts`.

## 2. Module Boundaries & Dependency Rules
- **Prinsip *opt-in*:** Setiap aplikasi konsumen hanya menarik modul yang benar-benar dibutuhkan.
- **`:core-common` (Offline-only):** Hanya `kotlinx-coroutines-core`. Dilarang menambah dependensi jaringan atau Compose.
- **`:core-network` (Online-only):** Murni `HttpURLConnection`, `org.json`, `androidx.core`, `androidx.exifinterface`, dan coroutines. Dilarang menambah OkHttp, Retrofit, atau `kotlinx-serialization`. Wajib `maven-publish` + `singleVariant("release")`.
- **`:core-ui` (Compose M3):** Wajib `api(project(":core-common"))`, `resourcePrefix = "massbim_"`, bilingual `values/` (ID) & `values-en/` (EN). Semua `@Composable` publik wajib *stateless* + `modifier: Modifier = Modifier` — tanpa `Context`, `Intent`, `FileProvider`, `BuildConfig`, `ViewModel`, `Repository`, atau teks/warna brand *hardcoded*.
- **`:core-update` (UI-agnostic):** `api(project(":core-network"))`, `implementation(project(":core-common"))`, tanpa `:core-ui` dan tanpa `WorkManager` (sediakan `suspend` API siap panggil dari `CoroutineWorker`). Jangan deklarasikan `UPDATE_PACKAGES_WITHOUT_USER_ACTION` di manifest library (*opt-in* di app konsumen, lihat ADR-01).
- **`:sample`:** Smoke test & verifikasi R8 (`assembleRelease`); wajib memakai semua modul library aktif.
- **Konsumen `AdHunter`:** Wajib 100% *offline-only* (`0 INTERNET`, `0 REQUEST_INSTALL_PACKAGES`; hanya `:core-common`, opsional `:core-ui`).

## 3. Code & Security Conventions (Non-Obvious)
- **`explicitApi()` wajib di semua modul library:** Semua deklarasi & return type publik harus eksplisit.
- **Coroutines:** Helper `suspend` (seperti `suspendRunCatching`) wajib melempar ulang `CancellationException`.
- **`CrashRecoveryManager` (`:core-common`):** Simpan log di `noBackupFilesDir`; sanitasi `/data/user/N/...`, `/storage/...`, `content://...`, dan pesan `cause`.
- **`FileSafeguards` (`:core-common`):** Kembalikan `Boolean` eksplisit (Unused Return Value Checker Kotlin 2.5+); pertahankan `sanitizeFileName` dan `resolveInside`.
- **`:core-network` (`report` & `update`):** Pertahankan HTTPS, `instanceFollowRedirects = false` (termasuk redirect manual maks 5 hop + allowlist host GitHub di `GitHubUpdateClient`, ADR-04), skema kanonik 8 field `version.json` + alias fallback (ADR-05), fallback email HTTP 429, serta `fileProviderAuthority` opsional. *(Rincian konstanta batas ukuran/karakter/timeout mengacu ke KDoc & unit test modul terkait.)*
- **`ApkVerifier` & `ApkInstaller` (`:core-update`):** Bedakan `signingInfo.hasMultipleSigners()` pada API 28+ (cocok penuh multi-signer vs rotasi kunci v3, cegah *downgrade* multi→single; ADR-02). Pertahankan `STATUS_PENDING_USER_ACTION` dan catatan `SharedFlow(replay = 0)` di KDoc `installResults`.
- **R8 / ProGuard:** Jangan tambah opsi global (mis. `-repackageclasses`) di `consumer-rules.pro` (ditolak AGP 9).
- **ABI Validation:** Ditunda hingga AGP 9.x Built-in Kotlin mendukung upstream (ADR-03).
- **Linter:** `.editorconfig` mengecualikan `@Composable` dari aturan penamaan fungsi ktlint. Jangan matikan Detekt global atau memakai `@Suppress` massal.

## 4. Git, AI Studio & Hard Constraints
- **Strategi Git (Badge `Verified`):** Commit lokal dengan `git commit -S` pada branch fitur, lalu merge via **`Create a merge commit`** di GitHub Web.
- **Alur Google AI Studio (bila dipakai):** Gunakan **Export ZIP → ekstrak → hapus `.aistudio/` & *managed signingConfig* → commit per konteks dengan `git commit -S` ke branch baru → PR** (jangan push langsung ke `main`).
- **Perlu izin user sebelum:** Mengubah API publik, `gradle/libs.versions.toml`/dependensi, menambah modul baru, mengubah aturan Detekt, mengubah versi action CI, mengubah `worker.js`, `git push` ke `main`, atau membuat tag rilis.
- **Dilarang keras:**
  - Membuat `.github/workflows/release.yml` (rilis tag manual via `RELEASING.md`).
  - Menimpa tag rilis lama atau *backfill* `v0.1.0–v0.4.0` ke GitHub Packages.
  - *Hardcode* token/PAT (GitHub Packages hanya via `GITHUB_ACTOR`/`GITHUB_TOKEN` atau `gpr.user`/`gpr.key` lokal).
- **Sinkronisasi dokumen:** Perubahan perilaku publik/versi wajib sinkron dengan `CHANGELOG.md`, `README.md`, `RELEASING.md`, dan `docs/ROADMAP.md`.
