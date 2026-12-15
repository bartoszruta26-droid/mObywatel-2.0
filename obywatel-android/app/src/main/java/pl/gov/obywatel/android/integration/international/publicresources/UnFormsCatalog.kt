// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.net.URI
import java.text.Normalizer
import java.util.Locale

internal enum class UnFormKind { SUBMISSION_PORTAL, PROCEDURE_GUIDANCE, EVENT_PORTAL }

internal data class UnFormSource(
    val id: String, val title: String, val institution: String,
    val url: String, val kind: UnFormKind, val note: String
)

internal object UnFormsCatalog {
    private val sources = listOf(
        UnFormSource("ohchr-treaty", "Skargi indywidualne do organów traktatowych", "OHCHR", "https://complaints.ohchr.org/", UnFormKind.SUBMISSION_PORTAL, "Dostęp zależy od instrumentu prawnego i warunków dopuszczalności."),
        UnFormSource("ohchr-hrc", "Skarga do Rady Praw Człowieka", "OHCHR", "https://complaints.ohchr.org/", UnFormKind.SUBMISSION_PORTAL, "Odrębna procedura dotycząca poważnych naruszeń praw człowieka."),
        UnFormSource("ohchr-ced", "Pilne działanie w sprawie wymuszonego zaginięcia", "OHCHR", "https://complaints.ohchr.org/", UnFormKind.SUBMISSION_PORTAL, "Wybierz właściwy mechanizm CED w portalu."),
        UnFormSource("ohchr-special", "Zgłoszenie do procedur specjalnych", "OHCHR", "https://spsubmission.ohchr.org/en", UnFormKind.SUBMISSION_PORTAL, "Odrębny kanał przekazywania informacji; nie jest sądem."),
        UnFormSource("ecosoc-ngos", "Status konsultacyjny NGO przy ECOSOC", "ONZ", "https://www.un.org/get-involved/un-and-civil-society", UnFormKind.PROCEDURE_GUIDANCE, "Przejdź do aktualnych instrukcji i systemu iCSO; sprawdź kryteria."),
        UnFormSource("dgc-platform", "Platforma organizacji społeczeństwa obywatelskiego DGC", "ONZ", "https://www.un.org/en/node/229903", UnFormKind.PROCEDURE_GUIDANCE, "Informacje o profilu organizacji i wymaganych dokumentach."),
        UnFormSource("dgc-adhoc", "Akredytacja ad hoc organizacji", "ONZ", "https://www.un.org/en/node/229901", UnFormKind.PROCEDURE_GUIDANCE, "Wymogi zależą od konkretnego wydarzenia."),
        UnFormSource("indico", "Rejestracja na wydarzenia ONZ", "ONZ", "https://indico.un.org/", UnFormKind.EVENT_PORTAL, "Konto nie oznacza zatwierdzenia udziału w wydarzeniu."),
        UnFormSource("unhcr-protection-pl", "Ochrona międzynarodowa w Polsce", "UNHCR", "https://help.unhcr.org/poland/pl/dostep-do-ochrony-miedzynarodowej/", UnFormKind.PROCEDURE_GUIDANCE, "Informacja o procedurze krajowej; decyzje wydają właściwe organy państwa."),
        UnFormSource("unhcr-help-pl", "Pomoc prawna dla uchodźców i migrantów", "UNHCR", "https://help.unhcr.org/poland/pl/jak-znalezc-pomoc/", UnFormKind.PROCEDURE_GUIDANCE, "Informacje o dostępnych usługach i pomocy.")
    )
    private fun normalize(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('ł', 'l')
    fun list(query: String = ""): List<UnFormSource> {
        val terms = normalize(query.take(200)).split(Regex("\\s+")).filter { it.isNotBlank() }
        return sources.filter { source ->
            val text = normalize(listOf(source.id, source.title, source.institution, source.note).joinToString(" "))
            terms.all(text::contains)
        }
    }
    fun officialUri(id: String): URI? = sources.firstOrNull { it.id == id }?.url?.let(::URI)
}
