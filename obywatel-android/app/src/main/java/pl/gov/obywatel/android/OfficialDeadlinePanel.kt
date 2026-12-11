// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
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
internal fun OfficialDeadlinePanel() {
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
