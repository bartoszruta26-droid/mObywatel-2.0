// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.WorkManager
import androidx.work.WorkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun DocumentCatalogUpdateScreen(onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(DownloadedOfficialCatalog.enabled(context)) }
    var wifi by remember { mutableStateOf(DownloadedOfficialCatalog.wifiOnly(context)) }
    var status by remember { mutableStateOf("") }
    var commit by remember { mutableStateOf<String?>(null) }
    var checkedAt by remember { mutableStateOf(0L) }
    var busy by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            try {
            val state = withContext(Dispatchers.IO) {
                val manager = WorkManager.getInstance(context)
                val manual = manager.getWorkInfosForUniqueWork(DocumentCatalogUpdateScheduler.MANUAL).get()
                val periodic = manager.getWorkInfosForUniqueWork(DocumentCatalogUpdateScheduler.PERIODIC).get()
                Triple(DownloadedOfficialCatalog.status(context), DownloadedOfficialCatalog.commit(context),
                    manual.any { !it.state.isFinished } || periodic.any { it.state == WorkInfo.State.RUNNING })
            }
            status = state.first; commit = state.second; busy = state.third
            checkedAt = DownloadedOfficialCatalog.checkedAt(context)
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { error = "Nie można odczytać stanu harmonogramu."; busy = false }
            delay(1500)
        }
    }
    fun configure(auto: Boolean, unmetered: Boolean) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { DownloadedOfficialCatalog.configure(context, auto, unmetered) }
                enabled = auto; wifi = unmetered; error = ""
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { error = "Nie zapisano ustawień aktualizacji." }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("‹ Powrót do ustawień") }
        Text("Baza dokumentów JSON", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        CollapsibleGraphicSettingsSection("Aktualizacje automatyczne") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Sprawdzaj co 24 godziny", modifier = Modifier.weight(1f))
                Switch(enabled, { configure(it, wifi) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tylko sieć nielimitowana", modifier = Modifier.weight(1f))
                Switch(wifi, { configure(enabled, it) })
            }
            Text("Android może przesunąć termin aktualizacji zależnie od dostępności sieci i oszczędzania baterii.")
        }
        CollapsibleGraphicSettingsSection("Źródło i wersja katalogu") {
            Text("GitHub: ${DocumentCatalogUpdatePolicy.REPO}")
            Text("Gałąź: main")
            Text(DocumentCatalogUpdatePolicy.PATH)
            Text("Wersja: " + (commit?.take(12) ?: "wbudowana w aplikację"))
            Text("Ostatnia kontrola: " + if (checkedAt == 0L) "brak" else
                java.text.DateFormat.getDateTimeInstance().format(java.util.Date(checkedAt)))
            Text("Aktualizacje zgodnych metadanych. Zmiany identyfikatorów, pól, tytułów i nowych ekranów wymagają wersji APK. Dane osobowe nie są wysyłane do GitHuba.")
        }
        Button(enabled = !busy, onClick = {
            DocumentCatalogUpdateScheduler.request(context)
            busy = true
        }, modifier = Modifier.fillMaxWidth()) { Text("Sprawdź i pobierz aktualizację") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        CollapsibleGraphicSettingsSection("Przywracanie katalogu") {
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Przywróć wersję z aplikacji")
            }
        }
        if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false },
            title = { Text("Przywrócić katalog?") },
            text = { Text("Pobrane metadane zostaną usunięte, a automatyczne aktualizacje wyłączone. Zapisane dokumenty i dane użytkownika pozostaną bez zmian.") },
            confirmButton = { TextButton(onClick = {
                confirmReset = false
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { DownloadedOfficialCatalog.restoreBundled(context) }
                        enabled = false; error = ""
                    } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) { error = "Nie udało się przywrócić katalogu." }
                }
            }) { Text("Przywróć") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Anuluj") } })
    }
}
