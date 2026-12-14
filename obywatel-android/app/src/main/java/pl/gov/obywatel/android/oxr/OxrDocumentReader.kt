// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.oxr

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** Read-only parsing of user-selected general documents. No credential editor integration. */
object OxrDocumentReader {
    const val ATTRIBUTION = "Powered by SoMark OXR"
    const val PROJECT_URL = "https://github.com/SoMarkAI/OXR"
    const val MAX_INPUT_BYTES = 16 * 1024 * 1024
    const val MAX_OUTPUT_BYTES = 16L * 1024L * 1024L

    private val extensions = mapOf(
        "application/pdf" to "pdf",
        "image/png" to "png",
        "image/jpeg" to "jpg"
    )

    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    data class Result(val markdown: String, val pagesJson: String)

    /** No default provider; configure the exact endpoint of a trusted OXR server. */
    internal fun endpoint(value: String): HttpUrl {
        val url = requireNotNull(value.toHttpUrlOrNull()) { "Invalid OXR endpoint" }
        require(url.isHttps && url.username.isEmpty() && url.password.isEmpty()) {
            "OXR requires HTTPS without embedded credentials"
        }
        require(url.query == null && url.fragment == null &&
            url.encodedPath.endsWith("/v1/parse/sync")) { "Invalid OXR sync endpoint" }
        return url
    }

    internal fun decodeResponse(raw: String): Result {
        val envelope = JSONObject(raw)
        if (envelope.getInt("code") != 0) throw IOException("OXR rejected the document")
        val data = envelope.getJSONObject("data")
        if (data.has("error") && !data.isNull("error")) throw IOException("OXR parsing failed")
        val outputs = data.getJSONObject("result").getJSONObject("outputs")
        val structured = outputs.getJSONObject("json")
        structured.getJSONArray("pages")
        val markdown = outputs.get("markdown")
        if (markdown !is String) throw IOException("Invalid OXR Markdown")
        return Result(markdown, structured.toString())
    }

    /**
     * Blocking I/O; invoke only on a background dispatcher.
     * Consent must cover the selected file and configured endpoint.
     * No logging, automatic upload, automatic fallback or persistence.
     * Treat result strings as untrusted text; never execute or render as active HTML.
     */
    @Throws(IOException::class)
    fun parse(
        serverEndpoint: String,
        apiKey: String,
        document: ByteArray,
        mimeType: String,
        userApprovedUpload: Boolean = false
    ): Result {
        require(userApprovedUpload) { "Document upload requires explicit approval" }
        val url = endpoint(serverEndpoint)
        require(document.isNotEmpty() && document.size <= MAX_INPUT_BYTES) { "Invalid document size" }
        require(apiKey.isNotBlank()) { "API key is required" }
        val extension = requireNotNull(extensions[mimeType]) { "Unsupported document type" }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "document." + extension, document.toRequestBody(mimeType.toMediaType()))
            .addFormDataPart("api_key", apiKey)
            .addFormDataPart("output_formats", "markdown")
            .addFormDataPart("output_formats", "json")
            .addFormDataPart("element_formats", """{"image":"none","table":"markdown"}""")
            .build()
        val request = Request.Builder().url(url).post(body).build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("OXR HTTP " + response.code)
            val source = response.body?.source() ?: throw IOException("Empty OXR response")
            if (source.request(MAX_OUTPUT_BYTES + 1)) throw IOException("OXR response exceeds limit")
            decodeResponse(source.readUtf8())
        }
    }
}
