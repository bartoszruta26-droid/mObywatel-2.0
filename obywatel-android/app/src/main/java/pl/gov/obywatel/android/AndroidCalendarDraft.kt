// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal fun calendarWindow(date: LocalDate?, instant: Long?, advance: Int): Pair<Long,Long> {
    require((date == null) != (instant == null))
    if (date == null) {
        require(advance == 0)
        val start = requireNotNull(instant)
        return start to Math.addExact(start, 30L * 60_000)
    }
    require(advance in listOf(0,7,30))
    val day = date.minusDays(advance.toLong())
    fun midnight(d: LocalDate) = d.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    return midnight(day) to midnight(day.plusDays(1))
}

@Composable
internal fun CalendarDraftButton(label: String, date: LocalDate?, instant: Long?) {
    val context = LocalContext.current
    var show by remember(label,date,instant) { mutableStateOf(false) }
    TextButton(onClick = { show = true }) { Text("Dodaj do kalendarza") }
    if (!show) return
    var advance by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf(if (date == null) "Przypomnienie" else "Sprawdź ważność dokumentu") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { show = false },
        title = { Text("Wydarzenie w kalendarzu") },
        text = {
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Do kalendarza trafią tytuł i termin. Zapis zatwierdzisz w wybranej aplikacji.")
                OutlinedTextField(title, { title = it.take(160) }, label = { Text("Tytuł wydarzenia") })
                TextButton(onClick = { title = label.take(160) }) { Text("Użyj nazwy z aplikacji") }
                if (date != null) {
                    for (days in listOf(0,7,30)) {
                        val day = date.minusDays(days.toLong())
                        val caption = if (days == 0) "W dniu terminu" else "$days dni wcześniej"
                        TextButton(onClick = { advance = days }) {
                            Text((if (advance == days) "✓ " else "") + caption + " • " +
                                day.format(DateTimeFormatter.ofPattern("dd.MM.uuuu")))
                        }
                    }
                } else {
                    Text(java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",java.util.Locale("pl","PL"))
                        .format(java.util.Date(requireNotNull(instant))) + " • 30 min")
                }
                if (error) Text("Nie można otworzyć kalendarza. Sprawdź dostępność aplikacji kalendarza.")
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                runCatching {
                    val (start,end) = calendarWindow(date,instant,advance)
                    context.startActivity(Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
                        .putExtra(CalendarContract.Events.TITLE,title.trim())
                        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY,date != null)
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME,end))
                }.onSuccess { show = false }.onFailure { error = true }
            }) { Text("Otwórz kalendarz") }
        },
        dismissButton = { TextButton(onClick = { show = false }) { Text("Anuluj") } }
    )
}
