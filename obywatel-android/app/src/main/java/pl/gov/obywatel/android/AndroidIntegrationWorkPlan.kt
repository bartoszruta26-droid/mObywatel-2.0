// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Planning data only. No handlers, external calls or permission requests. */
internal data class IntegrationWorkSpec(
    val parentId: String,
    val flow: String,
    val input: String,
    val security: String,
    val acceptance: String
)

internal enum class IntegrationReleaseGate {
    AI_FIRST, AUDIT, DESIGN, IMPLEMENTATION, SECURITY_REVIEW, TESTS, READY
}

internal object AndroidIntegrationWorkPlan {
    val specifications = listOf(
        IntegrationWorkSpec("AND-01", "Wybrane dokumenty → potwierdzenie → aplikacja docelowa", "Wybór plików i MIME", "Tymczasowy URI tylko do wybranych plików", "Test pojedynczego/wielu plików, odmowy i braku odbiorcy"),
        IntegrationWorkSpec("AND-02", "Plik zewnętrzny → podgląd → zatwierdzenie importu", "Sprawdzenie rozmiaru, typu i źródła", "Brak zapisu przed zatwierdzeniem", "Test błędnego URI, nieznanego MIME, anulowania i limitów"),
        IntegrationWorkSpec("AND-03", "Katalog → jawny wybór → dostęp systemowy", "Jawny zakres udostępnienia", "Domyślnie brak dostępu do danych prywatnych i sekretów", "Test systemowego pickera, odwołania zgody, blokady i metadanych"),
        IntegrationWorkSpec("AND-04", "Dokument → podgląd → drukowanie", "Wybór stron i drukarki", "Brak automatycznego drukowania", "Test anulowania, braku drukarki i poprawności stron"),
        IntegrationWorkSpec("AND-05", "PDF → weryfikacja → podpis lub raport", "Wybór dokumentu i operacji PAdES", "Klucz prywatny pozostaje chroniony", "Test uszkodzonego PDF, odwołania podpisu i walidacji"),
        IntegrationWorkSpec("AND-06", "Wybór źródła → OCR/podgląd → zapis", "Wybór źródła i kontrola pól", "Odczyt nie potwierdza autentyczności", "Test limitów, błędów OCR i korekty przed zapisem"),
        IntegrationWorkSpec("AND-07", "Kontakt → wybór pól → import/eksport", "Wybiórcze pola i rozpoznawanie duplikatów", "Zgoda przed dostępem i zapisem", "Test odmowy, vCard i duplikatów"),
        IntegrationWorkSpec("AND-08", "Wydarzenie → podgląd → kalendarz", "Wybór kalendarza i strefy czasowej", "Zgoda przed zapisem wydarzenia", "Test duplikatu, odmowy i zmian strefy"),
        IntegrationWorkSpec("AND-09", "Skrót → blokada dostępu → funkcja", "Dozwolone trasy skrótów", "PIN i blokada aplikacji obowiązują", "Test skrótów zablokowanego urządzenia i błędnej trasy"),
        IntegrationWorkSpec("AND-10", "Widżet → dotknięcie → odblokowana funkcja", "Konfiguracja widżetu i skróty", "Bez danych osobowych na pulpicie", "Test zmiany rozmiaru, motywu i blokady"),
        IntegrationWorkSpec("AND-11", "Kafelek systemowy → odblokowanie → funkcja", "Jawny stan usługi systemowej", "Brak dostępu przed odblokowaniem", "Test włączenia, wyłączenia i blokady urządzenia"),
        IntegrationWorkSpec("AND-12", "Uwierzytelnienie → decyzja → chroniona operacja", "Polityka biometrii i kluczy", "Nie omijać istniejącej blokady ani ujawniać sekretów", "Test odmowy, anulowania i unieważnienia klucza"),
        IntegrationWorkSpec("AND-13", "Zadanie → ograniczenia → wynik", "Częstotliwość, zgody i unikalne prace", "Bez treści wrażliwych w powiadomieniach", "Test odmowy uprawnień, duplikacji i przerw"),
        IntegrationWorkSpec("AND-14", "Żądanie → zgoda → dane uwierzytelniające", "Sprawdzenie wersji systemu i zakresu", "Brak eksportu haseł i kluczy", "Test odmowy, braku dostawcy i niezgodnej wersji"),
        IntegrationWorkSpec("AND-15", "Wybór odbiorcy → potwierdzenie → transfer", "Jawne uprawnienia i wybór odbiorcy", "Sprawdzenie integralności i zakresu danych", "Test przerwania, nieautoryzowanego odbiorcy i błędu transferu"),
        IntegrationWorkSpec("AND-16", "Odnośnik → walidacja → dozwolona trasa", "Lista dozwolonych tras i argumentów", "Blokada aplikacji przed ekranem prywatnym", "Test złośliwych parametrów, nieznanych tras i blokady"),
        IntegrationWorkSpec("AND-17", "Mowa/tekst → silnik AI → odpowiedź", "W istniejącym backlogu AI: ASR/TTS i modele lokalne", "Zgoda mikrofonu, kontrola audio i prywatności", "Test offline, anulowania i niedostępnego silnika"),
        IntegrationWorkSpec("AND-18", "Usługa → uwierzytelnienie → jawna operacja", "Konfiguracja integracji i kontrakt operacji", "Brak dowolnych poleceń, sekretów i publicznego portu", "Test odmowy, odwołania zgody, niedostępnej usługi"),
        IntegrationWorkSpec("AND-19", "Wybrane dane → potwierdzenie → aplikacja", "Jawny wybór celu i danych", "Tylko niezbędny zakres URI i danych", "Test braku aplikacji, anulowania i ograniczenia dostępu"),
        IntegrationWorkSpec("AND-20", "Żądanie → autoryzacja → odpowiedź", "Kontrakt i lista dozwolonych operacji IPC", "Domyślna odmowa, bez eksportu prywatnych danych", "Test nieuprawnionego klienta, parametrów i zakresów")
    )
    val deferredGate = IntegrationReleaseGate.AI_FIRST
    fun spec(parentId: String): IntegrationWorkSpec = specifications.single { it.parentId == parentId }
    fun sectionFor(capability: AndroidIntegrationCapability): Int =
        AndroidIntegrationPlan.sections.single { section -> section.capabilities.any { it.id == capability.id } }.number
    fun illustration(section: Int): String? = when (section) {
        1 -> "share_documents.svg"
        2 -> "system_document_catalog.svg"
        3 -> "receive_documents.svg"
        5 -> "android_widget.svg"
        else -> null
    }
    fun gatesFor(capability: AndroidIntegrationCapability): List<IntegrationReleaseGate> =
        if (capability.parentId == "AND-17") IntegrationReleaseGate.entries.filter { it != IntegrationReleaseGate.AI_FIRST }
        else IntegrationReleaseGate.entries.toList()
}
