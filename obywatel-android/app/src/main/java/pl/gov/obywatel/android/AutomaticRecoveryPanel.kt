// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.net.Uri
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

@Composable
internal fun AutomaticRecoveryPanel(onRestore: (Map<String, String>, Uri) -> Unit, restored: Uri?) {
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
            Text("Automatyczna kopia zaszyfrowana", style = MaterialTheme.typography.titleMedium)
            Text("Wybierz osobny folder w Dokumentach (nie Android/data). Pliki pozostają po odinstalowaniu. Przy aktywnym PIN-ie użyj tego samego PIN-u (1–8 cyfr). Bez PIN-u wymagany jest osobny sekret min. 12 znaków. Krótki PIN można odgadnąć offline. Nie zapisuj sekretu obok kopii.", style = MaterialTheme.typography.bodySmall)
            Text(status)
            if (enabled) {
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
            } else {
                OutlinedButton(enabled = !busy, onClick = { picker.launch(null) }) { Text(if (folder == null) "Wybierz folder" else "Zmień folder") }
                if (folder != null) {
                    OutlinedTextField(password, { if (it.length <= 1024) password = it },
                        label = { Text("PIN aplikacji / sekret odzyskiwania") }, visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
                    Button(enabled = !busy && AutomaticRecoveryStore.validRecoverySecret(password.toCharArray()), onClick = {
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
                    OutlinedButton(enabled = !busy && AutomaticRecoveryStore.validRecoverySecret(password.toCharArray()), onClick = {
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
