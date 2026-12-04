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

/** No renderer-originated navigation or resource fetch is authorized, even to test roots.
 * Main document retrieval is controlled separately by the allowlisted native client.
 * These callbacks supplement WebSettings; they are not an Android UID sandbox.
 */
@Suppress("DEPRECATION")
internal open class PublicTestOfflineClient : WebViewClient() {
    final override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
    final override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = true
    final override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
        denied()
    final override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse = denied()
    final override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) =
        handler.cancel()

    private fun denied() = WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden",
        mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(ByteArray(0)))
}
