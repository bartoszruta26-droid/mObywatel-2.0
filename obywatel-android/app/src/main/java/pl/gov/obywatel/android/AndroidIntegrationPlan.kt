// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Non-executable backlog. Existing features elsewhere are not disabled by this catalog. */
internal data class AndroidIntegrationPlanEntry(val id: String, val title: String, val priority: String)

internal data class AndroidIntegrationCapability(val id: String, val title: String, val parentId: String, val technology: String)
internal data class AndroidIntegrationSection(val number: Int, val title: String, val capabilities: List<AndroidIntegrationCapability>)

internal object AndroidIntegrationPlan {
    const val status = "W przygotowaniu"
    const val developmentPriority = "AI"
    val entries = listOf(
        AndroidIntegrationPlanEntry("AND-01", "Udostępnianie dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-02", "Odbieranie dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-03", "Systemowy katalog dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-04", "Drukowanie dokumentów", "P1"),
        AndroidIntegrationPlanEntry("AND-05", "Podpisywanie i weryfikacja PDF", "P1"),
        AndroidIntegrationPlanEntry("AND-06", "OCR, zdjęcia i skany", "P1"),
        AndroidIntegrationPlanEntry("AND-07", "Kontakty Androida", "P2"),
        AndroidIntegrationPlanEntry("AND-08", "Kalendarz Androida", "P2"),
        AndroidIntegrationPlanEntry("AND-09", "Skróty aplikacji", "P2"),
        AndroidIntegrationPlanEntry("AND-10", "Widżety Androida", "P2"),
        AndroidIntegrationPlanEntry("AND-11", "Kafelki szybkich ustawień", "P2"),
        AndroidIntegrationPlanEntry("AND-12", "Biometria i Android Keystore", "P2"),
        AndroidIntegrationPlanEntry("AND-13", "Powiadomienia i zadania okresowe", "P2"),
        AndroidIntegrationPlanEntry("AND-14", "Autofill i Credential Manager", "P3"),
        AndroidIntegrationPlanEntry("AND-15", "Bluetooth, BLE, NFC i Quick Share", "P3"),
        AndroidIntegrationPlanEntry("AND-16", "App Links i Deep Links", "P2"),
        AndroidIntegrationPlanEntry("AND-17", "Głos, ASR i TTS", "AI"),
        AndroidIntegrationPlanEntry("AND-18", "Integracja usług i automatyzacji", "P3"),
        AndroidIntegrationPlanEntry("AND-19", "Mapy, edytory i komunikatory", "P3"),
        AndroidIntegrationPlanEntry("AND-20", "Wymiana między aplikacjami", "P3")
    )

    /** Each item is a separate inert entry, mapped to an existing backlog task. */
    val sections = listOf(
        AndroidIntegrationSection(1, "1. Udostępnianie dokumentów innym aplikacjom", listOf(
            AndroidIntegrationCapability("share_single", "Udostępnij jeden dokument", "AND-01", "ACTION_SEND"),
            AndroidIntegrationCapability("share_multiple", "Udostępnij wiele dokumentów", "AND-01", "ACTION_SEND_MULTIPLE"),
            AndroidIntegrationCapability("view_external", "Otwórz dokument w innej aplikacji", "AND-01", "ACTION_VIEW"),
            AndroidIntegrationCapability("file_provider", "Bezpieczne udostępnianie plików", "AND-01", "FileProvider; tymczasowe uprawnienia URI"),
            AndroidIntegrationCapability("documents_provider", "Systemowy dostawca dokumentów", "AND-03", "DocumentsProvider"),
            AndroidIntegrationCapability("saf", "Dostęp do plików lokalnych i chmurowych", "AND-06", "Storage Access Framework"),
            AndroidIntegrationCapability("create_document", "Zapisz dokument w wybranym miejscu", "AND-01", "ACTION_CREATE_DOCUMENT"),
            AndroidIntegrationCapability("open_document", "Wybierz pojedynczy plik", "AND-06", "ACTION_OPEN_DOCUMENT"),
            AndroidIntegrationCapability("open_tree", "Wybierz katalog dokumentów", "AND-06", "ACTION_OPEN_DOCUMENT_TREE"),
            AndroidIntegrationCapability("share_receipt", "Przekaż wystawiony rachunek PDF", "AND-01", "Sharesheet: poczta, chmura, komunikator"),
            AndroidIntegrationCapability("share_mail", "Przekaż dokument do poczty", "AND-19", "Sharesheet"),
            AndroidIntegrationCapability("share_cloud", "Przekaż dokument do chmury", "AND-18", "Sharesheet / SAF"),
            AndroidIntegrationCapability("share_messenger", "Przekaż dokument do komunikatora", "AND-19", "Sharesheet"),
            AndroidIntegrationCapability("share_print", "Przekaż dokument do drukowania", "AND-04", "Print Framework")
        )),
        AndroidIntegrationSection(2, "2. Systemowy katalog dokumentów", listOf(
            AndroidIntegrationCapability("provider_root", "mObywatelska 2.0 w systemowym wyborze plików", "AND-03", "DocumentsProvider; tylko świadomie udostępnione zasoby"),
            AndroidIntegrationCapability("provider_recent", "Ostatnio udostępnione dokumenty", "AND-03", "queryRecentDocuments; wyłącznie dozwolone zasoby"),
            AndroidIntegrationCapability("provider_search", "Wyszukaj udostępnione dokumenty", "AND-03", "querySearchDocuments"),
            AndroidIntegrationCapability("provider_receipts", "Rachunki", "AND-03", "Katalog udostępniania"),
            AndroidIntegrationCapability("provider_signed", "Dokumenty podpisane", "AND-03", "Katalog udostępniania"),
            AndroidIntegrationCapability("provider_personal", "Dokumenty osobiste", "AND-03", "Katalog udostępniania"),
            AndroidIntegrationCapability("provider_church", "Dokumenty kościelne", "AND-03", "Katalog udostępniania"),
            AndroidIntegrationCapability("provider_professional", "Dokumenty zawodowe", "AND-03", "Katalog udostępniania"),
            AndroidIntegrationCapability("provider_foundation", "Dokumenty fundacji", "AND-03", "Katalog udostępniania"),
            AndroidIntegrationCapability("provider_medical", "Dokumenty medyczne", "AND-03", "Katalog udostępniania"),
            AndroidIntegrationCapability("provider_certificates", "Certyfikaty publiczne", "AND-03", "Bez kluczy prywatnych i sekretów"),
            AndroidIntegrationCapability("provider_archive", "Archiwum", "AND-03", "Tylko jawnie wybrane pliki; bez automatycznego eksportu kopii"),
            AndroidIntegrationCapability("provider_attachment", "Wybierz dokument jako załącznik w innej aplikacji", "AND-03", "SAF / ACTION_OPEN_DOCUMENT"),
            AndroidIntegrationCapability("provider_revoke", "Cofnij dostęp do udostępnionych dokumentów", "AND-03", "Polityka dostępu i unieważnianie uprawnień")
        )),
        AndroidIntegrationSection(3, "3. Odbieranie dokumentów z innych aplikacji", listOf(
            AndroidIntegrationCapability("receive_send", "Odbierz pojedynczy udostępniony plik", "AND-02", "ACTION_SEND"),
            AndroidIntegrationCapability("receive_multiple", "Odbierz wiele udostępnionych plików", "AND-02", "ACTION_SEND_MULTIPLE"),
            AndroidIntegrationCapability("receive_view", "Otwórz za pomocą mObywatelskiej 2.0", "AND-02", "ACTION_VIEW"),
            AndroidIntegrationCapability("receive_save", "Zapisz odebrany dokument w katalogu", "AND-02", "Potwierdzony import"),
            AndroidIntegrationCapability("receive_ocr", "Rozpoznaj tekst OCR odebranego dokumentu", "AND-06", "OCR i podgląd"),
            AndroidIntegrationCapability("receive_sign", "Podpisz odebrany PDF", "AND-05", "PAdES"),
            AndroidIntegrationCapability("receive_verify", "Zweryfikuj podpis odebranego PDF", "AND-05", "PAdES / walidacja"),
            AndroidIntegrationCapability("receive_edit", "Uzupełnij dokument", "AND-06", "Edytor i zatwierdzenie pól"),
            AndroidIntegrationCapability("receive_print", "Wydrukuj odebrany dokument", "AND-04", "Print Framework"),
            AndroidIntegrationCapability("receive_qr", "Prześlij odebrany dokument kodem QR", "AND-15", "Istniejący transfer QR; integralność i zgoda")
        )),
        AndroidIntegrationSection(4, "4. Pozostałe mechanizmy integracji systemowej", listOf(
            AndroidIntegrationCapability("print_framework", "Systemowe drukowanie dokumentów", "AND-04", "Print Framework / PrintDocumentAdapter"),
            AndroidIntegrationCapability("pdf_sign", "Podpis elektroniczny PDF", "AND-05", "PAdES i kontrola dostępu do klucza"),
            AndroidIntegrationCapability("pdf_verify", "Weryfikacja podpisów PDF", "AND-05", "Walidacja"),
            AndroidIntegrationCapability("photo_picker", "Wybierz zdjęcia i skany", "AND-06", "Photo Picker"),
            AndroidIntegrationCapability("camera_scan", "Skanowanie aparatem", "AND-06", "Aparat / OCR"),
            AndroidIntegrationCapability("contacts", "Kontakty Androida", "AND-07", "Contacts Provider"),
            AndroidIntegrationCapability("vcard", "Import i eksport vCard", "AND-07", "SAF / Contacts Provider"),
            AndroidIntegrationCapability("calendar", "Kalendarz Androida", "AND-08", "Calendar Provider / ACTION_INSERT"),
            AndroidIntegrationCapability("autofill", "Automatyczne uzupełnianie formularzy", "AND-14", "Autofill Framework"),
            AndroidIntegrationCapability("credential_manager", "Hasła i klucze dostępu", "AND-14", "Credential Manager; bez eksportu sekretów"),
            AndroidIntegrationCapability("shortcuts", "Skróty do dokumentów", "AND-09", "App Shortcuts"),
            AndroidIntegrationCapability("widgets", "Widżety ekranu głównego", "AND-10", "App Widgets"),
            AndroidIntegrationCapability("quick_settings", "Kafelki szybkich ustawień", "AND-11", "TileService"),
            AndroidIntegrationCapability("biometric", "Uwierzytelnianie biometryczne", "AND-12", "BiometricPrompt"),
            AndroidIntegrationCapability("keystore", "Bezpieczne przechowywanie kluczy", "AND-12", "Android Keystore"),
            AndroidIntegrationCapability("work_manager", "Zadania okresowe", "AND-13", "WorkManager"),
            AndroidIntegrationCapability("bluetooth", "Bluetooth", "AND-15", "Uprawnienia i wybór odbiorcy"),
            AndroidIntegrationCapability("ble", "Bluetooth Low Energy", "AND-15", "BLE"),
            AndroidIntegrationCapability("nfc", "Komunikacja NFC", "AND-15", "NFC"),
            AndroidIntegrationCapability("app_links", "Zweryfikowane odnośniki aplikacji", "AND-16", "App Links"),
            AndroidIntegrationCapability("deep_links", "Bezpośrednie otwieranie funkcji", "AND-16", "Deep Links"),
            AndroidIntegrationCapability("asr", "Polecenia głosowe i rozpoznawanie mowy", "AND-17", "SpeechRecognizer / ASR; istniejąca ścieżka AI"),
            AndroidIntegrationCapability("tts", "Synteza mowy i odczytywanie tekstu", "AND-17", "TTS; istniejąca ścieżka AI"),
            AndroidIntegrationCapability("content_provider", "Kontrolowana wymiana danych", "AND-20", "ContentProvider"),
            AndroidIntegrationCapability("aidl", "Komunikacja między procesami", "AND-20", "AIDL"),
            AndroidIntegrationCapability("notifications", "Powiadomienia systemowe", "AND-13", "NotificationManager"),
            AndroidIntegrationCapability("maps", "Otwieranie map", "AND-19", "Intents"),
            AndroidIntegrationCapability("editors", "Otwieranie edytorów dokumentów", "AND-19", "Intents")
        )),
        AndroidIntegrationSection(5, "5. Ekran główny Androida — widżety i skróty", listOf(
            AndroidIntegrationCapability("widget_identity", "Widżet: Tożsamość", "AND-10", "Skrót bez danych osobowych"),
            AndroidIntegrationCapability("widget_receipt", "Widżet: Wystaw rachunek", "AND-10", "Skrót"),
            AndroidIntegrationCapability("widget_scan", "Widżet: Skanuj", "AND-10", "Skrót"),
            AndroidIntegrationCapability("widget_sign", "Widżet: Podpisz PDF", "AND-10", "Skrót"),
            AndroidIntegrationCapability("widget_owd", "Widżet: Wymiana OWD", "AND-10", "Skrót"),
            AndroidIntegrationCapability("widget_mail", "Widżet: Poczta", "AND-10", "Skrót"),
            AndroidIntegrationCapability("widget_transactions", "Widżet: Transakcje", "AND-10", "Skrót"),
            AndroidIntegrationCapability("widget_documents", "Widżet: Dokumenty", "AND-10", "Skrót"),
            AndroidIntegrationCapability("shortcut_receipt", "Skrót pod ikoną: Wystaw rachunek", "AND-09", "App Shortcuts"),
            AndroidIntegrationCapability("shortcut_scan", "Skrót pod ikoną: Zeskanuj dokument", "AND-09", "App Shortcuts"),
            AndroidIntegrationCapability("shortcut_sign", "Skrót pod ikoną: Podpisz PDF", "AND-09", "App Shortcuts"),
            AndroidIntegrationCapability("shortcut_identity", "Skrót pod ikoną: Dokument tożsamości", "AND-09", "App Shortcuts")
        )),
        AndroidIntegrationSection(6, "6. Współpraca z innymi aplikacjami", listOf(
            AndroidIntegrationCapability("nextcloud_files", "Nextcloud Files", "AND-18", "Dokumenty i synchronizacja"),
            AndroidIntegrationCapability("nextcloud_contacts", "Nextcloud Contacts", "AND-07", "CardDAV"),
            AndroidIntegrationCapability("nextcloud_calendar", "Nextcloud Calendar", "AND-08", "CalDAV"),
            AndroidIntegrationCapability("nextcloud_tables", "Nextcloud Tables", "AND-18", "Rejestry i zestawienia"),
            AndroidIntegrationCapability("gmail", "Gmail", "AND-19", "Wiadomości i załączniki"),
            AndroidIntegrationCapability("thunderbird", "Thunderbird", "AND-19", "Dokumenty i korespondencja"),
            AndroidIntegrationCapability("word", "Microsoft Word", "AND-19", "Edycja dokumentów"),
            AndroidIntegrationCapability("collabora", "Collabora Office", "AND-19", "Edycja dokumentów lokalnych"),
            AndroidIntegrationCapability("acrobat", "Adobe Acrobat", "AND-19", "Obsługa PDF"),
            AndroidIntegrationCapability("termux", "Termux", "AND-18", "Jawny ograniczony kontrakt; bez dowolnych poleceń"),
            AndroidIntegrationCapability("tasker", "Tasker", "AND-18", "Autoryzowana automatyzacja"),
            AndroidIntegrationCapability("macrodroid", "MacroDroid", "AND-18", "Autoryzowana automatyzacja"),
            AndroidIntegrationCapability("quick_share", "Quick Share", "AND-15", "Bezpośrednie udostępnianie plików przez system"),
            AndroidIntegrationCapability("chatgpt", "ChatGPT", "AND-19", "Przekazywanie wybranych dokumentów za zgodą"),
            AndroidIntegrationCapability("autopilot", "AutoPilot", "AND-18", "Istniejący backlog Bridge; bez dublowania")
        ))
    )
    private val implemented = setOf(
        "documents_provider", "provider_root", "provider_attachment", "provider_revoke",
        "view_external", "share_mail", "share_cloud", "share_messenger",
        "share_single", "share_multiple", "file_provider", "saf", "create_document",
        "widget_mail", "widget_transactions", "widget_receipt", "widgets", "quick_settings", "calendar", "nfc",
        "print_framework", "share_print",
        "open_document", "share_receipt", "pdf_sign", "pdf_verify",
        "photo_picker", "camera_scan", "contacts", "vcard",
        "keystore", "work_manager", "notifications", "nextcloud_contacts",
        "nextcloud_tables", "chatgpt", "autopilot"
    )
    val pending = sections.mapNotNull { section ->
        val remaining = section.capabilities.filterNot { it.id in implemented }
        if (remaining.isEmpty()) null else section.copy(capabilities = remaining)
    }

    val capabilities: List<AndroidIntegrationCapability> get() = sections.flatMap { it.capabilities }
    fun findCapability(id: String?): AndroidIntegrationCapability? = capabilities.firstOrNull { it.id == id }
}

@Composable
internal fun AndroidIntegrationPlanSection(inlineDetails: Boolean = false, onOpenCapability: (String) -> Unit = {}) {
    CollapsibleGraphicSettingsSection("Integracja z Androidem — w przygotowaniu") {
        Text("Priorytet rozwoju: AI. Poniższe rozszerzenia są zaplanowane; istniejące funkcje pozostają dostępne.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        var query by rememberSaveable { mutableStateOf("") }
        OutlinedTextField(value = query, onValueChange = { query = it },
            label = { Text("Szukaj integracji") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("android-integration-search"))
        val filtered = AndroidIntegrationPlan.pending.map { section ->
            section.copy(capabilities = section.capabilities.filter {
                query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) ||
                    it.technology.contains(query.trim(), ignoreCase = true) ||
                    it.id.contains(query.trim(), ignoreCase = true)
            })
        }.filter { it.capabilities.isNotEmpty() }
        Text("Funkcje: ${filtered.sumOf { it.capabilities.size }} / ${AndroidIntegrationPlan.pending.sumOf { it.capabilities.size }}",
            style = MaterialTheme.typography.bodySmall)
        if (filtered.isEmpty()) Text("Nie znaleziono funkcji.")
        filtered.forEach { section ->
            CollapsibleGraphicSettingsSection(section.title) {
                section.capabilities.forEach { capability ->
                    if (inlineDetails) {
                        androidx.compose.runtime.key(capability.id) {
                            InlineMenuEntry(capability.title, capability.technology + " • W przygotowaniu",
                                "android-integration-${capability.id}") { collapse ->
                                AndroidIntegrationPreparationScreen(capability, embedded = true, onBack = collapse)
                            }
                        }
                    } else IntegrationFeatureTile(capability.title, capability.technology,
                        modifier = Modifier.testTag("android-integration-${capability.id}"),
                        iconRes = when (section.number) {
                            1 -> R.drawable.lib_ic_document
                            2 -> R.drawable.lib_ic_folder
                            3 -> R.drawable.lib_ic_download
                            4 -> R.drawable.lib_ic_settings
                            5 -> R.drawable.lib_ic_wallet
                            6 -> R.drawable.lib_ic_cloud
                            else -> R.drawable.lib_ic_document
                        },
                        onClick = { onOpenCapability(capability.id) })
                }
            }
        }
    }
}

/** Dedicated information screen; no implementation is invoked. */
@Composable
internal fun AndroidIntegrationPreparationScreen(capability: AndroidIntegrationCapability, embedded: Boolean = false, onBack: () -> Unit) {
    val spec = AndroidIntegrationWorkPlan.spec(capability.parentId)
    val section = AndroidIntegrationWorkPlan.sectionFor(capability)
    var showIllustration by androidx.compose.runtime.saveable.rememberSaveable(capability.id) { androidx.compose.runtime.mutableStateOf(false) }
    Column(
        (if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp))
            .testTag("android-integration-preparation"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!embedded) TextButton(onClick = onBack, modifier = Modifier.testTag("android-integration-back")) {
            Text("‹  Powrót do ustawień")
        }
        Text(capability.title, style = MaterialTheme.typography.headlineSmall)
        IntegrationInfoCard(AndroidIntegrationPlan.status) {
            Text("Planowany zakres: ${capability.technology}")
            Text("Zadanie: ${capability.parentId}", style = MaterialTheme.typography.bodySmall)
            Text(if (capability.parentId == "AND-17") "Rozwój w ramach priorytetowej ścieżki AI."
                else "To rozszerzenie nie jest jeszcze dostępne. Obecny priorytet rozwoju: funkcje AI.")
            Text("Działające funkcje aplikacji pozostają dostępne w dotychczasowych miejscach.",
                style = MaterialTheme.typography.bodySmall)
        }
        IntegrationInfoCard("Planowany przebieg") {
            IntegrationFlowDiagram(spec.flow)
            Text(spec.input, style = MaterialTheme.typography.bodySmall)
            if (AndroidIntegrationWorkPlan.illustration(section) != null) {
                TextButton(onClick = { showIllustration = !showIllustration }) {
                    Text(if (showIllustration) "Ukryj ilustrację" else "Pokaż ilustrację")
                }
                if (showIllustration) IntegrationIllustration(section)
            }
        }
        IntegrationInfoCard("Bezpieczeństwo i prywatność") {
            Text(spec.security)
        }
        IntegrationInfoCard("Warunki uruchomienia funkcji") {
            Text(AndroidIntegrationExecutionPlan.acceptanceFor(capability.id),
                modifier = Modifier.testTag("android-integration-acceptance"))
            Text("Bramka wspólna: ${spec.acceptance}", style = MaterialTheme.typography.bodySmall)
            val prerequisites = AndroidIntegrationExecutionPlan.prerequisitesFor(capability.parentId)
            Text("Zależności: " + if (prerequisites.isEmpty()) "brak dodatkowych" else prerequisites.sorted().joinToString(),
                style = MaterialTheme.typography.bodySmall)
        }
        IntegrationInfoCard("Lista prac do wykonania") {
            val ids = AndroidIntegrationExecutionPlan.taskIds(capability.id)
            AndroidIntegrationExecutionPlan.stages.forEachIndexed { index, stage ->
                Text("${stage.title} · ${ids[index]}", style = MaterialTheme.typography.titleSmall)
                Text(stage.description, style = MaterialTheme.typography.bodySmall)
                Text("Zaplanowane", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
