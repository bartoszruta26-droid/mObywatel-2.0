// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.ui.text.font.FontFamily

/** Shared layout primitives only; issuer artwork and provenance are not inherited. */
internal fun sharedDocumentPreviewAspectRatio(orientation: String): Float =
    if (orientation == "POZIOMA") 1.586f else 0.68f

internal fun sharedDocumentPreviewFontFamily(fontFamily: String): FontFamily = when (fontFamily) {
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    "cursive" -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}

internal fun sharedDocumentPreviewTextScale(value: Float): Float =
    if (value.isFinite()) value.coerceIn(0.75f, 1.5f) else 1f
