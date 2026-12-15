// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun MobywatelMcpServerEntry() {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        context.startActivity(Intent(context, MobywatelMcpServerActivity::class.java))
    }, modifier = Modifier.fillMaxWidth()) { Text("Serwer MCP — lokalny test") }
}

class MobywatelMcpServerActivity : ComponentActivity() {
    private var server: MobywatelMcpLocalServer? = null
    private var running by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var status by mutableStateOf("Wyłączony")
    private var shownToken by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Lokalny serwer MCP", style = MaterialTheme.typography.titleLarge)
                        Text("Wersja testowa. Tylko odczyt wersji i katalogu możliwości. Nie udostępnia dokumentów, poczty ani sekretów.")
                        Text(MobywatelMcpLocalServer.URL)
                        Text(status)
                        Button(enabled = !running && !busy, onClick = { startServer() }) { Text("Uruchom lokalnie") }
                        OutlinedButton(enabled = running || busy, onClick = { stopServer() }) { Text("Zatrzymaj") }
                        if (running) {
                            OutlinedButton(enabled = !busy, onClick = { checkServer() }) { Text("Sprawdź lokalną odpowiedź MCP") }
                            TextButton(onClick = {
                                shownToken = if (shownToken == null) server?.token else null
                            }) { Text(if (shownToken == null) "Pokaż tymczasowy token" else "Ukryj token") }
                            shownToken?.let { SelectionContainer { Text(it) } }
                        }
                        Text("Serwer jest dostępny wyłącznie na tym urządzeniu i zostaje zatrzymany przy opuszczeniu ekranu.")
                        TextButton(onClick = { finish() }) { Text("Zamknij") }
                    }
                }
            }
        }
    }

    private fun startServer() {
        if (server != null || busy) return
        val candidate = MobywatelMcpLocalServer(BuildConfig.VERSION_NAME)
        server = candidate
        busy = true
        status = "Uruchamianie"
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { candidate.start() } }
            if (server !== candidate) return@launch
            busy = false
            if (result.isSuccess) {
                running = true
                status = "Uruchomiony lokalnie; połączenie z ChatGPT niezweryfikowane"
            } else {
                stopServer()
                status = "Nie można uruchomić lokalnego serwera"
            }
        }
    }

    private fun checkServer() {
        val candidate = server ?: return
        if (!running || busy) return
        busy = true
        status = "Sprawdzanie odpowiedzi lokalnej"
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { MobywatelMcpSelfCheck.check(candidate) }
            if (server !== candidate) return@launch
            busy = false
            status = if (result) "Lokalna odpowiedź MCP potwierdzona; ChatGPT niezweryfikowane"
                else "Brak potwierdzenia odpowiedzi lokalnej. Sprawdź ustawienia sieci urządzenia."
        }
    }

    private fun stopServer() {
        val old = server
        old?.revoke()
        server = null
        running = false
        busy = false
        shownToken = null
        status = "Wyłączony"
        // Revoke immediately. The bounded transport shutdown finishes off the UI thread.
        if (old != null) Thread { runCatching { old.stop() } }.start()
    }

    override fun onStop() {
        stopServer()
        super.onStop()
    }
}
