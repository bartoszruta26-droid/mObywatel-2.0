// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.util.UUID

/** No renderer-originated navigation or resource fetch is authorized, even to test roots.
 * Main document retrieval is controlled separately by the allowlisted native client.
 * These callbacks supplement WebSettings; they are not an Android UID sandbox.
 */
@Suppress("DEPRECATION")
internal open class PublicTestOfflineClient : WebViewClient() {
    private data class LocalPage(val url: String, val bytes: ByteArray)
    @Volatile private var page: LocalPage? = null

    /** Main-thread native call only. An opaque, reserved non-routable origin is never trusted.
     * Every matching response is supplied locally; no network fallback is permitted. */
    fun renderLocal(view: WebView, html: String): String {
        val bytes = html.toByteArray(Charsets.UTF_8)
        require(bytes.size <= 262144)
        val local = LocalPage("https://offline.invalid/" + UUID.randomUUID().toString(), bytes)
        page = local
        view.loadUrl(local.url)
        return local.url
    }

    fun clearLocal() { page = null }

    final override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
    final override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = true
    final override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
        val local = page ?: return denied()
        if (!request.isForMainFrame || request.isRedirect || request.method != "GET" ||
            request.url.toString() != local.url) return denied()
        return WebResourceResponse("text/html", "UTF-8", 200, "OK",
            mapOf("Cache-Control" to "no-store",
                "Content-Security-Policy" to "default-src 'none'; script-src 'none'; style-src 'unsafe-inline'; form-action 'none'; base-uri 'none'; frame-src 'none'"),
            ByteArrayInputStream(local.bytes))
    }
    final override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse = denied()
    final override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) =
        handler.cancel()

    private fun denied() = WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden",
        mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(ByteArray(0)))
}
