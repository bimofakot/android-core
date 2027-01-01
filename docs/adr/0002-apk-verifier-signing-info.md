# ADR-02: Strategi Verifikasi Sertifikat APK di `ApkVerifier` (API 28–37)

- **Status:** Superseded oleh [`ADR-0006`](./0006-multi-channel-product-flavors.md) pada `v0.6.0` (histori `v0.5.1–v0.5.2`)
- **Konteks:** Pada `v0.5.1–v0.5.2`, `ApkVerifier` menangani verifikasi *multi-signer* dan rotasi kunci APK Signature Scheme v3 sebelum instalasi *in-app*.
- **Keputusan (v0.6.0):** `ApkVerifier` dihapus langsung bersama seluruh alur *in-app install* di `v0.6.0`. Verifikasi integritas instalasi APK kini ditangani langsung oleh OS Android saat pengguna memasang APK yang diunduh lewat browser dari GitHub Releases.
