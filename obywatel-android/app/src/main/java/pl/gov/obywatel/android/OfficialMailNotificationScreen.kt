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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

/** Future IMAP adapter may supply candidates; notification is not proof of delivery. */
internal data class OfficialMailCandidate(
    val source: String,
    val messageReference: String,
    val subject: String,
    val receivedAt: Long
)

internal interface OfficialMailNotificationSource {
    suspend fun findCandidates(): List<OfficialMailCandidate>
}

@Composable
internal fun OfficialMailNotificationScreen(onBack: () -> Unit, onOpenMailSettings: () -> Unit) {
    val context = LocalContext.current
    var accountAddress by remember { mutableStateOf<String?>(null) }
    var accountStatus by remember { mutableStateOf("Sprawdzanie konfiguracji konta…") }
    LaunchedEffect(Unit) {
        try {
            accountAddress = withContext(Dispatchers.IO) { MailAccountStore.load(context)?.address }
            accountStatus = if (accountAddress == null) "Nie skonfigurowano konta pocztowego." else "Konto zapisane. Monitor IMAP nie jest jeszcze podłączony."
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { accountStatus = "Nie można odczytać konfiguracji konta." }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("‹ Powrót do ustawień") }
        Text("Korespondencja urzędowa", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("ePUAP i e-Doręczenia — powiadomienia z poczty", style = MaterialTheme.typography.bodyMedium)
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Integracja IMAP", fontWeight = FontWeight.Bold)
                Text(accountStatus, modifier = Modifier.testTag("official-mail-status"))
                accountAddress?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton(onClick = onOpenMailSettings, modifier = Modifier.fillMaxWidth()) { Text("Ustawienia konta pocztowego") }
            }
        }
        CollapsibleGraphicSettingsSection("Źródła powiadomień") {
            Text("ePUAP — powiadomienia e-mail")
            Text("e-Doręczenia — powiadomienia e-mail")
            Text("Planowane źródła. Nie uruchomiono automatycznego odczytu ani klasyfikacji wiadomości.", style = MaterialTheme.typography.bodySmall)
        }
        CollapsibleGraphicSettingsSection("Rejestr powiadomień") {
            Text("Rejestr nie jest jeszcze podłączony do klienta pocztowego. Brak danych nie oznacza braku nowej korespondencji.")
        }
        CollapsibleGraphicSettingsSection("Zasady działania") {
            Text("Przyszła integracja będzie odczytywać powiadomienia z konta pocztowego za zgodą użytkownika, bez logowania do ePUAP.")
            Text("Powiadomienie e-mail nie jest dowodem doręczenia. Weryfikuj nadawcę i treść w oficjalnej usłudze. Aplikacja nie potwierdza odbioru pisma.")
        }
    }
}
