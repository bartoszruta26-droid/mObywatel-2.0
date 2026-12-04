// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.app.Activity
import android.app.Application
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import okhttp3.Authenticator
import okhttp3.Call
import okhttp3.Callback
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Public test-page viewer, not a general browser or an official service.
 * HTTPS is fetched by a restricted client; the WebView has no network access.
 * The separate process/profile does not constitute a separate Android UID.
 */
internal class PublicTestBrowserActivity : Activity() {
    private val navigation = PublicTestBrowserHistory()
    private var web: WebView? = null
    private var client: OkHttpClient? = null
    private var activeCall: Call? = null
    private var generation = 0L
    private lateinit var address: TextView
    private lateinit var status: TextView
    private lateinit var backButton: Button
    private lateinit var forwardButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < 28) {
            unavailable("Osadzony podgląd testowy wymaga Androida 9 lub nowszego.")
            return
        }
        try {
            check(Application.getProcessName() == packageName + ":public_test_browser")
            ensureProfile()
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val padding = (12 * resources.displayMetrics.density).toInt()
                setPadding(padding, padding, padding, padding)
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            }
            root.addView(TextView(this).apply {
                text = "Przeglądarka testowa — tylko publiczne przykłady, bez logowania"
                textSize = 17f
            })
            address = TextView(this).apply { text = "Brak wybranej strony"; textSize = 15f }
            status = TextView(this).apply { text = "Wybierz publiczną stronę testową."; textSize = 14f }
            root.addView(address)
            root.addView(status)
            val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            toolbar.addView(button("example.com") { navigation.open("https://example.com/")?.let(::fetch) })
            toolbar.addView(button("example.org") { navigation.open("https://example.org/")?.let(::fetch) })
            backButton = button("Wstecz") { navigation.back()?.let(::fetch) }
            forwardButton = button("Dalej") { navigation.forward()?.let(::fetch) }
            toolbar.addView(backButton)
            toolbar.addView(forwardButton)
            toolbar.addView(button("Odśwież") { navigation.current?.let(::fetch) })
            toolbar.addView(button("Stop") { cancelActive("Zatrzymano pobieranie.") })
            toolbar.addView(button("Zamknij") { finish() })
            root.addView(HorizontalScrollView(this).apply { addView(toolbar) })
            val view = WebView(this)
            web = view
            configureOfflineRenderer(view)
            root.addView(view, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            setContentView(root)
            updateHistoryButtons()
        } catch (_: Exception) {
            disposeRenderer()
            unavailable("Nie można bezpiecznie uruchomić oddzielnego profilu WebView.")
        }
    }

    private fun unavailable(message: String) {
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@PublicTestBrowserActivity).apply { text = message })
            addView(button("Zamknij") { finish() })
        })
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    @Suppress("DEPRECATION")
    private fun configureOfflineRenderer(view: WebView) {
        WebView.setWebContentsDebuggingEnabled(false)
        CookieManager.getInstance().apply {
            setAcceptCookie(false)
            setAcceptThirdPartyCookies(view, false)
        }
        view.isSaveEnabled = false
        view.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        view.settings.apply {
            javaScriptEnabled = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            allowFileAccess = false
            allowContentAccess = false
            allowFileAccessFromFileURLs = false
            allowUniversalAccessFromFileURLs = false
            domStorageEnabled = false
            databaseEnabled = false
            saveFormData = false
            setGeolocationEnabled(false)
            blockNetworkLoads = true
            loadsImagesAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_NO_CACHE
            safeBrowsingEnabled = true
            mediaPlaybackRequiresUserGesture = true
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse = emptyResponse()
            override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse = emptyResponse()
            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                cancelActive(null)
                disposeRenderer()
                finish()
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
            override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
                callback.invoke(origin, false, false)
            }
            override fun onShowFileChooser(webView: WebView, filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams): Boolean {
                filePathCallback.onReceiveValue(null)
                return true
            }
        }
        view.setDownloadListener { _, _, _, _, _ -> status.text = "Pobieranie plików jest wyłączone w prototypie." }
    }

    private fun emptyResponse() = WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))

    private fun updateHistoryButtons() {
        backButton.isEnabled = navigation.canBack
        forwardButton.isEnabled = navigation.canForward
    }

    private fun fetch(url: String) {
        val canonical = PublicTestBrowserPolicy.normalize(url) ?: return
        val renderer = web ?: return
        cancelActive(null)
        val token = generation
        address.text = canonical
        status.text = "Pobieranie publicznego przykładu…"
        updateHistoryButtons()
        renderer.loadDataWithBaseURL(null, "", "text/html", "UTF-8", null)
        val http = client ?: OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false)
            .cookieJar(CookieJar.NO_COOKIES)
            .authenticator(Authenticator.NONE).proxyAuthenticator(Authenticator.NONE)
            .retryOnConnectionFailure(false)
            .callTimeout(15, TimeUnit.SECONDS).build().also { client = it }
        val request = Request.Builder().url(canonical).get()
            .header("Accept", "text/html").header("Cache-Control", "no-store").build()
        val call = http.newCall(request)
        activeCall = call
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = complete(token, null)
            override fun onResponse(call: Call, response: Response) {
                val html = try {
                    response.use { result ->
                        require(result.code == 200 && result.request.url.toString() == canonical)
                        val body = requireNotNull(result.body)
                        val type = requireNotNull(body.contentType())
                        require(type.type == "text" && type.subtype == "html")
                        require(body.contentLength() <= PublicTestPageReader.MAX_BYTES)
                        PublicTestPageReader.read(body.byteStream(), type.charset(Charsets.UTF_8)?.name() ?: "UTF-8")
                    }
                } catch (_: Exception) { null }
                complete(token, html)
            }
        })
    }

    private fun complete(token: Long, html: String?) {
        runOnUiThread {
            if (token != generation || isFinishing || isDestroyed) return@runOnUiThread
            activeCall = null
            val renderer = web ?: return@runOnUiThread
            if (html == null) {
                status.text = "Nie udało się pobrać dozwolonej strony. Spróbuj ponownie."
            } else {
                renderer.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                status.text = "Odebrano publiczną treść testową — odnośniki i formularze sieciowe są zablokowane."
            }
        }
    }

    private fun cancelActive(message: String?) {
        generation++
        val pending = activeCall
        activeCall = null
        pending?.cancel()
        if (message != null && pending != null && ::status.isInitialized) status.text = message
    }

    override fun onStop() {
        cancelActive("Pobieranie wstrzymano po opuszczeniu ekranu.")
        super.onStop()
    }

    override fun onPause() {
        web?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        web?.onResume()
    }

    private fun disposeRenderer() {
        val view = web ?: return
        web = null
        (view.parent as? ViewGroup)?.removeView(view)
        view.destroy()
    }

    override fun onDestroy() {
        cancelActive(null)
        disposeRenderer()
        client?.connectionPool?.evictAll()
        client?.dispatcher?.executorService?.shutdown()
        super.onDestroy()
    }

    companion object {
        private var profileReady = false
        private fun ensureProfile() {
            if (!profileReady) {
                WebView.setDataDirectorySuffix("public_test_browser")
                profileReady = true
            }
        }
    }
}
