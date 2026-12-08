// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class ActivityHistoryEntry(
    val id: String,
    val timestamp: Long,
    val category: String,
    val action: String,
    val details: String
)

/**
 * Lekki dziennik diagnostyczny aplikacji. Zapisuje wyłącznie metadane operacji:
 * moduł, nazwę czynności, wynik, czas trwania i typ wyjątku. Nie zapisuje
 * komunikatów wyjątków, ścieżek plików, treści dokumentów ani danych użytkownika.
 *
 * Wpisy trafiają do tego samego lokalnego, szyfrowanego i limitowanego rejestru
 * co historia działań, dzięki czemu nie powstaje drugi, niezabezpieczony magazyn.
 */
internal object ActivityDiagnostics {
    fun record(
        context: Context,
        module: String,
        operation: String,
        outcome: String,
        durationMs: Long? = null,
        error: Throwable? = null
    ) {
        val safeModule = module.filter { it.isLetterOrDigit() || it in "._-" }.take(48)
        val safeOperation = operation.filter { it.isLetterOrDigit() || it in " ._-" }.trim().take(100)
        if (safeModule.isBlank() || safeOperation.isBlank()) return

        val details = buildList {
            add("Moduł: $safeModule")
            durationMs?.let { add("Czas: ${it.coerceAtLeast(0)} ms") }
            error?.let {
                val type = it.javaClass.simpleName.filter(Char::isLetterOrDigit).take(60)
                if (type.isNotBlank()) add("Typ błędu: $type")
            }
        }.joinToString(" • ")

        runCatching {
            ActivityHistoryStore.record(
                context = context,
                category = "Diagnostyka",
                action = safeOperation,
                details = details,
                outcome = outcome
            )
        }
    }
}

internal object ActivityHistoryStore {
    private const val FILE_NAME = "activity-history.enc"
    private const val KEY_ALIAS = "obywatel_activity_history_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    @Synchronized
    fun record(
        context: Context,
        category: String,
        action: String,
        details: String = "",
        outcome: String = "Powodzenie"
    ) {
        val normalizedCategory = category.trim().take(60)
        val normalizedAction = action.trim().take(160)
        require(normalizedCategory.isNotEmpty()) { "Kategoria zdarzenia nie może być pusta." }
        require(normalizedAction.isNotEmpty()) { "Opis zdarzenia nie może być pusty." }
        val normalizedDetails = details.replace(Regex("[\\r\\n\\t]+"), " ").take(500)
        val normalizedOutcome = outcome.trim().take(40)
        val entries = load(context).toMutableList()
        entries.add(0, ActivityHistoryEntry(
            id = java.util.UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            category = normalizedCategory,
            action = normalizedAction,
            details = if (normalizedOutcome.isBlank()) normalizedDetails
                else listOf(normalizedDetails, normalizedOutcome).filter { it.isNotBlank() }.joinToString(" • ")
        ))
        save(context, entries.take(300))
    }

    @Synchronized
    fun load(context: Context): List<ActivityHistoryEntry> = runCatching {
        val file = File(context.noBackupFilesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        val encrypted = file.readBytes()
        require(encrypted.size > 28) { "Uszkodzony plik historii." }
        val iv = encrypted.copyOfRange(0, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val json = JSONArray(String(cipher.doFinal(encrypted.copyOfRange(12, encrypted.size)), Charsets.UTF_8))
        (0 until json.length()).map { i ->
            val item = json.getJSONObject(i)
            ActivityHistoryEntry(
                item.getString("id"), item.getLong("timestamp"),
                item.getString("category"), item.getString("action"),
                item.optString("details")
            )
        }
    }.getOrDefault(emptyList())


    @Synchronized
    fun exportArchive(context: Context): String {
        val items = JSONArray()
        load(context).forEach { entry ->
            items.put(JSONObject().put("id", entry.id).put("timestamp", entry.timestamp)
                .put("category", entry.category).put("action", entry.action).put("details", entry.details))
        }
        return JSONObject().put("version", 1).put("entries", items).toString()
    }

    @Synchronized
    fun importArchive(context: Context, raw: String) {
        val root = JSONObject(raw)
        require(root.optInt("version") == 1) { "Nieobsługiwana wersja historii aktywności." }
        val items = root.optJSONArray("entries") ?: JSONArray()
        val merged = load(context).associateBy { it.id }.toMutableMap()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            val id = item.getString("id")
            require(id.matches(Regex("[A-Fa-f0-9-]{16,64}"))) { "Nieprawidłowy identyfikator wpisu historii." }
            merged[id] = ActivityHistoryEntry(id, item.optLong("timestamp", 0L),
                item.optString("category").take(60), item.optString("action").take(160),
                item.optString("details").take(500))
        }
        save(context, merged.values.sortedByDescending { it.timestamp }.take(300))
    }

    @Synchronized
    fun clear(context: Context) {
        File(context.noBackupFilesDir, FILE_NAME).delete()
    }

    private fun save(context: Context, entries: List<ActivityHistoryEntry>) {
        val json = JSONArray()
        entries.forEach { entry ->
            json.put(JSONObject().apply {
                put("id", entry.id)
                put("timestamp", entry.timestamp)
                put("category", entry.category)
                put("action", entry.action)
                put("details", entry.details)
            })
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.iv + cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val target = File(context.noBackupFilesDir, FILE_NAME)
        val temporary = File(context.noBackupFilesDir, "$FILE_NAME.tmp")
        temporary.writeBytes(encrypted)
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}

internal fun exportActivityHistoryArchive(context: Context): String = ActivityHistoryStore.exportArchive(context)
internal fun importActivityHistoryArchive(context: Context, raw: String) = ActivityHistoryStore.importArchive(context, raw)

@Composable
internal fun ActivityHistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(ActivityHistoryStore.load(context)) }
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Wszystkie") }
    var showClearDialog by remember { mutableStateOf(false) }
    val categories = listOf("Wszystkie", "Nawigacja", "Dokumenty", "Pliki", "Import i eksport", "Certyfikaty", "Diagnostyka", "Ustawienia", "Informacje")
    val visible = entries.filter { entry ->
        (selectedCategory == "Wszystkie" || entry.category == selectedCategory) &&
            (query.isBlank() || entry.action.contains(query, true) ||
                entry.details.contains(query, true) || entry.category.contains(query, true))
    }
    val formatter = remember { SimpleDateFormat("dd.MM.yyyy 'o' HH:mm:ss", Locale("pl", "PL")) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("‹  Więcej", color = androidx.compose.material3.MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable(onClick = onBack).padding(vertical = 5.dp))
        Text("Historia działań", color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold,
            style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
        Text("Lokalny rejestr zdarzeń aplikacji. Zapisywane są czynności nawigacyjne i operacje, które aplikacja jawnie rejestruje.",
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        CollapsibleGraphicSettingsSection("Wyszukiwanie i filtrowanie") {
        OutlinedTextField(value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Szukaj w historii") })
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { category ->
                OutlinedButton(onClick = { selectedCategory = category }) {
                    Text(if (selectedCategory == category) "✓ $category" else category)
                }
            }
        }
        }
        CollapsibleGraphicSettingsSection("Zarządzanie historią") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Zdarzenia: ${visible.size} / ${entries.size}", color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { showClearDialog = true }, enabled = entries.isNotEmpty()) {
                Text("Wyczyść historię")
            }
        }
        }
        CollapsibleGraphicSettingsSection("Zdarzenia (${entries.size})") {
        if (visible.isEmpty()) {
            MoreTileSurface() {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Brak zdarzeń", fontWeight = FontWeight.Bold, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface)
                    Text("Nowe czynności będą pojawiać się tutaj w miarę korzystania z aplikacji.",
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else visible.forEach { entry ->
            MoreTileSurface() {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(entry.category, color = androidx.compose.material3.MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(formatter.format(Date(entry.timestamp)), color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                    }
                    Text(entry.action, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    if (entry.details.isNotBlank()) Text(entry.details, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                }
            }
        }
        }
        Spacer(Modifier.height(8.dp))
    }
    if (showClearDialog) AlertDialog(
        onDismissRequest = { showClearDialog = false },
        title = { Text("Wyczyścić historię?") },
        text = { Text("Usunięte zostaną lokalne wpisy historii działań. Operacja nie usuwa dokumentów ani danych profilu.") },
        confirmButton = {
            Button(onClick = {
                ActivityHistoryStore.clear(context)
                entries = emptyList()
                showClearDialog = false
            }) { Text("Wyczyść") }
        },
        dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Anuluj") } }
    )
}
