// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*

/** Reuse the normal authentication flow and secure window. Never auto-import. */
class PdfInboxActivity : MainActivity()

internal val LocalPdfInbox = compositionLocalOf<PdfInbox?> { null }

internal fun validPdfSource(scheme: String?, authority: String?, ownPackage: String): Boolean =
    scheme == "content" && !authority.isNullOrBlank() && '@' !in authority &&
        !authority.equals(ownPackage, true) && !authority.startsWith("$ownPackage.", true)

@Suppress("DEPRECATION")
internal fun pdfSources(intent: Intent, ownPackage: String): List<Uri> {
    if (intent.type != "application/pdf") return emptyList()
    val clip = intent.clipData
    fun fromClip(): List<Uri> {
        if (clip == null || clip.itemCount !in 1..10) return emptyList()
        return List(clip.itemCount) { requireNotNull(clip.getItemAt(it).uri) }
    }
    val raw = when (intent.action) {
        Intent.ACTION_VIEW -> listOfNotNull(intent.data)
        Intent.ACTION_SEND -> intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { listOf(it) }
            ?: fromClip().filter { clip?.itemCount == 1 }
        Intent.ACTION_SEND_MULTIPLE -> intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: fromClip()
        else -> emptyList()
    }
    if (raw.size !in 1..10 || raw.any { !validPdfSource(it.scheme,it.authority,ownPackage) }) return emptyList()
    return raw.distinct()
}

internal class PdfInbox(activity: PdfInboxActivity) {
    val items = mutableStateListOf<Uri>().apply {
        addAll(runCatching { pdfSources(activity.intent,activity.packageName) }.getOrDefault(emptyList()))
    }
    val invalid = items.isEmpty()
}
