package com.massbim.core.network.report

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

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

public sealed interface BugReportValidationResult {
    public data object Valid : BugReportValidationResult

    public data class Invalid(
        val message: String,
    ) : BugReportValidationResult
}

public sealed interface BugReportSubmitOutcome {
    public data class Sent(
        val serverMessage: String,
    ) : BugReportSubmitOutcome

    public data class Failed(
        val message: String,
        val recommendEmailFallback: Boolean,
    ) : BugReportSubmitOutcome
}

public fun interface BugReportTransport {
    @Throws(IOException::class)
    public fun submitJson(
        endpointUrl: String,
        headers: Map<String, String>,
        jsonBody: String,
    ): Pair<Int, String>
}

public object CloudflareWorkerBugReportTransport : BugReportTransport {
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 12_000
    private const val MAX_PAYLOAD_BYTES = 2 * 1024 * 1024
    private const val HTTP_SUCCESS_MIN = 200
    private const val HTTP_SUCCESS_MAX = 299
    private const val MAX_RESPONSE_BODY_LENGTH = 500

    override fun submitJson(
        endpointUrl: String,
        headers: Map<String, String>,
        jsonBody: String,
    ): Pair<Int, String> {
        val parsed = URL(endpointUrl)
        require(parsed.protocol.equals("https", ignoreCase = true)) {
            "Pengiriman laporan hanya diizinkan melalui HTTPS."
        }
        val payloadBytes = jsonBody.toByteArray(Charsets.UTF_8)
        require(payloadBytes.size <= MAX_PAYLOAD_BYTES) {
            "Ukuran laporan melebihi batas maksimal 2 MB."
        }
        val conn =
            (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                instanceFollowRedirects = false
                doOutput = true
                doInput = true
                useCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                setFixedLengthStreamingMode(payloadBytes.size)
            }
        return try {
            conn.outputStream.use { out ->
                out.write(payloadBytes)
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in HTTP_SUCCESS_MIN..HTTP_SUCCESS_MAX) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to responseText.take(MAX_RESPONSE_BODY_LENGTH)
        } finally {
            conn.disconnect()
        }
    }
}

public class BugReportRepository(
    private val cacheDir: File,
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

    private val uploadTempDir: File = File(cacheDir, UPLOAD_FOLDER).apply { mkdirs() }

    public suspend fun compressUriAttachment(
        context: Context,
        uri: Uri,
        displayNameHint: String = "lampiran.jpg",
    ): CompressedBugAttachment? =
        withContext(Dispatchers.IO) {
            try {
                if (!uploadTempDir.exists()) uploadTempDir.mkdirs()

                val decoded = decodeSampledBitmap(context, uri) ?: return@withContext null
                val exifRotationDeg = readExifRotationDegrees(context, uri)
                val workingBitmap = scaleAndOrientBitmap(decoded, exifRotationDeg)
                if (workingBitmap !== decoded && !decoded.isRecycled) {
                    decoded.recycle()
                }

                try {
                    writeCompressedAttachment(workingBitmap, displayNameHint)
                } finally {
                    if (!workingBitmap.isRecycled) workingBitmap.recycle()
                }
            } catch (_: Throwable) {
                null
            }
        }

    private fun decodeSampledBitmap(
        context: Context,
        uri: Uri,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts =
            BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
        return context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        }
    }

    private fun calculateSampleSize(
        width: Int,
        height: Int,
    ): Int {
        var sampleSize = 1
        while ((width / sampleSize) > MAX_DIMENSION_PX * 2 ||
            (height / sampleSize) > MAX_DIMENSION_PX * 2
        ) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun readExifRotationDegrees(
        context: Context,
        uri: Uri,
    ): Float =
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> EXIF_ROTATE_90
                    ExifInterface.ORIENTATION_ROTATE_180 -> EXIF_ROTATE_180
                    ExifInterface.ORIENTATION_ROTATE_270 -> EXIF_ROTATE_270
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Throwable) {
            0f
        }

    private fun writeCompressedAttachment(
        workingBitmap: Bitmap,
        displayNameHint: String,
    ): CompressedBugAttachment {
        val compressedBytes = compressToMaxBytes(workingBitmap, MAX_IMAGE_BYTES)
        val outFile = File(uploadTempDir, "bug_${UUID.randomUUID().toString().take(UUID_PREFIX_LENGTH)}.jpg")
        FileOutputStream(outFile).use { fos ->
            fos.write(compressedBytes)
            fos.flush()
        }
        val displayName =
            displayNameHint.ifBlank { outFile.name }.let {
                if (it.endsWith(".jpg", true) || it.endsWith(".jpeg", true)) it else "$it.jpg"
            }
        return CompressedBugAttachment(
            id = outFile.name,
            file = outFile,
            displayName = displayName,
            sizeBytes = outFile.length(),
            widthPx = workingBitmap.width,
            heightPx = workingBitmap.height,
        )
    }

    public fun cleanupAttachments(attachments: List<CompressedBugAttachment>) {
        attachments.forEach { att ->
            try {
                if (att.file.exists()) att.file.delete()
            } catch (_: Throwable) {
                // Abaikan kegagalan hapus file sementara
            }
        }
    }

    public fun clearAllUploadTemp() {
        try {
            if (uploadTempDir.exists()) {
                uploadTempDir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Throwable) {
            // Abaikan kegagalan bersih-bersih folder sementara
        }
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
                )
            }

            val headers =
                buildRequestHeaders(
                    config = config,
                    versionName = request.versionName,
                    versionCode = request.versionCode,
                )

            val jsonBody = buildJsonPayload(config = config, request = request)

            return@withContext try {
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
                )
            } catch (e: SecurityException) {
                BugReportSubmitOutcome.Failed(
                    message = "Gagal terhubung aman ke server: ${e.message}",
                    recommendEmailFallback = true,
                )
            } catch (e: IllegalArgumentException) {
                BugReportSubmitOutcome.Failed(
                    message = e.message ?: "Alamat server pelaporan tidak valid (wajib HTTPS).",
                    recommendEmailFallback = true,
                )
            }
        }

    private fun mapSubmitResponse(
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
                )
            else ->
                BugReportSubmitOutcome.Failed(
                    message =
                        "Server pelaporan merespons HTTP $code" +
                            "${if (body.isNotBlank()) " ($body)" else ""}. " +
                            "Anda dapat mengirim lewat aplikasi email.",
                    recommendEmailFallback = true,
                )
        }

    public companion object {
        public const val MIN_WORDS: Int = 10
        public const val COOLDOWN_MILLIS: Long = 60_000L
        public const val MAX_IMAGES: Int = 3
        public const val MAX_DIMENSION_PX: Int = 1080
        public const val MAX_IMAGE_BYTES: Int = 500 * 1024
        private const val UPLOAD_FOLDER = "bug_report_uploads"
        private const val HTTP_SUCCESS_MIN = 200
        private const val HTTP_SUCCESS_MAX = 299
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val MILLIS_PER_SECOND = 1_000L
        private const val ROUND_UP_SECOND_OFFSET_MS = 999L
        private const val UUID_PREFIX_LENGTH = 8
        private const val EXIF_ROTATE_90 = 90f
        private const val EXIF_ROTATE_180 = 180f
        private const val EXIF_ROTATE_270 = 270f
        private const val MAX_APP_NAME_LENGTH = 40
        private const val MAX_CATEGORY_LENGTH = 60
        private const val MAX_MESSAGE_LENGTH = 4_000
        private const val MAX_REPLY_EMAIL_LENGTH = 120
        private const val MAX_DIAGNOSTICS_LENGTH = 2_000
        private const val MAX_CRASH_LOG_LENGTH = 8_000
        private const val MIN_JPEG_QUALITY = 45
        private const val JPEG_QUALITY_STEP = 12
        private const val MIN_DOWNSCALE_EDGE_PX = 640
        private const val RESCALED_JPEG_QUALITY = 75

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
                    "Mohon jelaskan kendala minimal $MIN_WORDS kata agar tim dapat menindaklanjuti dengan tepat ($words/$MIN_WORDS kata).",
                )
            }
            val cleanEmail = replyEmail.trim()
            if (cleanEmail.isNotEmpty() && !EMAIL_REGEX.matches(cleanEmail)) {
                return BugReportValidationResult.Invalid(
                    "Format email balasan kurang tepat. Kosongkan saja atau masukkan alamat email yang valid.",
                )
            }
            if (attachmentCount > MAX_IMAGES) {
                return BugReportValidationResult.Invalid(
                    "Maksimal hanya $MAX_IMAGES foto lampiran yang dapat dikirim.",
                )
            }
            return BugReportValidationResult.Valid
        }

        public fun buildRequestHeaders(
            config: BugReportConfig,
            versionName: String,
            versionCode: Int,
        ): Map<String, String> =
            mapOf(
                "X-Massbim-Client" to config.clientHeaderValue,
                "X-Massbim-App" to config.appName,
                "X-Massbim-Version" to versionName,
                "X-Massbim-Version-Code" to versionCode.toString(),
            )

        public fun buildJsonPayload(
            config: BugReportConfig,
            request: BugReportSubmissionRequest,
        ): String {
            val attachmentsArray = JSONArray()
            request.attachments.take(MAX_IMAGES).forEach { att ->
                if (att.file.exists() && att.file.length() in 1..MAX_IMAGE_BYTES.toLong()) {
                    val bytes = att.file.readBytes()
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val obj =
                        JSONObject().apply {
                            put("base64", base64)
                        }
                    attachmentsArray.put(obj)
                }
            }

            return JSONObject()
                .apply {
                    put("appName", config.appName.take(MAX_APP_NAME_LENGTH))
                    put("appVersion", request.versionName.trim())
                    put("versionCode", request.versionCode)
                    put("category", request.categoryLabel.ifBlank { "Kendala Umum" }.take(MAX_CATEGORY_LENGTH))
                    put("message", request.message.trim().take(MAX_MESSAGE_LENGTH))
                    put("replyEmail", request.replyEmail.trim().take(MAX_REPLY_EMAIL_LENGTH))
                    put(
                        "deviceInfo",
                        if (request.includeDiagnostics) {
                            request.diagnosticsSummary.trim().take(MAX_DIAGNOSTICS_LENGTH)
                        } else {
                            "Tidak disertakan"
                        },
                    )
                    if (request.includeCrashLog && !request.crashLogText.isNullOrBlank()) {
                        put("crashLog", request.crashLogText.trim().take(MAX_CRASH_LOG_LENGTH))
                    }
                    if (attachmentsArray.length() > 0) {
                        put("attachments", attachmentsArray)
                    }
                }.toString()
        }

        public fun buildFallbackEmailIntent(
            context: Context,
            config: BugReportConfig,
            request: BugReportSubmissionRequest,
        ): Intent {
            val subject = "[${config.appName} v${request.versionName}] Laporan: ${request.categoryLabel.ifBlank { "Masalah" }}"
            val body =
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
                        appendLine(request.crashLogText.take(2500))
                    }
                }

            val attachmentUris = ArrayList<Uri>()
            val authority =
                config.fileProviderAuthority?.takeIf { it.isNotBlank() }
                    ?: "${context.packageName}.fileprovider"
            request.attachments.take(MAX_IMAGES).forEach { att ->
                if (att.file.exists()) {
                    try {
                        attachmentUris.add(FileProvider.getUriForFile(context, authority, att.file))
                    } catch (_: Throwable) {
                        // Lewati lampiran jika FileProvider tidak tersedia
                    }
                }
            }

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

        private fun scaleAndOrientBitmap(
            source: Bitmap,
            rotationDeg: Float,
        ): Bitmap {
            val matrix = Matrix()
            val maxEdge = max(source.width, source.height)
            val scale =
                if (maxEdge > MAX_DIMENSION_PX) {
                    MAX_DIMENSION_PX.toFloat() / maxEdge.toFloat()
                } else {
                    1f
                }
            if (scale < 1f) {
                matrix.postScale(scale, scale)
            }
            if (rotationDeg != 0f) {
                matrix.postRotate(rotationDeg)
            }
            return if (scale < 1f || rotationDeg != 0f) {
                Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            } else {
                source
            }
        }

        private fun compressToMaxBytes(
            bitmap: Bitmap,
            maxBytes: Int,
        ): ByteArray {
            var working = bitmap
            var quality = 88
            val baos = ByteArrayOutputStream()
            while (true) {
                baos.reset()
                working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                if (baos.size() <= maxBytes) {
                    if (working !== bitmap && !working.isRecycled) working.recycle()
                    return baos.toByteArray()
                }
                if (quality > MIN_JPEG_QUALITY) {
                    quality -= JPEG_QUALITY_STEP
                } else if (max(working.width, working.height) > MIN_DOWNSCALE_EDGE_PX) {
                    val newW = (working.width * 0.78f).roundToInt().coerceAtLeast(320)
                    val newH = (working.height * 0.78f).roundToInt().coerceAtLeast(320)
                    val scaled = Bitmap.createScaledBitmap(working, newW, newH, true)
                    if (working !== bitmap && !working.isRecycled) working.recycle()
                    working = scaled
                    quality = RESCALED_JPEG_QUALITY
                } else {
                    if (working !== bitmap && !working.isRecycled) working.recycle()
                    return baos.toByteArray()
                }
            }
        }
    }
}
