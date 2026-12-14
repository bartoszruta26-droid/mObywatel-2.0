// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.network.tor

import pl.gov.obywatel.android.ActivityDiagnostics
import pl.gov.obywatel.android.ActivityHistoryStore

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.ui.viewinterop.AndroidView
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material3.OutlinedTextField
import pl.gov.obywatel.android.CommunicationPasswordField
import pl.gov.obywatel.android.DiagnosticComponent
import pl.gov.obywatel.android.verifyStoredCommunicationPassword
import pl.gov.obywatel.android.network.studiaonline.StudiaOnlineCredentialStore
import pl.gov.obywatel.android.network.studiaonline.StudiaOnlineSessionCookies
import pl.gov.obywatel.android.network.studiaonline.StudiaOnlineLoginWebView
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class TouchFriendlyWebView(context: android.content.Context) : WebView(context) {
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Keep the parent Compose verticalScroll from stealing taps and drag gestures
        // while the user is interacting with the embedded browser.
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> parent?.requestDisallowInterceptTouchEvent(true)
        }
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        return handled
    }
}

@Composable
fun StudiaOnlineBulkDownloadScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val runtime = remember(context) { TorDownloadServiceProvider.getRuntime(context) }
    val downloadService = remember(context) { TorDownloadServiceProvider.get(context) }
    val downloader = remember(context) {
        StudiaOnlineBulkDownloader(downloadService, cookieHeaderProvider = {
            StudiaOnlineSessionCookies.currentHeader()
        })
    }
    val store = remember(context) { StudiaOnlineSafStore(context) }
    val credentialStore = remember(context) { StudiaOnlineCredentialStore(context) }
    val savedLogin = remember(context) {
        credentialStore.load()?.let { credentials ->
            credentials.password.fill(Char.MIN_VALUE)
            credentials.username
        }
    }

    DisposableEffect(runtime, downloader) {
        onDispose {
            downloader.stop()
        }
    }

    var firstId by remember { mutableStateOf("1") }
    var lastId by remember { mutableStateOf("100") }
    var intervalSeconds by remember { mutableStateOf(15f) }
    var treeUri by remember { mutableStateOf<Uri?>(null) }
    var running by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Wybierz zakres materiałów i folder docelowy.") }
    var activePause by remember { mutableStateOf<(() -> Unit)?>(null) }
    var activeResume by remember { mutableStateOf<(() -> Unit)?>(null) }
    var activeStop by remember { mutableStateOf<(() -> Unit)?>(null) }
    var progress by remember { mutableStateOf<StudiaOnlineDownloadProgress?>(null) }
    var errorText by remember { mutableStateOf("") }
    var showLogin by remember { mutableStateOf(false) }
    var accountLogin by remember { mutableStateOf(savedLogin.orEmpty()) }
    var accountPassword by remember { mutableStateOf("") }
    var credentialsSaved by remember { mutableStateOf(savedLogin != null) }
    var credentialsMessage by remember { mutableStateOf("") }
    var loginMessage by remember { mutableStateOf("") }
    var sessionCookieCount by remember { mutableStateOf(0) }
    var torDiagnostic by remember { mutableStateOf("Guardian Project Tor nie został jeszcze sprawdzony.") }
    var checkingTor by remember { mutableStateOf(false) }
    var selectedConnectionMode by remember(context) {
        mutableStateOf(DownloadConnectionSettings.get(context))
    }
    fun refreshSessionStatus() {
        sessionCookieCount = StudiaOnlineSessionCookies.count()
    }
    LaunchedEffect(Unit) { refreshSessionStatus() }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            treeUri = uri
            statusText = "Wybrano folder docelowy."
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "‹  Powrót",
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onBack).padding(bottom = 4.dp)
        )
        Text("Archiwum materiałów", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Pobieranie materiałów z serwisu studia-online.pl przez pulę lokalnych klientów Tor. " +
                "Pobieranie jest sekwencyjne: w danym momencie wykonywane jest tylko jedno żądanie.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("Wybrana trasa: ${downloadService.selectedMode.label}", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Diagnostyka Guardian Project Tor") {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !running && !checkingTor && downloadService.selectedMode == DownloadConnectionMode.GUARDIAN_TOR,
                    onClick = {
                        checkingTor = true
                        torDiagnostic = "Uruchamianie Guardian i sprawdzanie wyjścia Tor…"
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (runtime.state == TorState.STOPPED || runtime.state == TorState.FAILED) runtime.start()
                                    val deadline = System.currentTimeMillis() + 120_000L
                                    while (runtime.state != TorState.READY && runtime.state != TorState.FAILED &&
                                        System.currentTimeMillis() < deadline
                                    ) Thread.sleep(250L)
                                    check(runtime.state == TorState.READY) {
                                        "Guardian nie osiągnął READY: ${runtime.failureMessage() ?: runtime.state.name}"
                                    }
                                    val endpoints = runtime.proxyEndpoints()
                                    check(endpoints.isNotEmpty()) { "Guardian nie udostępnił listenera SOCKS." }
                                    val primary = runtime.proxyEndpoint()
                                        ?: error("Guardian nie udostępnił podstawowego portu SOCKS.")
                                    check(TorEndpointProbe.isTor(primary, force = true)) {
                                        "SOCKS odpowiada, ale serwis kontrolny nie potwierdził IsTor=true."
                                    }
                                    "Guardian działa; potwierdzono wyjście Tor. Port SOCKS: ${primary.port}."
                                }.getOrElse { "Test Guardian nie powiódł się: ${it.message ?: it.javaClass.simpleName}" }
                            }
                            torDiagnostic = result
                            checkingTor = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (checkingTor) "Sprawdzanie Tor…" else "Sprawdź Guardian Project Tor") }
                if (downloadService.selectedMode != DownloadConnectionMode.GUARDIAN_TOR) {
                    Text("Test Guardian jest dostępny po jawnym wybraniu trybu Guardian. Orbot i DIRECT nie uruchamiają Guardian.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (checkingTor) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(torDiagnostic, style = MaterialTheme.typography.bodySmall,
                    color = if (torDiagnostic.startsWith("Guardian działa")) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Konto studia-online.pl") {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (sessionCookieCount > 0) "Wykryto $sessionCookieCount ciasteczek dostępnych dla ścieżki pobierania. Nie wyświetlamy ich wartości. Aktywność sesji potwierdzi dopiero odpowiedź serwera."
                    else "Brak ciasteczek sesyjnych. Zaloguj się na stronie, aby pobierać materiały wymagające konta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (credentialsSaved) "Dane logowania są zapisane lokalnie i szyfrowane kluczem AES-256 przechowywanym w Android Keystore."
                    else "Możesz zapisać login i hasło w zaszyfrowanym magazynie tego urządzenia albo zalogować się ręcznie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = accountLogin,
                    onValueChange = { accountLogin = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Login do Studia Online") },
                    singleLine = true,
                    enabled = !running
                )
                CommunicationPasswordField(
                    value = accountPassword,
                    onValueChange = { accountPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "Hasło",
                    enabled = !running
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val candidate = accountPassword.toCharArray()
                            try {
                                credentialStore.save(accountLogin.trim(), candidate)
                                val stored = credentialStore.load()
                                try {
                                    verifyStoredCommunicationPassword(DiagnosticComponent.TOR, candidate, stored?.password)
                                } finally {
                                    stored?.password?.fill(Char.MIN_VALUE)
                                }
                                credentialsSaved = true
                                accountPassword = ""
                                credentialsMessage = "Dane zapisano w zaszyfrowanym magazynie urządzenia."
                            } catch (failure: Exception) {
                                credentialsMessage = "Nie udało się potwierdzić zapisu danych logowania."
                            } finally {
                                candidate.fill(Char.MIN_VALUE)
                            }
                        },
                        enabled = !running && accountLogin.isNotBlank() && accountPassword.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) { Text("Zapisz dane") }
                    OutlinedButton(
                        onClick = {
                            runCatching { credentialStore.clear() }
                                .onSuccess {
                                    accountLogin = ""
                                    accountPassword = ""
                                    credentialsSaved = false
                                    credentialsMessage = "Usunięto zapisane dane logowania."
                                }
                                .onFailure { credentialsMessage = it.message ?: "Nie udało się usunąć danych." }
                        },
                        enabled = !running && credentialsSaved
                    ) { Text("Usuń dane") }
                }
                if (credentialsMessage.isNotBlank()) {
                    Text(credentialsMessage, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showLogin = !showLogin }, modifier = Modifier.weight(1f)) {
                        Text(if (showLogin) "Zamknij logowanie" else "Zaloguj do WSKZ")
                    }
                    OutlinedButton(onClick = ::refreshSessionStatus) {
                        Text("Sprawdź sesję")
                    }
                }
                OutlinedButton(
                    onClick = {
                        // Android's CookieManager is shared by WebViews in this app.
                        // Make the scope explicit rather than pretending to clear only WSKZ cookies.
                        CookieManager.getInstance().removeAllCookies {
                            CookieManager.getInstance().flush()
                            sessionCookieCount = 0
                            statusText = "Wyczyszczono ciasteczka WebView aplikacji. Zaloguj się ponownie."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Usuń sesję i ciasteczka WebView")
                }
                Text(
                    "Usunięcie czyści ciasteczka wszystkich witryn używanych przez WebView aplikacji, nie tylko WSKZ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showLogin) {
                    Text(
                        "Logowanie odbywa się na oficjalnej stronie HTTPS. Możesz ręcznie wpisać dane albo uzupełnić formularz zapisanymi danymi. Aplikacja nie omija zabezpieczeń serwisu. WebView korzysta z systemowej trasy sieciowej Androida; pobieranie używa wybranej trasy Tor, Orbot lub bezpośredniej.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (loginMessage.isNotBlank()) {
                        Text(loginMessage, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StudiaOnlineLoginWebView(
                        credentialStore = credentialStore,
                        onStatus = { loginMessage = it },
                        onSessionReady = {
                            refreshSessionStatus()
                            loginMessage = "Odczytano ciasteczka dostępne dla adresu pobierania. Okno logowania pozostaje otwarte. To jeszcze nie potwierdza aktywnej sesji — sprawdzimy ją odpowiedzią serwera podczas pobierania."
                        },
                        onClose = { showLogin = false }
                    )
                }
            }
        }
        pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Trasa pobierania") {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DownloadConnectionMode.values().forEach { mode ->
                        OutlinedButton(
                            onClick = {
                                selectedConnectionMode = mode
                                DownloadConnectionSettings.set(context, mode)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                when (mode) {
                                    DownloadConnectionMode.GUARDIAN_TOR -> if (selectedConnectionMode == mode) "✓ Tor" else "Tor"
                                    DownloadConnectionMode.ORBOT -> if (selectedConnectionMode == mode) "✓ Orbot" else "Orbot"
                                    DownloadConnectionMode.DIRECT -> if (selectedConnectionMode == mode) "✓ Bezpośrednio" else "Bezpośrednio"
                                }
                            )
                        }
                    }
                }
                Text(
                    when (selectedConnectionMode) {
                        DownloadConnectionMode.GUARDIAN_TOR -> "Pobieranie przez wbudowany klient Guardian Tor."
                        DownloadConnectionMode.ORBOT -> "Pobieranie przez skonfigurowany lokalny port SOCKS5 Orbot."
                        DownloadConnectionMode.DIRECT -> "Pobieranie bez lokalnego proxy Tor; połączenie może nadal podlegać systemowemu VPN."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        pl.gov.obywatel.android.CollapsibleGraphicSettingsSection("Zakres i katalog pobierania") {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = firstId,
                        onValueChange = { firstId = it.filter(Char::isDigit).take(9) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Od numeru") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = lastId,
                        onValueChange = { lastId = it.filter(Char::isDigit).take(9) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Do numeru") },
                        singleLine = true
                    )
                }
                Text("Przerwa między plikami: ${intervalSeconds.toInt()} s")
                Slider(
                    value = intervalSeconds,
                    onValueChange = { intervalSeconds = it },
                    valueRange = 2f..120f,
                    steps = 58
                )
                OutlinedButton(
                    onClick = { folderPicker.launch(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconLabel(
                        "Folder docelowy: ${if (treeUri == null) "nie wybrano" else "wybrany"}",
                        Icons.Filled.Archive
                    )
                }
                val first = firstId.toIntOrNull()
                val last = lastId.toIntOrNull()
                val validRange = first != null && last != null && first > 0 && last >= first &&
                    last.toLong() - first.toLong() + 1L <= StudiaOnlineDownloadCatalog.MAX_RANGE_SIZE
                Button(
                    enabled = !running && treeUri != null && validRange,
                    onClick = {
                        val items = runCatching {
                            StudiaOnlineDownloadCatalog.fromRange(firstId.toInt(), lastId.toInt())
                        }.getOrElse {
                            errorText = it.message ?: "Nieprawidłowy zakres."
                            return@Button
                        }
                        val destination = treeUri ?: return@Button
                        running = true
                        paused = false
                        errorText = ""
                        progress = null
                        val diagnosticStartedAt = android.os.SystemClock.elapsedRealtime()
                        scope.launch {
                            activePause = { downloader.pause() }
                            activeResume = { downloader.resume() }
                            activeStop = { downloader.stop() }
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    downloader.run(
                                        items = items,
                                        cooldownMs = intervalSeconds.toLong() * 1_000L,
                                        save = { item, bytes -> store.save(destination, item, bytes) },
                                        onProgress = { update ->
                                            scope.launch(Dispatchers.Main.immediate) {
                                                progress = update
                                                paused = update.paused
                                            }
                                        }
                                    )
                                }
                                progress = result
                                ActivityHistoryStore.record(context, "Pliki", "Zakończono pobieranie materiałów",
                                    details = "Pobrano: ${result.succeeded.size}; błędy: ${result.failed.size}",
                                    outcome = if (result.finished && result.failed.isEmpty()) "Powodzenie" else "Częściowo")
                                ActivityDiagnostics.record(context, "studia.download", "Pobieranie zbiorcze materiałów",
                                    if (result.finished && result.failed.isEmpty()) "Powodzenie" else "Częściowo",
                                    android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt)
                                statusText = if (result.finished) "Pobieranie zakończone." else "Zadanie zatrzymane."
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                ActivityHistoryStore.record(context, "Pliki", "Pobieranie materiałów", outcome = "Anulowano")
                                ActivityDiagnostics.record(context, "studia.download", "Pobieranie zbiorcze materiałów", "Anulowano",
                                    android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, cancelled)
                                throw cancelled
                            } catch (failure: Exception) {
                                ActivityHistoryStore.record(context, "Pliki", "Pobieranie materiałów", outcome = "Błąd")
                                ActivityDiagnostics.record(context, "studia.download", "Pobieranie zbiorcze materiałów", "Błąd",
                                    android.os.SystemClock.elapsedRealtime() - diagnosticStartedAt, failure)
                                errorText = failure.message ?: "Błąd pobierania."
                            } finally {
                                withContext(Dispatchers.IO) { runCatching { runtime.stop() } }
                                running = false
                                paused = false
                                activePause = null
                                activeResume = null
                                activeStop = null
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconLabel("Rozpocznij pobieranie", Icons.Filled.PlayArrow)
                }
            }
        }

        if (running) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val nextPaused = !paused
                        if (nextPaused) activePause?.invoke() else activeResume?.invoke()
                        paused = nextPaused
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    IconLabel(
                        if (paused) "Wznów" else "Pauza",
                        if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause
                    )
                }
                OutlinedButton(
                    onClick = {
                        activeStop?.invoke()
                        paused = false
                        statusText = "Zatrzymywanie po bezpiecznym zamknięciu bieżącego żądania…"
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    IconLabel("Zatrzymaj", Icons.Filled.Stop)
                }
            }
        }

        progress?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Postęp: ${it.completed} / ${it.total}", style = MaterialTheme.typography.titleMedium)
                    Text("Etap: ${it.phase}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (it.expectedBytes != null && it.expectedBytes > 0L) {
                        LinearProgressIndicator(
                            progress = (it.downloadedBytes.toFloat() / it.expectedBytes.toFloat()).coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (it.currentId != null && !it.paused && !it.finished) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (it.currentId != null && it.phase.contains("Pobieranie")) {
                        Text("Pobrano: ${android.text.format.Formatter.formatFileSize(context, it.downloadedBytes)}" +
                            (it.expectedBytes?.let { size -> " / ${android.text.format.Formatter.formatFileSize(context, size)}" } ?: ""))
                    }
                    Text("Pozostało: ${it.remaining}")
                    Text("Pobrano poprawnie: ${it.succeeded.size}")
                    Text("Błędy: ${it.failed.size}")
                    Text("Sumy SHA-256 zapisanych plików: ${it.sha256ById.size}")
                    it.sha256ById.forEach { (id, checksum) ->
                        Text("Materiał $id · SHA-256: $checksum", style = MaterialTheme.typography.bodySmall)
                    }
                    it.currentId?.let { id -> Text("Aktualny materiał: $id") }
                    if (it.failed.isNotEmpty()) {
                        Text("Szczegóły nieudanych pobrań:", color = MaterialTheme.colorScheme.error)
                        it.failed.forEach { (id, reason) ->
                            Text("Materiał $id: $reason", color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        Text(statusText, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (errorText.isNotBlank()) Text(errorText, color = MaterialTheme.colorScheme.error)
        Text(
            "W repozytorium nie ma katalogu identyfikatorów materiałów. " +
                "Zakres wybierasz jawnie; numery, których serwer nie udostępni, będą pokazane jako błędy. " +
                "Pliki są zapisywane w wybranym folderze z numerem materiału w nazwie.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun IconLabel(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.Icon(icon, contentDescription = null)
        Text(label)
    }
}
