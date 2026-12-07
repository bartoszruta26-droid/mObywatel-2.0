// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.webkit.WebSettings

/** Defense in depth for the restricted offline renderer. Not an Android UID sandbox. */
@Suppress("DEPRECATION")
internal fun configurePublicTestOfflineSettings(settings: WebSettings) {
    settings.apply {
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
}
