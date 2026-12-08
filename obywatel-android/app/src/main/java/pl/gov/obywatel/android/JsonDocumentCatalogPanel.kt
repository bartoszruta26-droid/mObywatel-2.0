// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun JsonDocumentCatalogPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var templates by remember { mutableStateOf(emptyList<JsonDocumentTemplate>()) }
    var selected by remember { mutableStateOf<JsonDocumentTemplate?>(null) }
    var raw by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<JsonDocumentTemplate?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            templates = withContext(Dispatchers.IO) {
                JsonDocumentCatalog.synchronizeBuiltins(context)
                JsonDocumentCatalog.customTemplates(context)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie udało się odczytać katalogu JSON." }
    }
    // The host screen is scrollable; render the existing encrypted record editor on a separate route.
    Text("Szablony JSON — dokumenty własne", style = MaterialTheme.typography.titleMedium)
    Text("Wklej JSON przygotowany przez asystenta. Dodawanie wymaga sprawdzenia i zatwierdzenia. Nie wklejaj danych osobowych do szablonu.", style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(raw, { if (it.length <= JsonDocumentTemplateCodec.MAX_BYTES) { raw = it; pending = null } },
        label = { Text("JSON nowego szablonu") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6, enabled = !busy)
    OutlinedButton(enabled = raw.isNotBlank() && !busy, onClick = {
        pending = runCatching { JsonDocumentTemplateCodec.parseCustom(raw.toByteArray(Charsets.UTF_8)) }
            .onFailure { status = "Nieprawidłowy szablon JSON." }.getOrNull()
        if (pending != null) status = ""
    }) { Text("Sprawdź szablon") }
    pending?.let { proposal ->
        Card {
            Column(Modifier.padding(12.dp)) {
                Text(proposal.title, style = MaterialTheme.typography.titleMedium)
                Text("Grupa: ${proposal.group}")
                Text("Identyfikator: ${proposal.id}")
                Text(proposal.note)
                proposal.fields.forEachIndexed { index, label -> Text("$label: ${proposal.defaults["f$index"].orEmpty()}") }
                Button(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { JsonDocumentCatalog.addCustom(context, proposal) }
                            templates = withContext(Dispatchers.IO) { JsonDocumentCatalog.customTemplates(context) }
                            pending = null; raw = ""; status = "Dodano szablon."
                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (_: Exception) { status = "Nie zakończono dodawania; sprawdź identyfikator i katalog." }
                        finally { busy = false }
                    }
                }) { Text("Zatwierdź i dodaj") }
            }
        }
    }
    templates.groupBy { it.group }.forEach { (group, entries) ->
        Text(group, style = MaterialTheme.typography.titleSmall)
        entries.forEach { template ->
            OutlinedButton(onClick = { selected = template }, modifier = Modifier.fillMaxWidth()) { Text(template.title) }
        }
    }
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    selected?.let { template ->
        AlertDialog(onDismissRequest = { selected = null },
            title = { Text(template.title) },
            text = { CustomJsonRecordEditor(template) },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Zamknij") } })
    }
}

@Composable
private fun CustomJsonRecordEditor(template: JsonDocumentTemplate) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val record = remember(template) { template.asSourceRecord() }
    var values by remember(template) { mutableStateOf<Map<String, String>?>(null) }
    var status by remember(template) { mutableStateOf("") }
    var busy by remember(template) { mutableStateOf(false) }
    LaunchedEffect(template) {
        try { values = withContext(Dispatchers.IO) { PrivateSourceRecordStore.load(context, record) } }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie odczytano zaszyfrowanych danych." }
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(record.note, style = MaterialTheme.typography.bodySmall)
        values?.let { current ->
            record.fields.forEachIndexed { index, label ->
                val key = "f$index"
                OutlinedTextField(current[key].orEmpty(), { value ->
                    if (value.length <= 2048) values = values.orEmpty() + (key to value)
                }, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
            }
            Button(enabled = !busy, onClick = {
                busy = true
                val snapshot = values.orEmpty()
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { PrivateSourceRecordStore.save(context, record, snapshot) }
                        status = "Zapisano dane lokalnie."
                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) { status = "Nie zapisano danych." }
                    finally { busy = false }
                }
            }) { Text("Zapisz dane") }
        }
        Text(status)
    }
}
