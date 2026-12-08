// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.testTag
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class RecoverySettingsSection(val title: String, val subtitle: String) {
    CONFIGURATION("Konfiguracja kopii", "Folder, sekret i włączanie kopii"),
    STATUS("Stan i zapis kopii", "Aktualny stan, zapis i wyłączanie"),
    RESTORE("Odzyskiwanie danych", "Odszyfruj kopię z wybranego folderu")
}

@Composable
internal fun AutomaticRecoverySettingsScreen(
    onRestore: (Map<String, String>, Uri) -> Unit,
    restored: Uri?,
    onBack: () -> Unit
) {
    var selected by remember { mutableStateOf<RecoverySettingsSection?>(null) }
    val goBack = { if (selected != null) selected = null else onBack() }
    BackHandler(onBack = goBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("‹  Powrót", color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = goBack).padding(vertical = 8.dp))
        Text(selected?.title ?: "Automatyczna kopia zaszyfrowana",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        val section = selected
        if (section == null) {
            RecoverySettingsSection.values().forEach { item ->
                MoreResourceTile(item.title, item.subtitle, R.drawable.lib_ic_lock, "Otwórz  ›",
                    modifier = Modifier.testTag("recovery-section-${item.name}")) { selected = item }
            }
        } else {
            key(section) { AutomaticRecoveryPanel(onRestore, restored, section) }
        }
    }
}

@Composable
internal fun AutomaticRecoveryPanel(
    onRestore: (Map<String, String>, Uri) -> Unit,
    restored: Uri?,
    section: RecoverySettingsSection
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(AutomaticRecoveryStore.enabled(context)) }
    var folder by remember { mutableStateOf<Uri?>(null) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(AutomaticRecoveryStore.status(context)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder = it }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val configuring = section == RecoverySettingsSection.CONFIGURATION
            val restoring = section == RecoverySettingsSection.RESTORE
            val showStatus = section == RecoverySettingsSection.STATUS
            Text("Wybierz osobny folder w Dokumentach (nie Android/data). Pliki pozostają po odinstalowaniu. Przy aktywnym PIN-ie użyj tego samego PIN-u (1–8 cyfr). Bez PIN-u wymagany jest osobny sekret min. 12 znaków. Krótki PIN można odgadnąć offline. Nie zapisuj sekretu obok kopii.", style = MaterialTheme.typography.bodySmall)
            Text(status)
            if (showStatus && enabled) {
                OutlinedButton(enabled = !busy, onClick = {
                    AutomaticRecoveryStore.request(context); status = "Zlecono zapis; odśwież status po wykonaniu."
                }) { Text("Zapisz aktualne dane") }
                TextButton(onClick = { status = AutomaticRecoveryStore.status(context) }) { Text("Odśwież status") }
                OutlinedButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { AutomaticRecoveryStore.disable(context) }
                            enabled = false; status = AutomaticRecoveryStore.status(context)
                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                        catch (_: Exception) { status = "Nie potwierdzono wyłączenia." }
                        finally { busy = false }
                    }
                }) { Text("Wyłącz kopie (zachowaj pliki)") }
            } else if (showStatus) {
                Text("Automatyczne kopie są wyłączone.")
                TextButton(onClick = { status = AutomaticRecoveryStore.status(context) }) { Text("Odśwież status") }
            } else if (configuring && enabled) {
                Text("Kopie są już włączone. Aby zmienić konfigurację, wyłącz je w sekcji Stan i zapis kopii.")
            } else if (restoring && enabled) {
                Text("Przed odzyskaniem danych wyłącz automatyczny zapis w sekcji Stan i zapis kopii.")
            } else if (configuring || restoring) {
                OutlinedButton(enabled = !busy, onClick = { picker.launch(null) }) { Text(if (folder == null) "Wybierz folder" else "Zmień folder") }
                if (folder != null) {
                    OutlinedTextField(password, { if (it.length <= 1024) password = it },
                        label = { Text("PIN aplikacji / sekret odzyskiwania") }, visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
                    if (configuring) Button(enabled = !busy && AutomaticRecoveryStore.validRecoverySecret(password.toCharArray()), onClick = {
                        val uri = requireNotNull(folder)
                        val key = password.toCharArray()
                        password = ""; busy = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { AutomaticRecoveryStore.enable(context, uri, key, restored == uri) }
                                enabled = true; status = AutomaticRecoveryStore.status(context)
                            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                            catch (_: Exception) { status = "Nie włączono. Wybierz pusty folder lub najpierw odzyskaj istniejącą kopię." }
                            finally { key.fill(0.toChar()); busy = false }
                        }
                    }) { Text("Włącz automatyczną kopię") }
                    if (restoring) OutlinedButton(enabled = !busy && AutomaticRecoveryStore.validRecoverySecret(password.toCharArray()), onClick = {
                        val uri = requireNotNull(folder)
                        val key = password.toCharArray()
                        password = ""; busy = true
                        scope.launch {
                            try {
                                val fields = withContext(Dispatchers.IO) { AutomaticRecoveryStore.recover(context, uri, key) }
                                onRestore(fields, uri); status = "Kopia odszyfrowana. Potwierdź odzyskiwanie."
                            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                            catch (_: Exception) { status = "Nie można odzyskać najnowszej kopii. Sprawdź hasło i folder." }
                            finally { key.fill(0.toChar()); busy = false }
                        }
                    }) { Text("Odzyskaj dane z folderu") }
                }
            }
            Text("Kopie powstają po obsługiwanych zapisach i okresowo w tle. Zachowujemy kolejne wersje; sprawdzaj wolne miejsce. PIN jest zapisany wewnątrz zaszyfrowanej kopii. Hasła usług i klucze podpisu nie są kopiowane. Po zmianie PIN-u sprawdź nową kopię; starsze wersje wymagają starego sekretu. Po wyłączeniu PIN-u skonfiguruj kopię z osobnym sekretem.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
