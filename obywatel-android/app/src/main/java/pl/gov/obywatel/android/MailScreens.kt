// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class MailAccountConfig(
    val address: String = "",
    val login: String = "",
    val pop3Host: String = "",
    val pop3Port: String = "995",
    val smtpHost: String = "",
    val smtpPort: String = "465",
    val smtpStartTls: Boolean = false
) {
    fun validated(): MailAccountConfig {
        fun host(value: String) = value.trim().matches(Regex("[A-Za-z0-9.-]{1,253}")) && value.contains(".")
        require(address.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) { "Wpisz poprawny adres e-mail." }
        require(host(pop3Host) && host(smtpHost)) { "Wpisz nazwy serwerów POP3 i SMTP." }
        require((pop3Port.toIntOrNull() ?: 0) in 1..65535 && (smtpPort.toIntOrNull() ?: 0) in 1..65535) { "Nieprawidłowy port." }
        return copy(address = address.trim(), login = login.trim().ifBlank { address.trim() },
            pop3Host = pop3Host.trim(), smtpHost = smtpHost.trim())
    }
}

internal object MailAccountStore {
    private val store = EncryptedFieldMapStore("owd.mail.config.v1", "mail-config.enc")
    fun load(context: Context): MailAccountConfig? = store.loadStrict(context)["account"]?.let {
        MailAccountConfig(it.getValue("address"), it.getValue("login"), it.getValue("pop3Host"),
            it.getValue("pop3Port"), it.getValue("smtpHost"), it.getValue("smtpPort"),
            it.getValue("smtpStartTls").toBooleanStrict())
    }
    fun save(context: Context, config: MailAccountConfig) {
        val c = config.validated()
        store.save(context, mapOf("account" to mapOf("address" to c.address, "login" to c.login,
            "pop3Host" to c.pop3Host, "pop3Port" to c.pop3Port, "smtpHost" to c.smtpHost,
            "smtpPort" to c.smtpPort, "smtpStartTls" to c.smtpStartTls.toString())))
    }
}

@Composable
internal fun MailSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf(MailAccountConfig()) }
    var ready by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        try {
            config = withContext(Dispatchers.IO) { MailAccountStore.load(context) } ?: MailAccountConfig()
            ready = true
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie można odczytać konfiguracji poczty." }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack, enabled = !busy) { Text("‹ Powrót") }
        Text("Ustawienia poczty", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        CollapsibleGraphicSettingsSection("Konto pocztowe") {
            OutlinedTextField(config.address, { config = config.copy(address = it.take(254)) }, label = { Text("Adres e-mail") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = ready && !busy)
            OutlinedTextField(config.login, { config = config.copy(login = it.take(254)) }, label = { Text("Login (opcjonalny)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = ready && !busy)
        }
        CollapsibleGraphicSettingsSection("Poczta przychodząca — POP3") {
            OutlinedTextField(config.pop3Host, { config = config.copy(pop3Host = it.take(253)) }, label = { Text("Serwer POP3") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = ready && !busy)
            OutlinedTextField(config.pop3Port, { config = config.copy(pop3Port = it.filter(Char::isDigit).take(5)) }, label = { Text("Port POP3") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = ready && !busy)
            Text("TLS wymagany; domyślny port 995.")
        }
        CollapsibleGraphicSettingsSection("Poczta wychodząca — SMTP") {
            OutlinedTextField(config.smtpHost, { config = config.copy(smtpHost = it.take(253)) }, label = { Text("Serwer SMTP") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = ready && !busy)
            OutlinedTextField(config.smtpPort, { config = config.copy(smtpPort = it.filter(Char::isDigit).take(5)) }, label = { Text("Port SMTP") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = ready && !busy)
            Row {
                Checkbox(config.smtpStartTls, { config = config.copy(smtpStartTls = it, smtpPort = if (it) "587" else "465") }, enabled = ready && !busy)
                Text("STARTTLS (zamiast bezpośredniego TLS)")
            }
        }
        CollapsibleGraphicSettingsSection("Uwierzytelnianie i synchronizacja") {
            Text("Adaptery POP3 i SMTP nie są jeszcze podłączone. Na tym etapie aplikacja nie pobiera haseł i nie łączy się z serwerem.")
        }
        Button(enabled = ready && !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            val snapshot = config
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { MailAccountStore.save(context, snapshot) }
                    status = "Zapisano szyfrowaną konfigurację konta."
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (failure: Exception) { status = failure.message ?: "Nie udało się zapisać ustawień." }
                finally { busy = false }
            }
        }) { Text("Zapisz ustawienia") }
        if (status.isNotBlank()) Text(status)
    }
}

@Composable
internal fun MailInboxScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var config by remember { mutableStateOf<MailAccountConfig?>(null) }
    var status by remember { mutableStateOf("Odczytywanie konfiguracji…") }
    LaunchedEffect(Unit) {
        try {
            config = withContext(Dispatchers.IO) { MailAccountStore.load(context) }
            status = if (config == null) "Skonfiguruj konto w Więcej → Ustawienia → Poczta elektroniczna."
                else "Konto skonfigurowane. Odbieranie POP3 i wysyłanie SMTP nie są jeszcze wdrożone."
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Nie można odczytać konfiguracji poczty." }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("‹ Powrót") }
        Text("Poczta elektroniczna", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        config?.let { Text(it.address, fontWeight = FontWeight.Medium) }
        Text(status)
        CollapsibleGraphicSettingsSection("Odebrane") { Text("Oczekiwanie na implementację odbioru POP3.") }
        CollapsibleGraphicSettingsSection("Wysłane") { Text("Oczekiwanie na implementację wysyłania SMTP i lokalnego rejestru.") }
    }
}
