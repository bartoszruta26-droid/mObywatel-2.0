// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import pl.gov.obywatel.android.ai.tts.domain.limitReadingInput

@Composable
internal fun ReadingAction(title: String, text: String, truncated: Boolean = false) {
    if (text.isEmpty()) return
    var open by remember(title, text) { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("Lektor i odsyłacze") }
    if (open) ReadingPreview(title, text, truncated) { open = false }
}

@Composable
internal fun ReadingPreview(title: String, text: String, truncated: Boolean, offerAi: Boolean = false, close: () -> Unit) {
    val input = remember(text) { limitReadingInput(text) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (truncated || input.truncated) {
                    Text("To fragment. Lektor przeczyta wyłącznie widoczną część tekstu.")
                }
                if (input.text.isBlank()) Text("Brak tekstu do odczytu.")
                else {
                    LearningDestinations(input.text, truncated || input.truncated)
                    key(input.text) { SystemReadingPlayback(input.text) }
                    if (offerAi) MaterialAssistant(input.text)
                    Text(input.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Zamknij") } }
    )
}

@Composable
private fun LearningDestinations(text: String, truncated: Boolean) {
    val handler = LocalUriHandler.current
    val links = remember(text, truncated) {
        // Never reinterpret a cut-off URL as a shorter valid destination.
        val complete = if (truncated) text.take(text.indexOfLast { it.isWhitespace() } + 1) else text
        LearningLinks.find(complete)
    }
    if (links.isEmpty()) return
    var error by remember(links) { mutableStateOf(false) }
    Text("Rozpoznano format odsyłacza. Sprawdź adres przed otwarciem. Właściciel strony nie został zweryfikowany.",
        style = MaterialTheme.typography.bodySmall)
    links.forEach { link ->
        Text(link.toASCIIString(), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = {
            error = false
            try {
                handler.openUri(link.toASCIIString())
            } catch (_: IllegalArgumentException) {
                error = true
            } catch (_: SecurityException) {
                error = true
            }
        }) { Text("Otwórz " + LearningLinks.kind(link) + " · " + link.host) }
    }
    if (error) Text("Nie można otworzyć odsyłacza na tym urządzeniu.")
}
