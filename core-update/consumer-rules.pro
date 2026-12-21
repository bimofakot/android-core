# Aturan ProGuard untuk konsumen modul :core-update.
# Pertahankan receiver instalasi APK agar tidak dihapus oleh R8 saat shrinking.
-keep class com.massbim.core.update.UpdateInstallReceiver { *; }
