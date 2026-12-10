// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

internal object OfficialDeadlinePlan {
    private val format = DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT)
    fun reminderAt(date: String, advanceDays: Int, zone: ZoneId, now: Long): Long {
        require(advanceDays in 0..90)
        val local = LocalDateTime.parse(date.trim(), format).minusDays(advanceDays.toLong())
        // Reject nonexistent or ambiguous local times instead of silently shifting a deadline.
        val offsets = zone.rules.getValidOffsets(local)
        require(offsets.size == 1) { "Wybierz jednoznaczną godzinę." }
        return local.toInstant(offsets.single()).toEpochMilli().also {
            require(it > now) { "Termin przypomnienia musi być w przyszłości." }
        }
    }
}

@Composable
internal fun NextcloudSettingsScreen(embedded: Boolean = false, onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf<NextcloudAccount?>(null) }
    var server by remember { mutableStateOf("") }
    var login by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var module by remember { mutableStateOf<NextcloudModule?>(null) }
    var items by remember { mutableStateOf<List<NextcloudItem>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var storageError by remember { mutableStateOf(false) }
    fun operation(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            try { block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { status = "Operacja nie powiodła się. Sprawdź HTTPS, adres, hasło aplikacyjne i dostępność modułu." }
            finally { busy = false }
        }
    }
    LaunchedEffect(Unit) {
        try {
            account = withContext(Dispatchers.IO) { NextcloudAccountStore.load(context) }
            server = account?.server.orEmpty()
            login = account?.login.orEmpty()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { storageError = true; status = "Nie można odczytać zaszyfrowanej konfiguracji." }
        finally { loaded = true }
    }
    fun back() {
        if (busy) return
        if (module != null) { module = null; items = emptyList(); status = "" } else onBack()
    }
    BackHandler(enabled = !embedded) { back() }
    Column(if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!embedded) TextButton(onClick = { back() }, enabled = !busy) { Text("‹ Powrót") }
        Text("Ustawienia serwera Nextcloud", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (!loaded || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)
        CollapsibleGraphicSettingsSection("Połączenie z własnym serwerem") {
            if (module != null) Text("Zwiń moduł przed zmianą połączenia.") else {
                    OutlinedTextField(server, { if (it.length <= 2048) server = it }, label = { Text("Adres HTTPS Nextcloud") },
                        modifier = Modifier.fillMaxWidth(), enabled = loaded && !busy, singleLine = true)
                    OutlinedTextField(login, { if (it.length <= 256) login = it }, label = { Text("Nazwa użytkownika") },
                        modifier = Modifier.fillMaxWidth(), enabled = loaded && !busy, singleLine = true)
                    OutlinedTextField(secret, { if (it.length <= 512) secret = it }, label = { Text("Hasło aplikacyjne Nextcloud") },
                        modifier = Modifier.fillMaxWidth(), enabled = loaded && !busy, singleLine = true,
                        visualTransformation = PasswordVisualTransformation())
                    Text("Utwórz osobne hasło aplikacyjne w ustawieniach bezpieczeństwa Nextcloud. Nie wpisuj głównego hasła. Zapis szyfrowany; nie jest udostępniany AI ani AutoPilotowi.")
                    Button(enabled = loaded && !busy && !storageError && secret.isNotBlank() && login.isNotBlank() && server.isNotBlank(),
                        onClick = {
                            val address = server.trim(); val user = login.trim(); val token = secret
                            secret = ""
                            operation {
                                val candidate = NextcloudAccount(address, user, token)
                                withContext(Dispatchers.IO) {
                                    NextcloudClient(candidate).test()
                                    NextcloudAccountStore.save(context, candidate)
                                }
                                account = candidate
                                status = "Połączenie zweryfikowane i zapisane."
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Sprawdź połączenie i zapisz") }
                    if (account != null) {
                        OutlinedButton(enabled = !busy, onClick = {
                            val saved = account ?: return@OutlinedButton
                            operation {
                                withContext(Dispatchers.IO) { NextcloudClient(saved).test() }
                                status = "Serwer potwierdził sesję."
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Test zapisanego połączenia") }
                        TextButton(enabled = !busy, onClick = {
                            operation {
                                withContext(Dispatchers.IO) { NextcloudAccountStore.clear(context) }
                                account = null; secret = ""; login = ""; server = ""
                                status = "Usunięto konfigurację lokalną. Unieważnij hasło aplikacyjne także na serwerze."
                            }
                        }) { Text("Rozłącz i usuń dane połączenia") }
                    }
            }
            }

        CollapsibleGraphicSettingsSection("Moduły Nextcloud") {
            NextcloudModule.entries.forEach { selected ->
                key(selected.name) {
                    InlineMenuEntry(selected.title, selected.protocol, "nextcloud-module-${selected.name}",
                        expandedState = module == selected, enabled = !busy,
                        onExpandedChange = { expanded ->
                            module = if (expanded) selected else null
                            items = emptyList()
                            status = ""
                        }) {
                        Column(Modifier.fillMaxWidth().testTag("nextcloud-detail-${selected.name}"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Protokół: ${selected.protocol}", style = MaterialTheme.typography.bodySmall)
                            val saved = account
                            if (saved == null) Text("Najpierw skonfiguruj i zapisz połączenie z serwerem.")
                            else {
                                OutlinedButton(enabled = !busy, onClick = {
                                    runCatching { uriHandler.openUri(NextcloudUrls.web(NextcloudUrls.base(saved.server), selected).toString()) }
                                        .onFailure { status = "Nie udało się otworzyć modułu w przeglądarce." }
                                }, modifier = Modifier.fillMaxWidth()) { Text("Otwórz moduł Nextcloud w przeglądarce") }
                                if (selected == NextcloudModule.TABLES) {
                                    NextcloudTablesPanel(saved)
                                } else if (selected != NextcloudModule.PASSWORDS) {
                                    Button(enabled = !busy, onClick = {
                                        items = emptyList()
                                        operation {
                                            items = withContext(Dispatchers.IO) {
                                                val client = NextcloudClient(saved)
                                                when (selected) {
                                                    NextcloudModule.FILES -> client.files()
                                                    NextcloudModule.NOTES -> client.notes()
                                                    NextcloudModule.CALENDAR, NextcloudModule.TASKS -> client.calendars()
                                                    else -> emptyList()
                                                }
                                            }
                                            status = "Odczytano ${items.size} pozycji (maksymalnie 200)."
                                        }
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (selected == NextcloudModule.CALENDAR || selected == NextcloudModule.TASKS)
                                            "Pobierz kolekcje CalDAV" else "Pobierz listę")
                                    }
                                    items.forEach { item ->
                                        Card(Modifier.fillMaxWidth()) {
                                            Column(Modifier.padding(16.dp)) {
                                                Text(item.label, fontWeight = FontWeight.Bold)
                                                if (item.detail.isNotBlank()) Text(item.detail, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                            when (selected) {
                                NextcloudModule.PASSWORDS -> Text("Własny magazyn haseł otwiera się w przeglądarce. Natywny adapter sesji, odblokowania i szyfrowania Passwords wymaga dalszej implementacji. Hasła nie są pobierane do AI, schowka ani powiadomień.")
                                NextcloudModule.FILES -> Text("Pierwszy etap: odczyt listy głównego katalogu WebDAV. Nawigacja folderów, pobieranie i zapisywanie plików wymagają dalszego wdrożenia.")
                                NextcloudModule.TABLES -> Text("Odczyt tabel i wierszy, edycja tekstu, liczb, dat, godzin i pól logicznych. Złożone typy pól edytuj w module WWW.")
                                NextcloudModule.NOTES -> Text("Pierwszy etap: lista tytułów i kategorii. Edycja treści, wersjonowanie oraz synchronizacja wymagają dalszego wdrożenia.")
                                NextcloudModule.CALENDAR, NextcloudModule.TASKS -> {
                                    Text("Pierwszy etap: odczyt kolekcji CalDAV. Import zdarzeń i zadań, cykliczność oraz synchronizacja wymagają dalszego wdrożenia.")
                                    CollapsibleGraphicSettingsSection("Termin urzędowy – przypomnienie") { OfficialDeadlinePanel() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficialDeadlinePanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var days by remember { mutableStateOf(7) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Termin urzędowy – przypomnienie", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("Wprowadź zweryfikowany termin. Aplikacja nie oblicza terminów procesowych ani nie potwierdza doręczeń. Czas lokalny: ${ZoneId.systemDefault().id}.")
            OutlinedTextField(title, { if (it.length <= 96) title = it }, label = { Text("Sprawa / czynność") }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
            OutlinedTextField(deadline, { if (it.length <= 16) deadline = it }, label = { Text("Termin: DD.MM.RRRR GG:MM") }, modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true)
            Text("Przypomnij wcześniej:")
            listOf(30, 14, 7, 3, 1, 0).forEach { day ->
                Row(Modifier.fillMaxWidth().clickable(enabled = !busy) { days = day }) {
                    RadioButton(selected = days == day, onClick = { days = day }, enabled = !busy)
                    Text(if (day == 0) "W terminie" else "$day dni wcześniej", modifier = Modifier.padding(top = 12.dp))
                }
            }
            Button(enabled = !busy && title.isNotBlank() && deadline.isNotBlank(), onClick = {
                val label = title.trim(); val date = deadline; val advance = days
                busy = true
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val due = OfficialDeadlinePlan.reminderAt(date, advance, ZoneId.systemDefault(), System.currentTimeMillis())
                            val id = AppNotificationInbox.add(context, InboxCategory.REMINDER, "Termin urzędowy: $label",
                                "Termin podany przez użytkownika: $date. Wyprzedzenie: $advance dni.", due)
                            try { InboxReminderScheduler.schedule(context, id, due) }
                            catch (failure: Exception) { AppNotificationInbox.remove(context, id); throw failure }
                        }
                        status = "Zapisano w centrum powiadomień."; title = ""; deadline = ""
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { status = "Nie zapisano. Sprawdź poprawność daty i czy przypomnienie wypada w przyszłości." }
                    finally { busy = false }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Dodaj przypomnienie") }
            Text("Wymaga zgody Androida na powiadomienia systemowe. Android może opóźniać dostarczenie; kontroluj terminy niezależnie.", style = MaterialTheme.typography.bodySmall)
            if (status.isNotBlank()) Text(status)
        }
    }
}

/** Native Tables browser; no rows are persisted or forwarded to other services. */
@Composable
private fun NextcloudTablesPanel(account: NextcloudAccount) {
    val scope = rememberCoroutineScope()
    var tables by remember(account) { mutableStateOf<List<NextcloudTable>>(emptyList()) }
    var table by remember(account) { mutableStateOf<NextcloudTable?>(null) }
    var columns by remember(account) { mutableStateOf<List<NextcloudTableColumn>>(emptyList()) }
    var rows by remember(account) { mutableStateOf<List<NextcloudTableRow>>(emptyList()) }
    var offset by remember(account) { mutableIntStateOf(0) }
    var busy by remember(account) { mutableStateOf(false) }
    var status by remember(account) { mutableStateOf("") }
    var loaded by remember(account) { mutableStateOf(false) }
    var editing by remember(account) { mutableStateOf(false) }
    var editRow by remember(account) { mutableStateOf<NextcloudTableRow?>(null) }
    var deleteRow by remember(account) { mutableStateOf<NextcloudTableRow?>(null) }
    var draft by remember(account) { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var refreshRequired by remember(account) { mutableStateOf(false) }
    var tableQuery by remember(account) { mutableStateOf("") }
    var rowQuery by remember(account) { mutableStateOf("") }
    var sortColumn by remember(account) { mutableStateOf<Long?>(null) }
    var descending by remember(account) { mutableStateOf(false) }

    fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = ""
        scope.launch {
            try { block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { status = "Nie udało się odczytać danych Tables. Sprawdź dostępność aplikacji, wersję API i uprawnienia." }
            finally { busy = false }
        }
    }
    fun open(target: NextcloudTable, start: Int) = run {
        val result = withContext(Dispatchers.IO) {
            val client = NextcloudClient(account)
            client.tableColumns(target.id) to client.tableRows(target.id, start)
        }
        if (table?.id != target.id) { rowQuery = ""; sortColumn = null; descending = false }
        table = target
        columns = result.first
        rows = result.second
        offset = start
        refreshRequired = false
    }

    fun mutate(target: NextcloudTable, action: (NextcloudClient) -> Unit) = run {
        refreshRequired = true
        try {
            withContext(Dispatchers.IO) { action(NextcloudClient(account)) }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            status = "Nie potwierdzono operacji. Odśwież tabelę przed ponowieniem; zapis mógł dotrzeć do serwera."
            return@run
        }
        try {
            val result = withContext(Dispatchers.IO) { NextcloudClient(account).tableRows(target.id, offset) }
            rows = result
            refreshRequired = false
            status = "Serwer potwierdził operację. Odświeżono wiersze."
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { status = "Serwer potwierdził operację, ale odświeżenie nie powiodło się." }
    }

    CollapsibleGraphicSettingsSection("Dostępne tabele") {
        Button(enabled = !busy, onClick = {
            run {
                tables = withContext(Dispatchers.IO) { NextcloudClient(account).tables() }
                loaded = true
                table = null; columns = emptyList(); rows = emptyList(); offset = 0; refreshRequired = false
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Pobierz listę tabel") }
        if (loaded && tables.isEmpty()) Text("Brak dostępnych tabel.")
        OutlinedTextField(tableQuery, { tableQuery = it.take(160) }, label = { Text("Szukaj tabeli") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        tables.filter { it.title.contains(tableQuery.trim(), ignoreCase = true) }.forEach { entry ->
            OutlinedButton(enabled = !busy, onClick = { open(entry, 0) }, modifier = Modifier.fillMaxWidth()) {
                Text(entry.title + if (entry.rowsCount >= 0) " · ${entry.rowsCount} wierszy" else "")
            }
        }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.error)
    table?.let { current ->
        Text(current.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        TextButton(enabled = !busy, onClick = { open(current, offset) }) { Text("Odśwież tabelę") }
        if (refreshRequired) Text("Odśwież dane przed kolejną zmianą.", color = MaterialTheme.colorScheme.error)
        CollapsibleGraphicSettingsSection("Kolumny") {
            columns.forEach { column -> Text("${column.title} · ${column.type}") }
            if (columns.isEmpty()) Text("Brak kolumn.")
        }
        CollapsibleGraphicSettingsSection("Filtrowanie i sortowanie bieżącej strony") {
            OutlinedTextField(rowQuery, { rowQuery = it.take(160) }, label = { Text("Szukaj w wartościach wierszy") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Filtr i sortowanie dotyczą tylko aktualnie pobranej strony (do 50 wierszy).")
            TextButton(onClick = { sortColumn = null; descending = false }) { Text("Kolejność serwera") }
            columns.forEach { column ->
                Row {
                    RadioButton(selected = sortColumn == column.id, onClick = { sortColumn = column.id })
                    Text(column.title, modifier = Modifier.padding(top = 12.dp))
                }
            }
            Row {
                Checkbox(checked = descending, onCheckedChange = { descending = it }, enabled = sortColumn != null)
                Text("Malejąco", modifier = Modifier.padding(top = 12.dp))
            }
        }
        CollapsibleGraphicSettingsSection("Wiersze") {
            Button(enabled = !busy && !refreshRequired && columns.any { it.supportsNativeEdit }, onClick = {
                editRow = null; draft = emptyMap(); editing = true
            }) { Text("Dodaj wiersz") }
            Text("Od: ${offset + 1} · na stronie: ${rows.size}")
            if (rows.isEmpty()) Text("Brak wierszy na tej stronie.")
            val visibleRows = filterNextcloudTablePage(rows, rowQuery, sortColumn, descending)
            if (rows.isNotEmpty() && visibleRows.isEmpty()) Text("Brak wyników na bieżącej stronie.")
            Text("Widoczne: ${visibleRows.size} z ${rows.size}")
            visibleRows.forEach { row ->
                androidx.compose.runtime.key(row.id) {
                    CollapsibleGraphicSettingsSection("Wiersz ${row.id}") {
                        columns.forEach { column ->
                            Text(column.title, fontWeight = FontWeight.SemiBold)
                            Text(column.displayValue(row.cells[column.id].orEmpty()).ifBlank { "—" })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !busy && !refreshRequired && columns.any { it.supportsNativeEdit }, onClick = {
                                editRow = row; draft = emptyMap(); editing = true
                            }) { Text("Edytuj") }
                            TextButton(enabled = !busy && !refreshRequired, onClick = { deleteRow = row }) { Text("Usuń") }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(enabled = !busy && offset > 0, onClick = { open(current, (offset - NEXTCLOUD_TABLE_PAGE_SIZE).coerceAtLeast(0)) }) { Text("Poprzednia") }
                TextButton(enabled = !busy && rows.size == NEXTCLOUD_TABLE_PAGE_SIZE, onClick = { open(current, offset + NEXTCLOUD_TABLE_PAGE_SIZE) }) { Text("Następna") }
            }
        }
        if (editing) {
            val original = editRow
            val editable = columns.filter { it.supportsNativeEdit }
            AlertDialog(onDismissRequest = { editing = false; draft = emptyMap() },
                title = { Text(if (original == null) "Nowy wiersz" else "Edytuj wiersz ${original.id}") },
                text = {
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Edytor obsługuje tekst, liczby, daty, godziny, pola logiczne i listy wyboru. Pozostałe kolumny nie będą zmieniane.")
                        editable.forEach { column ->
                            val old = original?.cells?.get(column.id).orEmpty()
                            val value = draft[column.id] ?: old
                            if (column.isSingleChoice || column.isMultiChoice) {
                                val selected = runCatching { column.selectedIds(value) }.getOrNull()
                                CollapsibleGraphicSettingsSection(column.title) {
                                    Text(column.displayValue(value).ifBlank { "Nie wybrano" })
                                    if (selected == null || selected.any { id -> column.options.none { it.id == id } }) {
                                        Text("Nieznana poprzednia wartość. Wybierz poprawną opcję lub wyczyść pole.")
                                    }
                                    TextButton(onClick = { draft = draft + (column.id to if (column.isMultiChoice) "[]" else "") }) { Text("Wyczyść wybór") }
                                    column.options.forEach { option ->
                                        Row {
                                            if (column.isSingleChoice) {
                                                RadioButton(selected = selected?.contains(option.id) == true, onClick = {
                                                    draft = draft + (column.id to option.id.toString())
                                                })
                                            } else {
                                                Checkbox(checked = selected?.contains(option.id) == true, onCheckedChange = { checked ->
                                                    val known = selected.orEmpty().filter { id -> column.options.any { it.id == id } }.toSet()
                                                    val next = if (checked) known + option.id else known - option.id
                                                    draft = draft + (column.id to org.json.JSONArray(next.sorted()).toString())
                                                })
                                            }
                                            Text(option.label, modifier = Modifier.padding(top = 12.dp))
                                        }
                                    }
                                }
                            } else if (column.type == "selection" && column.subtype == "check") {
                                Text(column.title, fontWeight = FontWeight.SemiBold)
                                listOf("true" to "Tak", "false" to "Nie").forEach { (id, label) ->
                                    Row {
                                        RadioButton(selected = value == id, onClick = { draft = draft + (column.id to id) })
                                        Text(label, modifier = Modifier.padding(top = 12.dp))
                                    }
                                }
                            } else {
                                val invalid = column.id in draft && runCatching { column.encodeInput(value) }.isFailure
                                OutlinedTextField(value, { next ->
                                    if (next.length <= 4000) draft = draft + (column.id to next)
                                }, label = { Text(column.title) }, supportingText = {
                                    Text(if (invalid) "Nieprawidłowa wartość. " + column.inputHint else column.inputHint)
                                }, isError = invalid, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            }
                        }
                    }
                },
                confirmButton = {
                    val changes = draft.filter { (id, value) -> original == null || value != original.cells[id].orEmpty() }
                    val valid = changes.isNotEmpty() && runCatching { NextcloudTablesCodec.textChanges(columns, changes) }.isSuccess
                    TextButton(enabled = !busy && !refreshRequired && valid, onClick = {
                        editing = false; draft = emptyMap()
                        mutate(current) { client ->
                            if (original == null) client.createTableRow(current.id, columns, changes)
                            else client.updateTableRow(current.id, original.id, columns, changes)
                        }
                    }) { Text("Zapisz na serwerze") }
                },
                dismissButton = { TextButton(onClick = { editing = false; draft = emptyMap() }) { Text("Anuluj") } }
            )
        }
        deleteRow?.let { row ->
            AlertDialog(onDismissRequest = { deleteRow = null }, title = { Text("Usunąć wiersz ${row.id}?") },
                text = { Text("Wiersz zostanie usunięty z tabeli „${current.title}” na serwerze Nextcloud.") },
                confirmButton = { TextButton(enabled = !busy && !refreshRequired, onClick = {
                    deleteRow = null
                    mutate(current) { it.deleteTableRow(current.id, row.id) }
                }) { Text("Usuń z serwera") } },
                dismissButton = { TextButton(onClick = { deleteRow = null }) { Text("Anuluj") } })
        }

    }
}
