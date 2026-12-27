// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun pdfShareIntent(files: List<Uri>): Intent {
    val items = files.distinct()
    require(items.size in 1..10 && items.all { it.scheme == "content" && !it.authority.isNullOrBlank() })
    return Intent(if (items.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
        type = "application/pdf"
        if (items.size == 1) putExtra(Intent.EXTRA_STREAM,items.first())
        else putParcelableArrayListExtra(Intent.EXTRA_STREAM,ArrayList(items))
        clipData = ClipData("PDF",arrayOf("application/pdf"),ClipData.Item(items.first())).apply {
            items.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

@Composable
internal fun SharePickedPdfs(nameOf: (Uri) -> String) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(emptyList<Uri>()) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { result ->
        val files = result.distinct()
        if (files.isNotEmpty() && runCatching { pdfShareIntent(files) }.isFailure)
            error = "Wybierz maksymalnie 10 plików PDF z systemowego katalogu."
        else items = files
    }
    OutlinedButton(onClick = {
        error = ""
        runCatching { picker.launch(arrayOf("application/pdf")) }
            .onFailure { error = "Nie można otworzyć wyboru plików." }
    }) { Text("Udostępnij PDF z urządzenia") }
    if (error.isNotBlank()) Text(error)
    if (items.isEmpty()) return
    AlertDialog(onDismissRequest = { items = emptyList() },
        title = { Text("Pliki do udostępnienia (${items.size})") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Wybrana aplikacja otrzyma dostęp do odczytu. Pliki nie zostaną dodane do archiwum.")
                items.forEachIndexed { index, uri ->
                    key(uri) {
                        val label by produceState("",uri) {
                            value = withContext(Dispatchers.IO) { nameOf(uri).take(160).filterNot { it.isISOControl() } }
                        }
                        Text("${index+1}. " + label.ifBlank { "Dokument PDF" })
                        TextButton(onClick = { items = items - uri }) { Text("Pomiń") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            runCatching { context.startActivity(Intent.createChooser(pdfShareIntent(items),"Udostępnij PDF")) }
                .onFailure { error = "Nie udało się przekazać plików. Sprawdź dostęp." }
            items = emptyList()
        }) { Text("Wybierz aplikację") } },
        dismissButton = { TextButton(onClick = { items = emptyList() }) { Text("Anuluj") } }
    )
}
