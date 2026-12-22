# ADR-05: Skema Kanonik 8 Field `version.json` di `:core-network` dan `:core-update`

- **Status:** Selesai (`v0.5.1`)
- **Konteks:** Parser fallback `GitHubUpdateClient.parseVersionJsonFallback()` (`:core-network`) sebelumnya perlu disamakan dengan `VersionJsonParser` (`:core-update`) agar tidak terjadi perbedaan hasil *parsing* antar modul.
- **Keputusan:** Satukan `parseVersionJsonFallback()` ke skema kanonik 8 field yang sama dengan `VersionJsonParser`:
  `versionTag`, `releaseTitle`, `changelog`, `publishedAt`, `apkName`, `apkDownloadUrl`, `apkSizeBytes`, `sha256SumsUrl`.
- **Konsekuensi:**
  - Alias fallback lama (`latestVersion`, `tag`, `version`, `tag_name`, `url`, `apkUrl`, `download_url`, `title`, `body`, `releaseNotes` string/array, `published_at`, `apk_name`, `size`) tetap didukung untuk kompatibilitas mundur.
  - Seluruh aplikasi konsumen (`mass-void`, `mass-print`, `mass-pdf`) memiliki satu kontrak `version.json` yang konsisten.
