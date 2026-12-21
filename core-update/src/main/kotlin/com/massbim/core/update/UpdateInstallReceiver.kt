package com.massbim.core.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat

/**
 * [BroadcastReceiver] yang menerima hasil sesi instalasi dari [PackageInstaller]
 * dan meneruskannya ke [ApkInstaller.installResults].
 */
public class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context?,
        intent: Intent?,
    ) {
        if (intent == null || intent.action != ApkInstaller.ACTION_INSTALL_RESULT) {
            return
        }

        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        val result =
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirmIntent =
                        IntentCompat.getParcelableExtra(
                            intent,
                            Intent.EXTRA_INTENT,
                            Intent::class.java,
                        )
                    if (confirmIntent != null) {
                        UpdateInstallResult.PendingUserAction(
                            sessionId = sessionId,
                            confirmIntent = confirmIntent,
                        )
                    } else {
                        UpdateInstallResult.Failure(
                            sessionId = sessionId,
                            status = status,
                            message = message ?: "Intent konfirmasi instalasi tidak tersedia.",
                        )
                    }
                }

                PackageInstaller.STATUS_SUCCESS -> {
                    UpdateInstallResult.Success(sessionId = sessionId)
                }

                else -> {
                    UpdateInstallResult.Failure(
                        sessionId = sessionId,
                        status = status,
                        message = message,
                    )
                }
            }

        ApkInstaller.dispatchInstallResult(result)
    }
}
