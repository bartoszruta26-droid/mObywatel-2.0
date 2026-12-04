// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.ComponentName
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
                view.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        finished.countDown()
                    }
                }
                // Synthetic HTML only; no external resources, user data or network requests.
                view.loadDataWithBaseURL(null,
                    "<!doctype html><html><head><title>Offline fixture</title>" +
                        "<script>document.title='SCRIPT_EXECUTED';</script></head>" +
                        "<body>Local example</body></html>", "text/html", "UTF-8", null)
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
}
