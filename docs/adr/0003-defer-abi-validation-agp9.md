# ADR-03: Penundaan `abiValidation` pada AGP 9.x Built-in Kotlin

- **Status:** Ditunda (evaluasi ulang menuju `v1.0.0`)
- **Konteks:** Kotlin `2.5.0` menyediakan fitur `kotlin { abiValidation { ... } }`, tetapi AGP 9.x memakai Built-in Kotlin (`KotlinBaseApiPlugin`).
- **Keputusan:** Tunda pengaktifan `kotlin { abiValidation { ... } }` hingga upstream resmi mendukung AGP 9.x Built-in Kotlin, atau evaluasi alternatif teruji (mis. Metalava) menjelang `v1.0.0`.
- **Konsekuensi:**
  - Menghindari kegagalan konfigurasi *silent* di mana DSL `abiValidation` dan task `apiCheck`/`apiDump` tidak terdaftar (referensi: `Kotlin/binary-compatibility-validator#312`, YouTrack `KT-83410`, Google Issue Tracker `#470109449`).
  - Kontrak API publik sementara dijaga dengan `explicitApi()`, review PR, dan unit test.
