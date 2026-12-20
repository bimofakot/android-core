# AGENTS.md — `bimofakot/android-core`

Panduan kerja untuk seluruh agen coding di repositori `bimofakot/android-core` (Massbim Dev, MIT). Instruksi eksplisit user selalu mengalahkan file ini.
> Referensi: [`README.md`](./README.md) | [`docs/ROADMAP.md`](./docs/ROADMAP.md) | [`CHANGELOG.md`](./CHANGELOG.md) | [`RELEASING.md`](./RELEASING.md)

## 1. Verify Commands (Run from Repo Root)
```bash
# Verifikasi penuh (harus hijau sebelum rilis / selesai tugas besar)
./gradlew ktlintCheck detekt :core-common:testDebugUnitTest :core-network:testDebugUnitTest :core-ui:testDebugUnitTest :sample:assembleDebug :sample:assembleRelease --stacktrace

# Auto-format ktlint & cek per modul
./gradlew ktlintFormat && ./gradlew ktlintCheck
./gradlew :core-network:detekt --stacktrace

# Cek publish Maven lokal
./gradlew publishToMavenLocal
```
- Di Windows PowerShell gunakan `.\gradlew` dengan `JAVA_HOME` JDK 17. Jika RAM terbatas, jalankan `.\gradlew --stop` setelah selesai.
- **PC lokal RAM terbatas (~8 GB):** Jangan wajibkan menjalankan full build atau `:sample:assembleRelease` secara lokal. Verifikasi penuh dilakukan via commit & push ke branch PR melalui GitHub Actions (`.github/workflows/ci.yml`). Jika CI gagal, gunakan blok `📋 Konteks Ringkas (Siap Copy-Paste ke Agent)` dari Job Summary GitHub Actions. Daftar perintah `./gradlew` di atas tetap dipertahankan sebagai referensi CI dan pengecekan selektif.
- Toolchain: AGP 9+ memakai **Built-in Kotlin** (jangan pasang `org.jetbrains.kotlin.android` / `kotlin-android`). Versi dependency terpusat di `gradle/libs.versions.toml` dan `version` di `subprojects` root `build.gradle.kts`.

## 2. Module Boundaries & Dependency Rules
- **`:core-common` (Offline-only):** Hanya `kotlinx-coroutines-core`. Dilarang menambah dependensi jaringan atau Compose.
- **`:core-network` (Online-only):** Murni `HttpURLConnection`, `org.json`, `androidx.core`, `androidx.exifinterface`, dan coroutines. Dilarang menambah OkHttp, Retrofit, atau `kotlinx-serialization`. Wajib punya `maven-publish` + `singleVariant("release")`.
- **`:core-ui` (Compose M3):** Wajib `api(project(":core-common"))` (bukan `implementation`) karena mengekspos `CrashRecoveryReport`. `resourcePrefix = "massbim_"`, bilingual `values/` (ID) & `values-en/` (EN). Semua `@Composable` publik wajib *stateless* (*state hoisting*) dengan parameter `modifier: Modifier = Modifier` — tanpa `Context`, `Intent`, `FileProvider`, `BuildConfig`, `ViewModel`, `Repository`, atau teks/warna brand hardcoded.
- **`:sample`:** Smoke test & verifikasi R8 (`assembleRelease`); harus tetap memakai semua modul library aktif.
- **Konsumen `AdHunter`:** Tetap 100% offline; hanya boleh bergantung pada `:core-common` (opsional `:core-ui`), jangan pernah menarik `:core-network` atau modul online lain.

## 3. Code & Security Conventions (Non-Obvious)
- **`explicitApi()` wajib di semua modul library:** Semua deklarasi & return type publik harus eksplisit.
- **Coroutines:** Helper `suspend` (seperti `suspendRunCatching`) wajib melempar ulang `CancellationException`.
- **`CrashRecoveryManager` (`:core-common`):** Simpan log di `noBackupFilesDir` (bukan `cacheDir`); sanitasi `/data/user/N/...`, `/storage/...`, `content://...`, dan pesan `cause`.
- **`FileSafeguards` (`:core-common`):** Kembalikan `Boolean` eksplisit (Unused Return Value Checker Kotlin 2.5+); pertahankan proteksi path traversal (`sanitizeFileName`, `resolveInside`).
- **Komponen `com.massbim.core.network.report` (`:core-network`):** Terpisah menjadi `BugReportTransport` (`CloudflareWorkerBugReportTransport`), `BugReportAttachmentProcessor`, `BugReportPayloadBuilder`, `BugReportEmailIntentFactory`, dan `BugReportRepository`. Wajib pertahankan: HTTPS, `instanceFollowRedirects = false` untuk `POST`, timeout `8_000`/`12_000` ms, `useCaches = false`, pembacaan respons maks `500` karakter, batas JSON `2 MB`, pemotongan field teks (`appName` 40, `category` 60, `message` 4.000, `replyEmail` 120, `deviceInfo` 2.000, `crashLog` 8.000), kompresi JPEG `Bitmap.Config.RGB_565` (maks 1080px, 500 KiB, 3 foto, rotasi EXIF), tangkap `IOException`/`SecurityException`/`IllegalArgumentException`, fallback email pada HTTP 429, serta `fileProviderAuthority` opsional.
- **`GitHubUpdateClient` & `SemVerComparator` (`:core-network`):** Pertahankan ETag (`If-None-Match`), fallback `version.json` pada HTTP 403/429, allowlist host HTTPS (`github.com`, `api.github.com`, `*.githubusercontent.com`), batas checksum `256 KiB` & APK `250 MiB`, serta SemVer 2.0 pre-release.
- **R8 / ProGuard:** Jangan menambah opsi global (mis. `-repackageclasses`) di `consumer-rules.pro` (ditolak AGP 9).
- **Linter:** `.editorconfig` mengecualikan `@Composable` dari aturan penamaan fungsi ktlint. Jangan matikan Detekt global atau memakai `@Suppress` massal.

## 4. Hard Constraints (Do Not / Ask First)
- **Perlu izin user sebelum:** Mengubah kontrak/signature API publik, mengubah `gradle/libs.versions.toml` atau dependensi modul, membuat modul baru, mengubah aturan/threshold Detekt, atau menjalankan `git push` ke `main` / membuat tag rilis. (`git push` ke branch kerja/PR untuk memicu verifikasi CI diperbolehkan jika menjadi bagian dari instruksi tugas.)
- **Dilarang keras:**
  - Membuat `.github/workflows/release.yml` (rilis Git tag `vX.Y.Z` & GitHub Release dibuat manual dari `main`).
  - Menimpa/memindahkan tag rilis yang sudah terbit atau backfill `v0.1.0`–`v0.4.0` ke GitHub Packages.
  - Hardcode token/PAT (kredensial GitHub Packages hanya via `GITHUB_ACTOR`/`GITHUB_TOKEN` atau `gpr.user`/`gpr.key` lokal).
  - Mengubah `worker.js` Cloudflare Worker dari repo ini tanpa perintah eksplisit.
  - Mengubah versi action CI (`actions/checkout@v7`, `actions/setup-java@v6`, `gradle/actions/setup-gradle@v6`, `gradle/actions/wrapper-validation@v6`) tanpa persetujuan.
- **Sinkronisasi dokumen:** Perubahan perilaku publik/versi harus sinkron dengan `CHANGELOG.md`, `README.md`, `RELEASING.md`, dan `docs/ROADMAP.md`.