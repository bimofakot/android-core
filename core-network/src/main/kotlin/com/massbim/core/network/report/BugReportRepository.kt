package com.massbim.core.network.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

public data class BugReportConfig(
    val appName: String,
    val endpointUrl: String = DEFAULT_ENDPOINT_URL,
    val supportEmail: String = DEFAULT_SUPPORT_EMAIL,
    val clientHeaderValue: String = DEFAULT_CLIENT_HEADER,
    val fileProviderAuthority: String? = null,
) {
    public companion object {
        public const val DEFAULT_ENDPOINT_URL: String = "https://report.massbim.my.id"
        public const val DEFAULT_SUPPORT_EMAIL: String = "bimo@massbim.my.id"
        public const val DEFAULT_CLIENT_HEADER: String = "massbim-android"
    }
}

public data class CompressedBugAttachment(
    val id: String,
    val file: File,
    val displayName: String,
    val sizeBytes: Long,
    val widthPx: Int,
    val heightPx: Int,
)

public data class BugReportSubmissionRequest(
    val categoryLabel: String,
    val message: String,
    val replyEmail: String = "",
    val includeDiagnostics: Boolean = true,
    val diagnosticsSummary: String = "",
    val includeCrashLog: Boolean = false,
    val crashLogText: String? = null,
    val attachments: List<CompressedBugAttachment> = emptyList(),
    val versionName: String,
    val versionCode: Int,
)

public enum class BugReportValidationError {
    MESSAGE_TOO_SHORT,
    INVALID_REPLY_EMAIL,
    TOO_MANY_ATTACHMENTS,
}

public sealed interface BugReportValidationResult {
    public data object Valid : BugReportValidationResult

    public data class Invalid(
        val message: String,
        val error: BugReportValidationError = BugReportValidationError.MESSAGE_TOO_SHORT,
    ) : BugReportValidationResult
}

public enum class BugReportSubmitError {
    RATE_LIMITED,
    PAYLOAD_TOO_LARGE,
    SERVER_ERROR,
    NETWORK_IO,
    SECURITY_ERROR,
    INVALID_CONFIGURATION,
}

public sealed interface BugReportSubmitOutcome {
    public data class Sent(
        val serverMessage: String,
    ) : BugReportSubmitOutcome

    public data class Failed(
        val message: String,
        val recommendEmailFallback: Boolean,
        val error: BugReportSubmitError = BugReportSubmitError.SERVER_ERROR,
    ) : BugReportSubmitOutcome
}

public class BugReportRepository(
    cacheDir: File,
    private val config: BugReportConfig,
    private val transport: BugReportTransport = CloudflareWorkerBugReportTransport,
) {
    public constructor(
        context: Context,
        config: BugReportConfig,
    ) : this(
        cacheDir = context.applicationContext.cacheDir,
        config = config,
    )

    private val attachmentProcessor: BugReportAttachmentProcessor = BugReportAttachmentProcessor(cacheDir)

    public suspend fun compressUriAttachment(
        context: Context,
        uri: Uri,
        displayNameHint: String = "lampiran.jpg",
    ): CompressedBugAttachment? =
        attachmentProcessor.compressUriAttachment(
            context = context,
            uri = uri,
            displayNameHint = displayNameHint,
        )

    public fun cleanupAttachments(attachments: List<CompressedBugAttachment>) {
        attachmentProcessor.cleanupAttachments(attachments)
    }

    public fun clearAllUploadTemp() {
        attachmentProcessor.clearAllUploadTemp()
    }

    public suspend fun submitReport(request: BugReportSubmissionRequest): BugReportSubmitOutcome =
        withContext(Dispatchers.IO) {
            val validation =
                validateReportInput(
                    message = request.message,
                    replyEmail = request.replyEmail,
                    attachmentCount = request.attachments.size,
                )
            if (validation is BugReportValidationResult.Invalid) {
                return@withContext BugReportSubmitOutcome.Failed(
                    message = validation.message,
                    recommendEmailFallback = false,
                    error = BugReportSubmitError.INVALID_CONFIGURATION,
                )
            }

            val headers =
                buildRequestHeaders(
                    config = config,
                    versionName = request.versionName,
                    versionCode = request.versionCode,
                )

            val jsonBody =
                try {
                    buildJsonPayload(config = config, request = request)
                } catch (e: IllegalArgumentException) {
                    return@withContext BugReportSubmitOutcome.Failed(
                        message = e.message ?: "Ukuran laporan melebihi batas maksimal 2 MB.",
                        recommendEmailFallback = true,
                        error = BugReportSubmitError.PAYLOAD_TOO_LARGE,
                    )
                }

            return@withContext executeTransport(headers = headers, jsonBody = jsonBody)
        }

    internal fun executeTransport(
        headers: Map<String, String>,
        jsonBody: String,
    ): BugReportSubmitOutcome =
        try {
            val (code, body) =
                transport.submitJson(
                    endpointUrl = config.endpointUrl,
                    headers = headers,
                    jsonBody = jsonBody,
                )
            mapSubmitResponse(code, body)
        } catch (e: IOException) {
            BugReportSubmitOutcome.Failed(
                message =
                    "Koneksi ke server pelaporan sedang tidak tersedia " +
                        "(${e.message ?: "offline"}). Gunakan kirim via email " +
                        "agar laporan tetap tersampaikan.",
                recommendEmailFallback = true,
                error = BugReportSubmitError.NETWORK_IO,
            )
        } catch (e: SecurityException) {
            BugReportSubmitOutcome.Failed(
                message = "Gagal terhubung aman ke server: ${e.message}",
                recommendEmailFallback = true,
                error = BugReportSubmitError.SECURITY_ERROR,
            )
        } catch (e: IllegalArgumentException) {
            val isPayloadTooLarge = e.message?.contains("2 MB", ignoreCase = true) == true
            BugReportSubmitOutcome.Failed(
                message = e.message ?: "Alamat server pelaporan tidak valid (wajib HTTPS).",
                recommendEmailFallback = true,
                error =
                    if (isPayloadTooLarge) {
                        BugReportSubmitError.PAYLOAD_TOO_LARGE
                    } else {
                        BugReportSubmitError.INVALID_CONFIGURATION
                    },
            )
        }

    internal fun mapSubmitResponse(
        code: Int,
        body: String,
    ): BugReportSubmitOutcome =
        when (code) {
            in HTTP_SUCCESS_MIN..HTTP_SUCCESS_MAX ->
                BugReportSubmitOutcome.Sent(
                    serverMessage = "Laporan berhasil dikirim ke tim ${config.appName}. Terima kasih atas masukan Anda!",
                )
            HTTP_TOO_MANY_REQUESTS ->
                BugReportSubmitOutcome.Failed(
                    message = "Terlalu banyak pengiriman beruntun. Mohon tunggu sebentar sebelum mengirim ulang.",
                    recommendEmailFallback = true,
                    error = BugReportSubmitError.RATE_LIMITED,
                )
            HTTP_PAYLOAD_TOO_LARGE ->
                BugReportSubmitOutcome.Failed(
                    message = "Ukuran laporan melebihi batas maksimal server (2 MB). Kurangi lampiran atau kirim lewat email.",
                    recommendEmailFallback = true,
                    error = BugReportSubmitError.PAYLOAD_TOO_LARGE,
                )
            else ->
                BugReportSubmitOutcome.Failed(
                    message =
                        "Server pelaporan merespons HTTP $code" +
                            "${if (body.isNotBlank()) " ($body)" else ""}. " +
                            "Anda dapat mengirim lewat aplikasi email.",
                    recommendEmailFallback = true,
                    error = BugReportSubmitError.SERVER_ERROR,
                )
        }

    public companion object {
        public const val MIN_WORDS: Int = 10
        public const val COOLDOWN_MILLIS: Long = 60_000L
        public const val MAX_IMAGES: Int = BugReportAttachmentProcessor.MAX_IMAGES
        public const val MAX_DIMENSION_PX: Int = BugReportAttachmentProcessor.MAX_DIMENSION_PX
        public const val MAX_IMAGE_BYTES: Int = BugReportAttachmentProcessor.MAX_IMAGE_BYTES
        private const val HTTP_SUCCESS_MIN = 200
        private const val HTTP_SUCCESS_MAX = 299
        private const val HTTP_PAYLOAD_TOO_LARGE = 413
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val MILLIS_PER_SECOND = 1_000L
        private const val ROUND_UP_SECOND_OFFSET_MS = 999L

        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        public fun countWords(text: String): Int =
            text
                .trim()
                .split(Regex("\\s+"))
                .count { it.isNotBlank() }

        public fun calculateRemainingCooldownSec(
            lastSentAtMillis: Long,
            nowMillis: Long = System.currentTimeMillis(),
        ): Int {
            if (lastSentAtMillis <= 0L) return 0
            val elapsed = nowMillis - lastSentAtMillis
            if (elapsed < 0L || elapsed >= COOLDOWN_MILLIS) return 0
            val remainingMs = COOLDOWN_MILLIS - elapsed
            return ((remainingMs + ROUND_UP_SECOND_OFFSET_MS) / MILLIS_PER_SECOND).toInt()
        }

        public fun validateReportInput(
            message: String,
            replyEmail: String,
            attachmentCount: Int,
        ): BugReportValidationResult {
            val words = countWords(message)
            if (words < MIN_WORDS) {
                return BugReportValidationResult.Invalid(
                    message =
                        "Mohon jelaskan kendala minimal $MIN_WORDS kata agar tim dapat menindaklanjuti dengan tepat ($words/$MIN_WORDS kata).",
                    error = BugReportValidationError.MESSAGE_TOO_SHORT,
                )
            }
            val cleanEmail = replyEmail.trim()
            if (cleanEmail.isNotEmpty() && !EMAIL_REGEX.matches(cleanEmail)) {
                return BugReportValidationResult.Invalid(
                    message = "Format email balasan kurang tepat. Kosongkan saja atau masukkan alamat email yang valid.",
                    error = BugReportValidationError.INVALID_REPLY_EMAIL,
                )
            }
            if (attachmentCount > MAX_IMAGES) {
                return BugReportValidationResult.Invalid(
                    message = "Maksimal hanya $MAX_IMAGES foto lampiran yang dapat dikirim.",
                    error = BugReportValidationError.TOO_MANY_ATTACHMENTS,
                )
            }
            return BugReportValidationResult.Valid
        }

        public fun buildRequestHeaders(
            config: BugReportConfig,
            versionName: String,
            versionCode: Int,
        ): Map<String, String> =
            BugReportPayloadBuilder.buildRequestHeaders(
                config = config,
                versionName = versionName,
                versionCode = versionCode,
            )

        public fun buildJsonPayload(
            config: BugReportConfig,
            request: BugReportSubmissionRequest,
        ): String =
            BugReportPayloadBuilder.buildJsonPayload(
                config = config,
                request = request,
            )

        public fun buildFallbackEmailIntent(
            context: Context,
            config: BugReportConfig,
            request: BugReportSubmissionRequest,
        ): Intent =
            BugReportEmailIntentFactory.buildFallbackEmailIntent(
                context = context,
                config = config,
                request = request,
            )
    }
}
