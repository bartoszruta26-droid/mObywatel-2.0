// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/** App-controlled demonstration only; no external endpoint is contacted. */
internal object GenieProtocolDemo {
    fun requestBody(): String = JSONObject()
        .put("question", "Synthetic example question")
        .put("context", JSONObject().put("language", "en"))
        .toString()

    fun run(consent: Boolean): GenieStreamPreview? {
        val request = SandboxRequest(ExternalService.GENIE, enabled = true, explicitConsent = consent,
            reviewedContract = true, dataKind = ExternalDataKind.SYNTHETIC)
        if (ExternalIntegrationPolicy.evaluate(request) != IntegrationDecision.SANDBOX_ONLY) return null
        val stream = listOf(
            """{"type":"metadata","queryId":"synthetic","source_documents":[]}""",
            """{"type":"chunk","content":"Synthetic response."}""",
            """{"type":"done","queryId":"synthetic","translationFailed":false}"""
        ).joinToString("") { "data: $it\n\n" }
        return GenieSseContract.inspect(stream)
    }
}

@Composable
internal fun GenieProtocolDemoPanel(consent: Boolean) {
    var result by remember(consent) { mutableStateOf<GenieStreamPreview?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("GENIE.AI — protokół strumieniowy", style = MaterialTheme.typography.titleMedium)
            Text("POST ${GenieSseContract.PATH} · dokumentowany format SSE. Demonstracja nie łączy się z serwerem.")
            OutlinedButton(enabled = consent, onClick = { result = GenieProtocolDemo.run(consent) }) { Text("Sprawdź format SSE") }
            result?.let { preview ->
                Text("Wynik syntetyczny: ${preview.status.name}")
                Text(preview.text)
                preview.sourceCount?.let { Text("Liczba zadeklarowanych źródeł: $it") }
                preview.translationFailed?.let { Text(if (it) "Tłumaczenie nieudane" else "Brak zgłoszonego błędu tłumaczenia") }
                TextButton(onClick = { result = null }) { Text("Wyczyść demonstrację SSE") }
            }
        }
    }
}
