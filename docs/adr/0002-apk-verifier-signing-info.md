# ADR-02: Strategi Verifikasi Sertifikat APK di `ApkVerifier` (API 28–37)

- **Status:** Selesai (`v0.5.1`)
- **Konteks:** Verifikasi tanda tangan APK kandidat harus tetap kompatibel dengan bug AOSP `#243324820` pada Android 13 sekaligus akurat untuk skenario *multi-signer* dan rotasi kunci APK Signature Scheme v3.
- **Keputusan:** Pertahankan kombinasi flag `PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES` pada API 28+, dan bedakan secara eksplisit nilai `signingInfo.hasMultipleSigners()`.
- **Konsekuensi:**
  - Jika `hasMultipleSigners() == true`: baca `apkContentsSigners`; wajib cocok penuh (bukan sekadar irisan satu sertifikat).
  - Jika `hasMultipleSigners() == false`: gunakan `signingCertificateHistory` (dengan fallback `apkContentsSigners` jika kosong) untuk mendukung *proof-of-rotation* v3 sekaligus mencegah *downgrade* diam-diam dari *multi-signer* ke *single-signer*.
  - Implementasi tetap ringkas dan lolos aturan Detekt `ReturnCount`.
