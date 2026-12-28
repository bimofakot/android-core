# ADR-0007: Reusable Workflows CI/Release Terpusat (`bimofakot/.github`)

- **Status:** Diterima
- **Tanggal:** 2026-12-28

## Konteks
Mengelola file `ci.yml` dan `release.yml` secara terpisah di setiap repo aplikasi konsumen berisiko menyebabkan perbedaan versi action, format Job Summary, dan konfigurasi keamanan.

## Keputusan
Seluruh CI dan rilis aplikasi konsumen dipusatkan melalui reusable workflows (`workflow_call`) di repositori `bimofakot/.github` dengan prinsip keamanan *supply-chain*:
1. Pin `uses:` ke commit SHA penuh yang immutable (bukan `@main`).
2. Hindari `secrets: inherit`; oper *named secrets* `SIGNING_*` secara eksplisit.
3. Gunakan `permissions:` minimal (`contents: read` sebagai default).
4. Pindahkan seluruh input dan ekspresi GitHub ke blok `env:` untuk mencegah *script injection*.

## Konsekuensi
- Rilis, tag, APK, dan secret tetap berada di masing-masing repositori aplikasi.
- Pembaruan standar CI cukup dilakukan di satu repositori pusat lalu di-bump SHA-nya di konsumen.
