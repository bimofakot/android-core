# ADR-04: Validasi Redirect Manual di `GitHubUpdateClient`

- **Status:** Selesai (`v0.5.1`)
- **Konteks:** Pengunduhan metadata dan berkas APK dari GitHub Releases sering melewati HTTP redirect (`301`/`302`/`303`/`307`/`308`). Redirect otomatis dari `HttpURLConnection` tidak memvalidasi ulang skema HTTPS maupun *allowlist* host di setiap hop.
- **Keputusan:** Gunakan `instanceFollowRedirects = false` dan lakukan *follow redirect* manual melalui `openValidatedConnection()` dengan batas maksimal **5 hop**.
- **Konsekuensi:**
  - Setiap hop redirect di-resolve terhadap URL sebelumnya dan wajib lolos `isAllowedHttpsUrl()` (HTTPS + *allowlist* host GitHub: `github.com`, `api.github.com`, `*.githubusercontent.com`).
  - Redirect menuju HTTP biasa atau host di luar *allowlist* langsung ditolak.
