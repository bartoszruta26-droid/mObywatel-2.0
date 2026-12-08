// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ui.documents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/**
 * The OCR/attachments header and the editor have independent viewports.
 * The header may contain a very long recognition result; it must never consume
 * all of the height available for the editor.
 */
@Composable
internal fun CredentialEditorLayout(
    header: (@Composable () -> Unit)?,
    body: @Composable () -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val headerLimit = maxHeight * 0.45f
            Column(Modifier.fillMaxSize()) {
                if (header != null) {
                    Column(Modifier.fillMaxWidth().heightIn(max = headerLimit)
                        .verticalScroll(rememberScrollState()).testTag("credential-editor-header")) {
                        header()
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().testTag("credential-editor-body")) { body() }
            }
        }
        footer?.invoke()
    }
}
