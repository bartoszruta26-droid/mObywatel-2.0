// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Bundle
import androidx.compose.runtime.compositionLocalOf
import pl.gov.obywatel.android.ai.tts.domain.READING_INPUT_LIMIT_UTF16

internal const val OPEN_READER = "pl.gov.obywatel.android.OPEN_READER"
internal val LocalReaderInput = compositionLocalOf<String?> { null }

internal fun readerInput(action: String?, mime: String?, value: CharSequence?): String? {
    if (action == OPEN_READER) return ""
    if (action != Intent.ACTION_SEND && action != Intent.ACTION_PROCESS_TEXT) return null
    if (mime != "text/plain" || value == null) return null
    // Keep a sentinel character so the editor can display its truncation warning.
    return value.subSequence(0, minOf(value.length, READING_INPUT_LIMIT_UTF16 + 1))
        .toString().takeUnless { it.isBlank() }
}

class ReaderInputActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        try {
            val source = runCatching {
                val key = if (intent.action == Intent.ACTION_PROCESS_TEXT)
                    Intent.EXTRA_PROCESS_TEXT else Intent.EXTRA_TEXT
                readerInput(intent.action, intent.type, intent.getCharSequenceExtra(key))
            }.getOrNull() ?: return
            // Never forward caller flags, URIs, ClipData or arbitrary extras.
            startActivity(Intent(this, MainActivity::class.java).setAction(OPEN_READER)
                .putExtra(Intent.EXTRA_TEXT,source))
        } finally { finish() }
    }
}

internal fun registerReaderShortcut(context: Context) {
    runCatching {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        if (manager.isRateLimitingActive || manager.dynamicShortcuts.any { it.id == "reader" }) return
        val shortcut = ShortcutInfo.Builder(context,"reader")
            .setShortLabel("Lektor")
            .setIcon(Icon.createWithResource(context,R.drawable.lib_ic_music))
            .setIntent(Intent(context,ReaderInputActivity::class.java).setAction(OPEN_READER))
            .build()
        manager.addDynamicShortcuts(listOf(shortcut))
    }
}
