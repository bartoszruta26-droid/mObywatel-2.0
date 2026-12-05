// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun LocalAccessSettings() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var existing by remember { mutableStateOf(runCatching { LocalAccessCredentialStore.mode(context) }) }
    var mode by remember { mutableStateOf(existing.getOrNull() ?: LocalAccessMode.PIN) }
    var current by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ustaw własny PIN lub hasło do tej aplikacji. Nie używaj danych dostępu do innych usług.")
        if (existing.isFailure) {
            Text("Nie można odczytać ustawień blokady lokalnej.")
            return@Column
        }
        Text(if (existing.getOrNull() == null) "Blokada lokalna nie jest ustawiona."
            else "Aktywna blokada lokalna: ${if (existing.getOrNull() == LocalAccessMode.PIN) "PIN" else "hasło"}.")
        Text("Zapomniane hasło lub PIN: nie ma automatycznego odzyskiwania. Zachowaj zaszyfrowaną kopię danych.")
        OutlinedButton(enabled = !busy, onClick = {
            mode = LocalAccessMode.PIN; secret = ""; confirm = ""
        }) { Text("PIN (6–12 cyfr)") }
        OutlinedButton(enabled = !busy, onClick = {
            mode = LocalAccessMode.PASSWORD; secret = ""; confirm = ""
        }) { Text("Hasło (10–128 znaków)") }
        if (existing.getOrNull() != null) {
            OutlinedTextField(
                value = current, onValueChange = { if (it.length <= 128) current = it },
                modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                label = { Text("Dotychczasowy PIN lub hasło aplikacji") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = if (existing.getOrNull() == LocalAccessMode.PIN) KeyboardType.NumberPassword else KeyboardType.Password)
            )
        }
        val keyboard = if (mode == LocalAccessMode.PIN) KeyboardType.NumberPassword else KeyboardType.Password
        OutlinedTextField(
            value = secret, onValueChange = { if (it.length <= 128) secret = it },
            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
            label = { Text(if (mode == LocalAccessMode.PIN) "Nowy PIN aplikacji" else "Nowe hasło aplikacji") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard)
        )
        OutlinedTextField(
            value = confirm, onValueChange = { if (it.length <= 128) confirm = it },
            modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
            label = { Text("Powtórz nowy PIN lub hasło") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard)
        )
        Button(enabled = !busy && secret.isNotEmpty() && secret == confirm &&
            (existing.getOrNull() == null || current.isNotEmpty()), onClick = {
            val next = secret.toCharArray()
            val old = current.toCharArray()
            val selected = mode
            secret = ""; confirm = ""; current = ""
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    try {
                        if (!LocalAccessCredentialStore.validSecret(selected, next)) {
                            null
                        } else {
                            LocalAccessCredentialStore.configure(context, selected, next, old)
                        }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    } finally {
                        next.fill('\u0000'); old.fill('\u0000')
                    }
                }
                existing = runCatching { LocalAccessCredentialStore.mode(context) }
                status = when (result) {
                    LocalAccessResult.SUCCESS -> "Zapisano blokadę lokalną. Będzie wymagana przy następnym wejściu."
                    LocalAccessResult.THROTTLED -> "Zbyt wiele prób. Spróbuj później."
                    LocalAccessResult.INVALID -> "Dotychczasowy PIN lub hasło nie jest poprawne."
                    else -> "Nie zapisano blokady. Sprawdź wymagania i spróbuj ponownie."
                }
                busy = false
            }
        }) { Text(if (busy) "Zapisywanie…" else "Zapisz PIN lub hasło") }
        if (status.isNotBlank()) Text(status)
    }
}
