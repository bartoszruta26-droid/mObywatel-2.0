// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.ComponentName
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublicTestBrowserBoundaryTest {
    @Suppress("DEPRECATION")
    @Test fun installedActivityIsNotExportedAndUsesDedicatedProcess() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, PublicTestBrowserActivity::class.java), 0)
        assertFalse(info.exported)
        assertEquals(context.packageName + ":public_test_browser", info.processName)
        assertEquals(context.applicationInfo.uid, info.applicationInfo.uid)
    }

    @Suppress("DEPRECATION")
    @Test fun offlineSettingsDenyScriptNetworkAndLocalAccess() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val view = WebView(instrumentation.targetContext)
            try {
                configurePublicTestOfflineSettings(view.settings)
                val s = view.settings
                assertFalse(s.javaScriptEnabled)
                assertFalse(s.javaScriptCanOpenWindowsAutomatically)
                assertFalse(s.supportMultipleWindows())
                assertFalse(s.allowFileAccess)
                assertFalse(s.allowContentAccess)
                assertFalse(s.allowFileAccessFromFileURLs)
                assertFalse(s.allowUniversalAccessFromFileURLs)
                assertFalse(s.domStorageEnabled)
                assertFalse(s.databaseEnabled)
                assertTrue(s.blockNetworkLoads)
                assertFalse(s.loadsImagesAutomatically)
                assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW, s.mixedContentMode)
                assertEquals(WebSettings.LOAD_NO_CACHE, s.cacheMode)
                assertTrue(s.safeBrowsingEnabled)
                assertTrue(s.mediaPlaybackRequiresUserGesture)
            } finally {
                view.destroy()
            }
        }
    }
    @Test fun syntheticOfflinePageDoesNotExecuteEmbeddedScript() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val finished = CountDownLatch(1)
        var renderer: WebView? = null
        try {
            instrumentation.runOnMainSync {
                val view = WebView(instrumentation.targetContext)
                renderer = view
                configurePublicTestOfflineSettings(view.settings)
                val client = object : PublicTestOfflineClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        if (url?.startsWith("https://offline.invalid/") == true) finished.countDown()
                    }
                }
                view.webViewClient = client
                // Synthetic HTML only; no external resources, user data or network requests.
                client.renderLocal(view,
                    "<!doctype html><html><head><title>Offline fixture</title>" +
                        "<script>document.title='SCRIPT_EXECUTED';</script></head>" +
                        "<body>Local example</body></html>")
            }
            assertTrue("Offline page did not finish loading", finished.await(20, TimeUnit.SECONDS))
            instrumentation.runOnMainSync {
                assertEquals("Offline fixture", requireNotNull(renderer).title)
                assertFalse(requireNotNull(renderer).settings.javaScriptEnabled)
            }
        } finally {
            instrumentation.runOnMainSync { renderer?.destroy() }
        }
    }
    @Suppress("DEPRECATION")
    @Test fun productionClientDeniesLegacyNavigationAndResources() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val view = WebView(instrumentation.targetContext)
            try {
                val client = PublicTestOfflineClient()
                for (url in listOf("https://example.com/", "https://example.org/",
                    "file:///synthetic-fixture", "content://fixture/public", "data:text/plain,fixture",
                    "about:blank", "intent://fixture")) {
                    assertTrue(client.shouldOverrideUrlLoading(view, url))
                    val response = client.shouldInterceptRequest(view, url)
                    assertEquals(403, response.statusCode)
                    assertEquals("no-store", response.responseHeaders["Cache-Control"])
                    response.data.use { assertEquals(-1, it.read()) }
                }
            } finally { view.destroy() }
        }
    }

    @Test fun productionClientDeniesModernNavigationAndResources() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val view = WebView(instrumentation.targetContext)
            try {
                val client = PublicTestOfflineClient()
                for (main in listOf(false, true)) for (verb in listOf("GET", "POST")) {
                    val request = object : WebResourceRequest {
                        override fun getUrl(): Uri = Uri.parse("https://example.com/")
                        override fun isForMainFrame(): Boolean = main
                        override fun isRedirect(): Boolean = false
                        override fun hasGesture(): Boolean = true
                        override fun getMethod(): String = verb
                        override fun getRequestHeaders(): MutableMap<String, String> = mutableMapOf()
                    }
                    assertTrue(client.shouldOverrideUrlLoading(view, request))
                    val response = client.shouldInterceptRequest(view, request)
                    assertEquals(403, response.statusCode)
                    response.data.use { assertEquals(-1, it.read()) }
                }
            } finally { view.destroy() }
        }
    }
    private fun localRequest(address: String, main: Boolean = true, verb: String = "GET",
        redirect: Boolean = false) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(address)
        override fun isForMainFrame(): Boolean = main
        override fun isRedirect(): Boolean = redirect
        override fun hasGesture(): Boolean = false
        override fun getMethod(): String = verb
        override fun getRequestHeaders(): MutableMap<String, String> = mutableMapOf()
    }

    @Test fun preparedMainDocumentIsServedOnlyFromMemory() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val view = WebView(instrumentation.targetContext)
            try {
                configurePublicTestOfflineSettings(view.settings)
                val client = PublicTestOfflineClient()
                view.webViewClient = client
                val html = "<html><title>Próba ł</title><body>Fixture</body></html>"
                val url = client.renderLocal(view, html)
                assertTrue(url.startsWith("https://offline.invalid/"))
                val response = client.shouldInterceptRequest(view, localRequest(url))
                assertEquals(200, response.statusCode)
                assertEquals("UTF-8", response.encoding)
                assertEquals("no-store", response.responseHeaders["Cache-Control"])
                assertTrue(requireNotNull(response.responseHeaders["Content-Security-Policy"])
                    .contains("script-src 'none'"))
                assertEquals(html, response.data.bufferedReader(Charsets.UTF_8).use { it.readText() })
                for (request in listOf(localRequest(url, main = false),
                    localRequest(url, verb = "POST"), localRequest(url, redirect = true),
                    localRequest(url + "?changed=1"), localRequest("https://example.com/"))) {
                    val denied = client.shouldInterceptRequest(view, request)
                    assertEquals(403, denied.statusCode)
                    denied.data.close()
                }
                assertTrue(client.shouldOverrideUrlLoading(view, localRequest(url)))
            } finally { view.destroy() }
        }
    }

    @Test fun replacedAndClearedLocalDocumentsAreNotServed() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val view = WebView(instrumentation.targetContext)
            try {
                configurePublicTestOfflineSettings(view.settings)
                val client = PublicTestOfflineClient()
                view.webViewClient = client
                val first = client.renderLocal(view, "<html>First</html>")
                val second = client.renderLocal(view, "<html>Second</html>")
                assertNotEquals(first, second)
                client.shouldInterceptRequest(view, localRequest(first)).let {
                    assertEquals(403, it.statusCode); it.data.close()
                }
                client.shouldInterceptRequest(view, localRequest(second)).let {
                    assertEquals(200, it.statusCode); it.data.close()
                }
                client.clearLocal()
                client.shouldInterceptRequest(view, localRequest(second)).let {
                    assertEquals(403, it.statusCode); it.data.close()
                }
            } finally { view.destroy() }
        }
    }
    @Test fun preparedDocumentIsBoundToExactRenderer() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val owner = WebView(instrumentation.targetContext)
            val other = WebView(instrumentation.targetContext)
            val client = PublicTestOfflineClient()
            try {
                configurePublicTestOfflineSettings(owner.settings)
                configurePublicTestOfflineSettings(other.settings)
                owner.webViewClient = client
                other.webViewClient = client
                val url = client.renderLocal(owner, "<html>Local fixture</html>")
                client.shouldInterceptRequest(other, localRequest(url)).let {
                    assertEquals(403, it.statusCode); it.data.close()
                }
                client.shouldInterceptRequest(owner, localRequest(url)).let {
                    assertEquals(200, it.statusCode); it.data.close()
                }
            } finally {
                client.clearLocal()
                other.destroy()
                owner.destroy()
            }
        }
    }

    @Test fun failedOversizedStagingInvalidatesPreviousDocument() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val view = WebView(instrumentation.targetContext)
            val client = PublicTestOfflineClient()
            try {
                configurePublicTestOfflineSettings(view.settings)
                view.webViewClient = client
                val first = client.renderLocal(view, "<html>First</html>")
                try {
                    client.renderLocal(view, "a".repeat(262145))
                    fail("Oversized document accepted")
                } catch (_: IllegalArgumentException) { }
                client.shouldInterceptRequest(view, localRequest(first)).let {
                    assertEquals(403, it.statusCode); it.data.close()
                }
                val next = client.renderLocal(view, "<html>Next</html>")
                assertNotEquals(first, next)
                client.shouldInterceptRequest(view, localRequest(next)).let {
                    assertEquals(200, it.statusCode); it.data.close()
                }
            } finally {
                client.clearLocal()
                view.destroy()
            }
        }
    }
}
