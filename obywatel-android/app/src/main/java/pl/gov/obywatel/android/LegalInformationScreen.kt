// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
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







@Composable
fun LegalInformationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var showVat by rememberSaveable { mutableStateOf(false) }
    var showClergyOffice by rememberSaveable { mutableStateOf(false) }
    var showFundRegulation by rememberSaveable { mutableStateOf(false) }
    var showDetailedPfcModel by rememberSaveable { mutableStateOf(false) }
    var showNonParliamentaryMandate by rememberSaveable { mutableStateOf(false) }
    var showPublicAuthorityPfc by rememberSaveable { mutableStateOf(false) }
    var showMandateCompetency by rememberSaveable { mutableStateOf(false) }
    var showMandateStatute by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showVat || showClergyOffice || showFundRegulation || showDetailedPfcModel || showNonParliamentaryMandate || showPublicAuthorityPfc || showMandateCompetency || showMandateStatute) {
        showVat = false
        showClergyOffice = false
        showFundRegulation = false
        showDetailedPfcModel = false
        showNonParliamentaryMandate = false
        showPublicAuthorityPfc = false
        showMandateCompetency = false
        showMandateStatute = false
    }
    BackHandler(enabled = !showVat && !showClergyOffice && !showFundRegulation && !showDetailedPfcModel && !showNonParliamentaryMandate && !showPublicAuthorityPfc && !showMandateCompetency && !showMandateStatute) { onBack() }

    val rawText = when {
        showVat -> """VAT — EKSPORT, ODLICZENIE I ZWROT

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
        showClergyOffice -> OfficialDocumentContentRepository.legalText(context, "clergy_office", "Treść opracowania nie jest dostępna.")
        showNonParliamentaryMandate -> OfficialDocumentContentRepository.legalText(context, "non_parliamentary_mandate", "Treść opracowania nie jest dostępna.")
        showPublicAuthorityPfc -> OfficialDocumentContentRepository.legalText(context, "public_authority_pfc", "Treść opracowania nie jest dostępna.")
        showMandateCompetency -> OfficialDocumentContentRepository.legalText(context, "mandate_competency", "Treść opracowania nie jest dostępna.")
        showMandateStatute -> OfficialDocumentContentRepository.legalText(context, "mandate_statute", "Treść opracowania nie jest dostępna.")
        showDetailedPfcModel -> OfficialDocumentContentRepository.legalText(context, "detailed_pfc_model", "Treść opracowania nie jest dostępna.")
        showFundRegulation -> OfficialDocumentContentRepository.legalText(context, "pfc_legal_framework_summary", "Treść opracowania nie jest dostępna.")
        else -> OfficialDocumentContentRepository.legalText(context, "legal_information", "Treść informacji prawnych nie jest dostępna.")
    }
    val displayedText = if (showMandateStatute || showFundRegulation || showDetailedPfcModel) markdownToDisplayText(rawText) else rawText
    val pageTitle = when {
        showVat -> "VAT — eksport, odliczenie i zwrot"
        showClergyOffice -> "Duchowny, szafarz i posługa biskupia"
        showNonParliamentaryMandate -> "Interpretacja prawna mandatu nieparlamentarnego"
        showPublicAuthorityPfc -> "Piastowanie organu władzy publicznej i Cel PFC"
        showMandateCompetency -> "Schemat kompetencyjny mandatu nieparlamentarnego"
        showMandateStatute -> "Projekt statutu Urzędu Przedstawiciela Służby Publicznej"
        showDetailedPfcModel -> "Szczegółowy model prawny Celu"
        showFundRegulation -> "Podstawy prawne dotacji i rozliczania Celu PFC"
        else -> "Informacje prawne"
    }
    val sections = displayedText.trim().split("\n")

    Surface(
        modifier = Modifier.fillMaxSize().semantics { paneTitle = pageTitle },
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = {
                    if (showVat || showClergyOffice || showFundRegulation || showDetailedPfcModel || showNonParliamentaryMandate || showPublicAuthorityPfc || showMandateCompetency || showMandateStatute) {
                        showVat = false
        showClergyOffice = false
                        showFundRegulation = false
                        showDetailedPfcModel = false
                        showNonParliamentaryMandate = false
                        showPublicAuthorityPfc = false
                        showMandateCompetency = false
                        showMandateStatute = false
                    } else onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
                }
                Text(
                    pageTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
            }
            if (!showVat && !showClergyOffice && !showFundRegulation && !showDetailedPfcModel && !showNonParliamentaryMandate && !showPublicAuthorityPfc && !showMandateCompetency && !showMandateStatute) {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showVat = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Służba VAT — podstawy prawne", fontWeight = FontWeight.SemiBold)
                        Text("Eksport 0%, odliczenie, zwrot i pomoc humanitarna", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showNonParliamentaryMandate = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Column(Modifier.weight(1f)) {
                            Text("Mandat Posła z Powołania — koncepcja mandatu nieparlamentarnego", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("Powołanie do służby Narodowi, ślubowanie i obywatelskie uczestnictwo w sprawach publicznych", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Icon(Icons.Filled.Description, contentDescription = "Otwórz interpretację")
                    }
                }
                Spacer(Modifier.height(2.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showMandateCompetency = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Schemat kompetencyjny mandatu nieparlamentarnego", fontWeight = FontWeight.SemiBold)
                        Text("Osiem sekcji: źródła mandatu, kolejność czynności, zakres zadań, granice kompetencji, role i kontrola finansowa.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showMandateStatute = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Projekt statutu Urzędu Przedstawiciela Służby Publicznej", fontWeight = FontWeight.SemiBold)
                        Text("Pełny projekt z rozdziałami i załącznikami — treść ładowana z pliku JSON.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showClergyOffice = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Column(Modifier.weight(1f)) {
                            Text("Duchowny, szafarz i posługa biskupia", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Opis modelu posługi, święceń, wieku i dokumentowania urzędu kościelnego", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Icon(Icons.Filled.Description, contentDescription = "Otwórz informacje")
                    }
                }
                Spacer(Modifier.height(2.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showPublicAuthorityPfc = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Column(Modifier.weight(1f)) {
                            Text("Projekt organu służby publicznej i ustanowienie Celu PFC", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Poseł z Powołania jako inicjator Celu, Dyspozytor i wnioskodawca finansowania", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Icon(Icons.Filled.Description, contentDescription = "Otwórz interpretację")
                    }
                }
                Spacer(Modifier.height(2.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showFundRegulation = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Filled.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Podstawy prawne dotacji i rozliczania Celu PFC",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "Ramy prawne, kompetencje właściwego dysponenta, warunki dotacji, ewidencji i rozliczenia",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Icon(Icons.Filled.Description, contentDescription = "Otwórz podstawy prawne")
                    }
                }
                Spacer(Modifier.height(2.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { showDetailedPfcModel = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(Modifier.weight(1f)) {
                            Text("Szczegółowy model prawny Celu", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Rozwinięcie podstaw prawnych, modelu finansowania i odpowiedzialności Dyspozytora", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.Description, contentDescription = "Otwórz szczegółowy model")
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sections.forEach { line ->
                        when {
                            line.isBlank() -> Spacer(Modifier.height(3.dp))
                            line == line.uppercase() && line.length < 110 ->
                                Text(line, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            line.startsWith("• ") ->
                                Text(line, style = MaterialTheme.typography.bodyMedium)
                            else ->
                                Text(line, style = MaterialTheme.typography.bodyMedium)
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
