package com.massbim.core.network.report

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

public object BugReportPayloadBuilder {
    public const val MAX_PAYLOAD_BYTES: Int = 2 * 1024 * 1024
    public const val MAX_APP_NAME_LENGTH: Int = 40
    public const val MAX_CATEGORY_LENGTH: Int = 60
    public const val MAX_MESSAGE_LENGTH: Int = 4_000
    public const val MAX_REPLY_EMAIL_LENGTH: Int = 120
    public const val MAX_DIAGNOSTICS_LENGTH: Int = 2_000
    public const val MAX_CRASH_LOG_LENGTH: Int = 8_000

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
        request.attachments.take(BugReportAttachmentProcessor.MAX_IMAGES).forEach { att ->
            if (att.file.exists() && att.file.length() in 1..BugReportAttachmentProcessor.MAX_IMAGE_BYTES.toLong()) {
                val bytes = att.file.readBytes()
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val obj =
                    JSONObject().apply {
                        put("base64", base64)
                    }
                attachmentsArray.put(obj)
            }
        }

        val payload =
            JSONObject()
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

        require(payload.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES) {
            "Ukuran laporan melebihi batas maksimal 2 MB."
        }
        return payload
    }
}
