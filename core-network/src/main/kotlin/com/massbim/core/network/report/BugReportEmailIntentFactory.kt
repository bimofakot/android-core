package com.massbim.core.network.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.IOException

public object BugReportEmailIntentFactory {
    private const val MAX_FALLBACK_CRASH_LOG_LENGTH = 2_500

    public fun buildFallbackEmailIntent(
        context: Context,
        config: BugReportConfig,
        request: BugReportSubmissionRequest,
    ): Intent {
        val subject = "[${config.appName} v${request.versionName}] Laporan: ${request.categoryLabel.ifBlank { "Masalah" }}"
        val body = buildEmailBody(request)
        val attachmentUris = collectAttachmentUris(context, config, request)

        return if (attachmentUris.isNotEmpty()) {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "message/rfc822"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(config.supportEmail))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, attachmentUris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_EMAIL, arrayOf(config.supportEmail))
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }
        }
    }

    private fun buildEmailBody(request: BugReportSubmissionRequest): String =
        buildString {
            appendLine(request.message.trim())
            if (request.replyEmail.isNotBlank()) {
                appendLine()
                appendLine("Email Balasan: ${request.replyEmail.trim()}")
            }
            if (request.includeDiagnostics && request.diagnosticsSummary.isNotBlank()) {
                appendLine()
                appendLine(request.diagnosticsSummary)
            }
            if (request.includeCrashLog && !request.crashLogText.isNullOrBlank()) {
                appendLine()
                appendLine("=== Log Crash Terakhir ===")
                appendLine(request.crashLogText.take(MAX_FALLBACK_CRASH_LOG_LENGTH))
            }
        }

    private fun collectAttachmentUris(
        context: Context,
        config: BugReportConfig,
        request: BugReportSubmissionRequest,
    ): ArrayList<Uri> {
        val attachmentUris = ArrayList<Uri>()
        val authority =
            config.fileProviderAuthority?.takeIf { it.isNotBlank() }
                ?: "${context.packageName}.fileprovider"
        request.attachments.take(BugReportAttachmentProcessor.MAX_IMAGES).forEach { att ->
            if (att.file.exists()) {
                try {
                    attachmentUris.add(FileProvider.getUriForFile(context, authority, att.file))
                } catch (_: IOException) {
                    // Lewati lampiran jika FileProvider tidak tersedia
                } catch (_: SecurityException) {
                    // Lewati lampiran jika FileProvider tidak tersedia
                } catch (_: IllegalArgumentException) {
                    // Lewati lampiran jika FileProvider tidak tersedia
                }
            }
        }
        return attachmentUris
    }
}
