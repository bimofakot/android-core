package com.massbim.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Hasil akhir atau status lanjutan dari sesi instalasi APK melalui [PackageInstaller].
 */
public sealed interface UpdateInstallResult {
    /**
     * Sistem memerlukan konfirmasi pengguna sebelum melanjutkan instalasi.
     *
     * @property sessionId ID sesi [PackageInstaller] terkait.
     * @property confirmIntent [Intent] dari sistem untuk menampilkan dialog konfirmasi instalasi.
     */
    public data class PendingUserAction(public val sessionId: Int, public val confirmIntent: Intent) :
        UpdateInstallResult

    /**
     * Instalasi APK berhasil diselesaikan.
     *
     * @property sessionId ID sesi [PackageInstaller] terkait.
     */
    public data class Success(public val sessionId: Int) : UpdateInstallResult

    /**
     * Instalasi APK gagal atau dibatalkan.
     *
     * @property sessionId ID sesi [PackageInstaller] terkait.
     * @property status Kode status dari [PackageInstaller.EXTRA_STATUS].
     * @property message Pesan kesalahan opsional dari sistem.
     */
    public data class Failure(public val sessionId: Int, public val status: Int, public val message: String?) :
        UpdateInstallResult
}

/**
 * Hasil awal saat memulai sesi instalasi APK melalui [ApkInstaller.installApk].
 */
public sealed interface InstallSessionStartResult {
    /**
     * Sesi instalasi berhasil dibuat dan di-commit ke [PackageInstaller].
     *
     * @property sessionId ID sesi [PackageInstaller] yang dimulai.
     */
    public data class Started(public val sessionId: Int) : InstallSessionStartResult

    /**
     * Aplikasi belum memiliki izin untuk memasang paket dari sumber tidak dikenal.
     */
    public data object PermissionRequired : InstallSessionStartResult

    /**
     * Gagal memulai sesi instalasi APK.
     *
     * @property message Pesan penjelasan kegagalan.
     * @property cause Pengecualian penyebab kegagalan jika ada.
     */
    public data class Failed(public val message: String, public val cause: Throwable? = null) :
        InstallSessionStartResult
}

/**
 * Utilitas untuk memulai instalasi APK menggunakan [PackageInstaller] dan menyalurkan hasilnya.
 */
public object ApkInstaller {
    internal const val ACTION_INSTALL_RESULT: String = "com.massbim.core.update.ACTION_INSTALL_RESULT"

    private val _installResults = MutableSharedFlow<UpdateInstallResult>(extraBufferCapacity = 8)

    /**
     * Aliran hasil instalasi APK yang dikirim oleh [UpdateInstallReceiver].
     *
     * Menggunakan `SharedFlow(replay = 0)` sehingga event tidak disimpan untuk subscriber baru
     * dan dapat hilang apabila proses aplikasi mengalami *process death* sebelum broadcast sistem tiba.
     * Aplikasi konsumen disarankan tetap menangani jalur fallback [UpdateInstallResult.PendingUserAction]
     * serta memperbarui status versi saat aplikasi kembali dibuka.
     */
    public val installResults: SharedFlow<UpdateInstallResult> = _installResults.asSharedFlow()

    internal fun dispatchInstallResult(result: UpdateInstallResult) {
        _installResults.tryEmit(result)
    }

    /**
     * Memeriksa apakah aplikasi diizinkan untuk meminta instalasi paket APK.
     */
    public fun canRequestPackageInstalls(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /**
     * Membuat [Intent] menuju pengaturan sistem untuk mengizinkan instalasi dari sumber tidak dikenal.
     */
    public fun createUnknownSourcesSettingsIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}")
    )

    /**
     * Memulai sesi instalasi APK menggunakan [PackageInstaller].
     *
     * Pada Android 12 (API 31) ke atas, sesi dikonfigurasi dengan
     * [PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED]. Library ini sengaja tidak
     * mendeklarasikan izin `android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION` agar bersifat
     * *opt-in* di manifest aplikasi konsumen (prinsip *least privilege*).
     *
     * Tanpa izin opt-in tersebut — atau selama izin `REQUEST_INSTALL_PACKAGES` belum aktif,
     * maupun pada Android 11 (API 30) ke bawah — sistem tetap akan menampilkan dialog konfirmasi
     * melalui [PackageInstaller.STATUS_PENDING_USER_ACTION] yang diteruskan sebagai
     * [UpdateInstallResult.PendingUserAction]. Jalur fallback ini wajib selalu ditangani.
     */
    public fun installApk(context: Context, apkFile: File): InstallSessionStartResult {
        if (!canRequestPackageInstalls(context)) {
            return InstallSessionStartResult.PermissionRequired
        }
        if (!apkFile.exists() || !apkFile.isFile) {
            return InstallSessionStartResult.Failed("File APK tidak ditemukan atau bukan file yang valid.")
        }

        val packageInstaller = context.packageManager.packageInstaller
        var sessionId = -1
        var session: PackageInstaller.Session? = null

        return try {
            val params =
                PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(context.packageName)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                    }
                }
            sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            session.openWrite("package", 0L, apkFile.length()).use { output ->
                apkFile.inputStream().use { input ->
                    input.copyTo(output)
                }
                session.fsync(output)
            }

            val flags =
                PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else {
                        0
                    }
            val callbackIntent =
                Intent(context, UpdateInstallReceiver::class.java)
                    .setAction(ACTION_INSTALL_RESULT)
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)

            session.commit(pendingIntent.intentSender)
            InstallSessionStartResult.Started(sessionId)
        } catch (e: IOException) {
            abandonAndFail(packageInstaller, sessionId, e)
        } catch (e: SecurityException) {
            abandonAndFail(packageInstaller, sessionId, e)
        } catch (e: IllegalArgumentException) {
            abandonAndFail(packageInstaller, sessionId, e)
        } catch (e: IllegalStateException) {
            abandonAndFail(packageInstaller, sessionId, e)
        } finally {
            session?.close()
        }
    }

    private fun abandonAndFail(
        packageInstaller: PackageInstaller,
        sessionId: Int,
        cause: Throwable
    ): InstallSessionStartResult.Failed {
        if (sessionId != -1) {
            try {
                packageInstaller.abandonSession(sessionId)
            } catch (_: SecurityException) {
                // Abaikan jika sesi sudah tidak valid atau tidak dimiliki aplikasi
            } catch (_: IllegalArgumentException) {
                // Abaikan jika sesi tidak ditemukan
            } catch (_: IllegalStateException) {
                // Abaikan jika sesi sudah ditutup
            }
        }
        return InstallSessionStartResult.Failed(
            message = cause.message ?: "Gagal memulai sesi instalasi APK.",
            cause = cause
        )
    }
}
