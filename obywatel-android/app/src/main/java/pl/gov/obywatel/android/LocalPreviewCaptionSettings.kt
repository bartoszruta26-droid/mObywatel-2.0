// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal const val DEFAULT_PREVIEW_TOP_CAPTION = "WZÓR • Podgląd lokalny — nie potwierdza autentyczności"
internal const val DEFAULT_PREVIEW_BOTTOM_CAPTION = "Podgląd lokalny — aplikacja nie potwierdza autentyczności dokumentu."
internal const val MAX_PREVIEW_CAPTION_LENGTH = 240

internal data class LocalPreviewCaptions(
    val top: String = DEFAULT_PREVIEW_TOP_CAPTION,
    val bottom: String = DEFAULT_PREVIEW_BOTTOM_CAPTION
)

internal fun cleanPreviewCaption(value: String): String =
    value.filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
        .take(MAX_PREVIEW_CAPTION_LENGTH)

/** The permanent provenance notices remain independent of user-editable captions.
 * The default wording is already represented by those notices, so avoid duplicating it.
 */
internal fun supplementalPreviewCaption(value: String, default: String): String? =
    cleanPreviewCaption(value).trim().takeIf { it.isNotEmpty() && it != default }
        ?.let { "Adnotacja użytkownika: " + it }

/** Keep the same single caption in the editor, preferences and rendered footer. */
internal fun previewBottomCaption(value: String): String {
    val cleaned = cleanPreviewCaption(value).trim()
    if (cleaned.isEmpty() || cleaned == DocumentProvenance.LOCAL_PREVIEW_NOTICE ||
        cleaned == "Dokument nieurzędowy*") return DEFAULT_PREVIEW_BOTTOM_CAPTION
    if (cleaned == DEFAULT_PREVIEW_BOTTOM_CAPTION ||
        cleaned.startsWith(DEFAULT_PREVIEW_BOTTOM_CAPTION + " ")) return cleaned
    return (DEFAULT_PREVIEW_BOTTOM_CAPTION + " " + cleaned).take(MAX_PREVIEW_CAPTION_LENGTH)
}

/** Upgrade only the old exact placeholder defaults, never a custom caption. */
internal fun upgradePreviewCaption(value: String?, top: Boolean): String {
    val default = if (top) DEFAULT_PREVIEW_TOP_CAPTION else DEFAULT_PREVIEW_BOTTOM_CAPTION
    val legacy = if (top) "WZÓR*" else "Dokument nieurzędowy*"
    return if (value == null || value == legacy) default
    else if (top) cleanPreviewCaption(value) else previewBottomCaption(value)
}

internal object LocalPreviewCaptionPreferences {
    private const val PREFS = "local_preview_caption_preferences"
    private const val TOP = "top_caption"
    private const val BOTTOM = "bottom_caption"

    fun preferences(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(p: SharedPreferences): LocalPreviewCaptions = LocalPreviewCaptions(
        upgradePreviewCaption(p.getString(TOP, null), top = true),
        upgradePreviewCaption(p.getString(BOTTOM, null), top = false)
    )

    fun save(p: SharedPreferences, captions: LocalPreviewCaptions) {
        p.edit().putString(TOP, cleanPreviewCaption(captions.top))
            .putString(BOTTOM, previewBottomCaption(captions.bottom)).apply()
    }
}

@Composable
internal fun rememberLocalPreviewCaptions(): LocalPreviewCaptions {
    val context = LocalContext.current
    val p = remember(context) { LocalPreviewCaptionPreferences.preferences(context) }
    var captions by remember(p) { mutableStateOf(LocalPreviewCaptionPreferences.read(p)) }
    DisposableEffect(p) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            captions = LocalPreviewCaptionPreferences.read(p)
        }
        p.registerOnSharedPreferenceChangeListener(listener)
        captions = LocalPreviewCaptionPreferences.read(p)
        onDispose { p.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return captions
}

@Composable
internal fun LocalPreviewCaptionsEditor() {
    val context = LocalContext.current
    val p = remember(context) { LocalPreviewCaptionPreferences.preferences(context) }
    var captions by remember(p) { mutableStateOf(LocalPreviewCaptionPreferences.read(p)) }
    var saved by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Pod kartą wyświetlany jest dokładnie jeden podpis. Możesz zmienić jego treść, zachowując neutralną informację o lokalnym podglądzie i braku weryfikacji autentyczności.",
            style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(captions.bottom, { captions = captions.copy(bottom = cleanPreviewCaption(it)); saved = false },
            label = { Text("Podpis pod legitymacją") }, minLines = 2, maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("preview-caption-bottom"))
        Text(previewBottomCaption(captions.bottom), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("preview-caption-combined"))
        Button(onClick = {
            captions = captions.copy(bottom = previewBottomCaption(captions.bottom))
            LocalPreviewCaptionPreferences.save(p, captions); saved = true
        },
            modifier = Modifier.fillMaxWidth().testTag("preview-captions-save")) { Text("Zapisz napisy") }
        OutlinedButton(onClick = { captions = captions.copy(bottom = DEFAULT_PREVIEW_BOTTOM_CAPTION); saved = false },
            modifier = Modifier.fillMaxWidth()) { Text("Przywróć domyślne napisy") }
        if (saved) Text("Zapisano napisy.")
    }
}

@Composable
internal fun LocalPreviewFooterCaption() {
    val captions = rememberLocalPreviewCaptions()
    Text(previewBottomCaption(captions.bottom),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("preview-caption-footer"),
        color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center)
}
