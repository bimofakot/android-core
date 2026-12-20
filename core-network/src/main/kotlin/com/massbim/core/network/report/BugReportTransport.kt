package com.massbim.core.network.report

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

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
