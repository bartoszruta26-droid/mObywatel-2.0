// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext

internal data class LegalInformationEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val pageTitle: String
)

internal val legalInformationEntries = listOf(
    LegalInformationEntry("legal_information", "Informacje prawne — podstawy ogólne", "Podstawy prawne, prawa obywatelskie i zasady działania aplikacji", "Informacje prawne — podstawy ogólne"),
    LegalInformationEntry("identity_evidence_guide", "Dowody tożsamości — rodzaje i moc dowodowa", "Dokumenty stwierdzające i potwierdzające tożsamość, akty urodzenia, oświadczenia i legitymacje", "Dowody tożsamości — rodzaje i moc dowodowa"),
    LegalInformationEntry("academic_professorship_guide", "Stopnie, tytuły i stanowiska profesorskie", "Profesura bez doktoratu, autonomia uczelni, zagraniczne tytuły i umowy międzynarodowe", "Stopnie, tytuły i stanowiska profesorskie"),
    LegalInformationEntry("catholic_university_legal_framework", "Katolicki uniwersytet i instytut naukowy", "Erygowanie, statut, wolontariat, profesura i uprawnienia naukowe", "Katolicki uniwersytet i instytut naukowy"),
    LegalInformationEntry("vat", "Służba VAT — podstawy prawne", "Eksport 0%, odliczenie, zwrot i pomoc humanitarna", "VAT — eksport, odliczenie i zwrot"),
    LegalInformationEntry("non_parliamentary_mandate", "Mandat Posła z Powołania — koncepcja mandatu nieparlamentarnego", "Powołanie do służby Narodowi, ślubowanie i obywatelskie uczestnictwo w sprawach publicznych", "Interpretacja prawna mandatu nieparlamentarnego"),
    LegalInformationEntry("civic_protection_audit", "Służba obywatelska — ochrona życia, zdrowia i mienia", "Audyt MO, Policji, ochrony prawnej interweniujących, ujęcia obywatelskiego i wolontariatu", "Audyt prawny społecznej służby obywatelskiej"),
    LegalInformationEntry("mandate_competency", "Schemat kompetencyjny mandatu nieparlamentarnego", "Osiem sekcji: źródła mandatu, kolejność czynności, zakres zadań, granice kompetencji, role i kontrola finansowa.", "Schemat kompetencyjny mandatu nieparlamentarnego"),
    LegalInformationEntry("mandate_statute", "Projekt statutu Urzędu Przedstawiciela Służby Publicznej", "Pełny projekt z rozdziałami i załącznikami — treść ładowana z pliku JSON.", "Projekt statutu Urzędu Przedstawiciela Służby Publicznej"),
    LegalInformationEntry("clergy_office", "Duchowny, szafarz i posługa biskupia", "Opis modelu posługi, święceń, wieku i dokumentowania urzędu kościelnego", "Duchowny, szafarz i posługa biskupia"),
    LegalInformationEntry("public_authority_pfc", "Projekt organu służby publicznej i ustanowienie Celu PFC", "Poseł z Powołania jako inicjator Celu, Dyspozytor i wnioskodawca finansowania", "Piastowanie organu władzy publicznej i Cel PFC"),
    LegalInformationEntry("pfc_legal_framework_summary", "Podstawy prawne dotacji i rozliczania Celu PFC", "Ramy prawne, kompetencje właściwego dysponenta, warunki dotacji, ewidencji i rozliczenia", "Podstawy prawne dotacji i rozliczania Celu PFC"),
    LegalInformationEntry("detailed_pfc_model", "Szczegółowy model prawny Celu", "Rozwinięcie podstaw prawnych, modelu finansowania i odpowiedzialności Dyspozytora", "Szczegółowy model prawny Celu"),
)

@Composable
fun LegalInformationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = legalInformationEntries.firstOrNull { it.id == selectedId }
    val pageTitle = selected?.pageTitle ?: "Informacje prawne"
    val goBack: () -> Unit = {
        if (selected != null) selectedId = null else onBack()
    }
    BackHandler(onBack = goBack)

    Surface(
        modifier = Modifier.fillMaxSize().semantics { paneTitle = pageTitle },
        color = MaterialTheme.colorScheme.background
    ) {
        // Separate scroll state for the menu and each document: opening a document
        // starts at its top instead of inheriting the menu's scroll offset.
        key(selected?.id) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
                    }
                    Text(pageTitle, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).semantics { heading() })
                }
                if (selected == null) {
                    legalInformationEntries.forEach { entry ->
                        ProfileActionCard(entry.title, entry.subtitle, Icons.Filled.Description) {
                            selectedId = entry.id
                        }
                    }
                } else {
                    val rawText = when (selected.id) {
                        "identity_evidence_guide" -> runCatching {
                            context.assets.open("content/identity_evidence_guide.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
                        }.getOrDefault("Nie można odczytać opracowania o dowodach tożsamości.")
                        "academic_professorship_guide" -> runCatching {
                            context.assets.open("content/academic_professorship_guide.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
                        }.getOrDefault("Nie można odczytać opracowania o profesurze.")
                        "vat" -> """VAT — EKSPORT, ODLICZENIE I ZWROT

Stawka 0% przy eksporcie towarów
Art. 2 pkt 8 i art. 41 ust. 4–9 i 11 ustawy o VAT oraz art. 146 ust. 1 lit. a–b dyrektywy 2006/112/WE: eksport bezpośredni lub pośredni wymaga spełnienia ustawowych przesłanek, w tym wywozu poza UE i odpowiedniego potwierdzenia celnego. Sam zamiar wywozu nie wystarcza. Art. 41 ust. 6–9 reguluje terminy uzyskania dowodu, rozliczenie i późniejszą korektę.

Odliczenie i zwrot podatku
Art. 86–87 ustawy o VAT oraz art. 168–169 dyrektywy: odliczenie podatku naliczonego zależy od statusu podatnika, związku zakupów z czynnościami dającymi prawo do odliczenia oraz pozostałych przesłanek i ograniczeń ustawowych. Eksport opodatkowany stawką 0% może zachować prawo do odliczenia. Nie istnieje odrębne automatyczne prawo do „odpisu 0%”. Zwrot nadwyżki podatku podlega odrębnym warunkom.

Pomoc humanitarna
Art. 146 ust. 1 lit. c i ust. 2 dyrektywy przewiduje szczególną regulację dostaw na rzecz uznanych organizacji wywożących towary poza UE w ramach działalności humanitarnej, dobroczynnej lub edukacyjnej. Należy sprawdzić krajowe przepisy wykonawcze i warunki uznania organizacji. Sam cel dobroczynny lub posiadanie dokumentu w aplikacji nie nadaje uprawnienia podatkowego.

Osoby fizyczne
Zakup prywatny lub zakup na rzecz potrzebujących nie daje automatycznie prawa do odliczenia VAT. Zwolnienie podmiotowe, stawka 0% i procedura TAX FREE to odrębne instytucje. Przy TAX FREE obowiązują szczególne warunki art. 126–130 ustawy.

Źródła urzędowe do weryfikacji aktualnego brzmienia
https://isap.sejm.gov.pl/isap.nsf/DocDetails.xsp?id=WDU20040540535
https://eur-lex.europa.eu/legal-content/PL/TXT/?uri=CELEX:32006L0112
https://www.podatki.gov.pl/vat/

Informacja ogólna, nie decyzja podatkowa. Przed transakcją należy zweryfikować aktualne przepisy i dokumenty.""".trimIndent()
                        else -> OfficialDocumentContentRepository.legalText(context, selected.id,
                            if (selected.id == "legal_information") "Treść informacji prawnych nie jest dostępna."
                            else "Treść opracowania nie jest dostępna.")
                    }
                    val displayedText = if (selected.id in setOf("mandate_statute", "pfc_legal_framework_summary", "detailed_pfc_model", "catholic_university_legal_framework"))
                        markdownToDisplayText(rawText) else rawText
                    LegalPdfExportButton(selected, displayedText)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            displayedText.trim().split("\n").forEach { line ->
                                when {
                                    line.isBlank() -> Spacer(Modifier.height(3.dp))
                                    line == line.uppercase() && line.length < 110 ->
                                        Text(line, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    else -> Text(line, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Converts the source Markdown of legal documents into readable text for the
 * Compose screen. The original Markdown remains intact in its dedicated file.
 */
private fun markdownToDisplayText(markdown: String): String =
    markdown.lineSequence()
        .map { line ->
            line.trimEnd()
                .replace(Regex("^#{1,6}\\s+"), "")
                .replace(Regex("^>\\s?"), "")
                .replace(Regex("^[-*]\\s+"), "• ")
                .replace(Regex("\\*\\*(.*?)\\*\\*"), "\$1")
                .replace(Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)"), "\$1")
                .replace(Regex("`([^`]+)`"), "\$1")
                .replace(Regex("\\[([^]]+)]\\(([^)]+)\\)"), "\$1 (\$2)")
                .takeUnless { it.trim() == "---" }
                .orEmpty()
        }
        .joinToString("\n")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
