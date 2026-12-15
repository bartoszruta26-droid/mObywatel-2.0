// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.net.URI
import java.text.Normalizer
import java.util.Locale

internal enum class UnFormKind { SUBMISSION_PORTAL, PROCEDURE_GUIDANCE, EVENT_PORTAL, MODEL_FORM, REFERENCE_ONLY }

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
        UnFormSource("who-cso", "Komisja społeczeństwa obywatelskiego WHO — udział organizacji", "WHO", "https://www.who.int/about/collaboration/civil-society-and-ngo-engagement/civil-society-commission/members", UnFormKind.PROCEDURE_GUIDANCE, "Instrukcja oraz odsyłacz do platformy wnioskowej. Sprawdź aktualne warunki."),
        UnFormSource("unhcr-legal-pl", "Bezpłatna pomoc prawna w Polsce", "UNHCR", "https://help.unhcr.org/poland/pl/bezplatna-pomoc-prawna/", UnFormKind.PROCEDURE_GUIDANCE, "Informacja o dostępnych usługach, nie wniosek o ochronę."),
        UnFormSource("ohchr-crc-model", "Model formularza indywidualnej komunikacji CRC (PDF)", "OHCHR", "https://www.ohchr.org/Documents/HRBodies/CRC/ModelCommunicationForm_en.pdf", UnFormKind.MODEL_FORM, "Materiał źródłowy w języku angielskim. Sprawdź aktualny tryb i wersję przed użyciem; dostępność pliku nie została potwierdzona pobraniem."),
        UnFormSource("ecosoc-questionnaire", "Kwestionariusz ECOSOC — materiał poglądowy (PDF)", "ONZ", "https://ecosoc.un.org/sites/default/files/NGO%20Page%20Files/Apply%20for%20Consultative%20Status/Application%20Questionnaire%20-%20Reference%20Only%20-%20English.pdf", UnFormKind.REFERENCE_ONLY, "Wyłącznie do przygotowania odpowiedzi. Nie składać jako części wniosku. Dostępność pliku nie została potwierdzona pobraniem."),
        UnFormSource("unhcr-help-pl", "Pomoc prawna dla uchodźców i migrantów", "UNHCR", "https://help.unhcr.org/poland/pl/jak-znalezc-pomoc/", UnFormKind.PROCEDURE_GUIDANCE, "Informacje o dostępnych usługach i pomocy.")
    )
    private fun normalize(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('ł', 'l')
    fun list(query: String = "", kind: UnFormKind? = null): List<UnFormSource> {
        val terms = normalize(query.take(200)).split(Regex("\\s+")).filter { it.isNotBlank() }
        return sources.filter { source ->
            val text = normalize(listOf(source.id, source.title, source.institution, source.note).joinToString(" "))
            (kind == null || kind == source.kind) && terms.all(text::contains)
        }
    }
    fun officialUri(id: String): URI? = sources.firstOrNull { it.id == id }?.url?.let(::URI)
}
