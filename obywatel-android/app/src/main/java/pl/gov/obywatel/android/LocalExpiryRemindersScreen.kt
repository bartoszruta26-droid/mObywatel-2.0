// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun LocalExpiryRemindersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(LocalExpiryReminderScheduler.isEnabled(context)) }
    var entries by remember { mutableStateOf<List<LocalExpiryEntry>?>(null) }
    var message by remember { mutableStateOf("") }

    fun applyEnabled(value: Boolean) {
        runCatching { LocalExpiryReminderScheduler.setEnabled(context, value) }
            .onSuccess {
                enabled = value
                message = if (value) "Włączono lokalne przypomnienia." else "Wyłączono lokalne przypomnienia."
            }
            .onFailure {
                enabled = LocalExpiryReminderScheduler.isEnabled(context)
                message = "Nie udało się zmienić ustawienia. Sprawdź uprawnienia powiadomień."
            }
    }

    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) applyEnabled(true) else message = "Brak zgody na powiadomienia systemowe."
    }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) {
            runCatching { LocalExpiryReminderPlanner.entries(DemoIdentityStore.loadStrict(context), LocalDate.now()) }
        }
        result.onSuccess { entries = it }.onFailure {
            entries = null
            message = "Nie udało się odczytać lokalnego profilu."
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("‹ Powrót") }
        Text("Terminy i powiadomienia", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Daty pochodzą z lokalnie zapisanych pól, nie z rejestrów wystawców. Lista nie potwierdza ważności ani autentyczności dokumentów.",
            style = MaterialTheme.typography.bodyMedium)
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Przypomnienia lokalne", fontWeight = FontWeight.SemiBold)
                    Text("Okna: 90, 30, 7 i 1 dzień. Kontrola okresowa, bez gwarancji dokładnej godziny.",
                        style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = enabled, modifier = Modifier.semantics { contentDescription = "Przypomnienia lokalne" }, onCheckedChange = { value ->
                    if (value && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else applyEnabled(value)
                })
            }
        }
        Text("Powiadomienia nie zawierają nazw dokumentów, dat, numerów ani danych osobowych.",
            style = MaterialTheme.typography.bodySmall)
        if (!LocalExpiryReminderScheduler.canNotify(context)) {
            Text("Powiadomienia systemowe są niedostępne lub wyłączone.", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }.onFailure { message = "Otwórz ustawienia powiadomień ręcznie." }
            }) { Text("Ustawienia systemowe") }
        }
        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
        val current = entries
        if (current == null) {
            Text(if (message.isEmpty()) "Odczytywanie terminów…" else "Terminy nie są obecnie dostępne.")
        } else if (current.isEmpty()) {
            Text("Brak rozpoznanych dat kalendarzowych w obsługiwanych polach profilu.")
        } else {
            val formatter = DateTimeFormatter.ofPattern("dd.MM.uuuu")
            current.forEach { entry ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entry.label, fontWeight = FontWeight.SemiBold)
                        Text(entry.date.format(formatter))
                        Text(when {
                            entry.daysRemaining < 0 -> "Data minęła"
                            entry.daysRemaining == 0L -> "Termin dzisiaj"
                            else -> "Pozostało dni: ${entry.daysRemaining}"
                        }, color = if (entry.daysRemaining <= 7) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
