// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Safe starter values for editable forms. Personal identifiers, dates, authorities,
 * legal bases, amounts and signatures stay blank until confirmed from genuine sources.
 */
internal fun defaultOfficialDocumentFieldValues(documentId: String): Map<String, String> = when (documentId) {
    "common_rights_nonparliamentary_mandate_act" -> mapOf(
        "f0" to "PROJEKT — dokument prywatny / społeczny",
        "f3" to "Dobrowolne zobowiązanie do służby społecznej / obywatelskiej",
        "f4" to "Przyjmuję dobrowolne zobowiązanie do działania na rzecz dobra wspólnego, z poszanowaniem godności człowieka, praw i wolności wszystkich osób oraz obowiązującego prawa.",
        "f8" to "Służba na rzecz dobra wspólnego; szczegółowy cel i zakres do uzgodnienia oraz udokumentowania.",
        "f9" to "Rozpoznawanie potrzeb, konsultacje, przygotowywanie petycji i propozycji rozwiązań, działania edukacyjne i dobrowolna pomoc społeczna.",
        "f11" to "Dokument nie upoważnia do przymusu, kontroli, wydawania wiążących poleceń, reprezentowania osób bez umocowania ani dysponowania środkami publicznymi.",
        "f14" to "Jawność, rzetelność, pokojowe działanie, rozliczalność, ochrona danych i poszanowanie praw osób trzecich."
    )
    "common_rights_nonparliamentary_oath" -> mapOf(
        "f0" to "PROJEKT PROTOKOŁU — do wypełnienia po dobrowolnym złożeniu oświadczenia",
        "f2" to "Dobrowolna służba społeczna / obywatelska; nie jest to ślubowanie poselskie ani ślubowanie ustawowe.",
        "f3" to "Ślubuję dobrowolnie służyć dobru wspólnemu, działać w prawdzie, sprawiedliwości i pokoju, szanować godność, prawa i wolności każdego człowieka, działać jawnie i odpowiedzialnie oraz przestrzegać Konstytucji i ustaw Rzeczypospolitej Polskiej.",
        "f9" to "Prawda, sprawiedliwość, pokój, jawność, odpowiedzialność, pomocniczość i poszanowanie godności człowieka.",
        "f10" to "Zobowiązanie do działania w granicach prawa oraz poszanowania praw i wolności osób trzecich.",
        "f11" to "Ślubowanie ma charakter dobrowolnego oświadczenia. Nie nadaje urzędu, mandatu parlamentarnego, immunitetu, kompetencji władczych ani uprawnień do środków publicznych."
    )
    "common_rights_nonparliamentary_statute" -> mapOf(
        "f0" to "Projekt statutu — wersja robocza 1.0; pełna treść jest w legal_reference_texts.json.",
        "f14" to "Podmiot uprawniony do uchwalenia statutu i podstawa jego umocowania — do uzupełnienia po weryfikacji.",
        "f15" to "Data, miejsce i podpisy — do uzupełnienia po przyjęciu projektu przez uprawniony podmiot."
    )
    "common_rights_nonparliamentary_competency_scheme" -> mapOf(
        "f0" to "Schemat kompetencyjny — pełna treść jest w legal_reference_texts.json.",
        "f8" to "Zakres terytorialny i przedmiotowy należy określić w akcie źródłowym; bez domniemania właściwości publicznej.",
        "f9" to "Dokument źródłowy każdej kompetencji: przepis, decyzja, uchwała, umowa lub pełnomocnictwo — do dołączenia.",
        "f10" to "Przegląd po zmianie prawa, aktu źródłowego lub zakresu działania.",
        "f11" to "Uwagi, zmiany i wynik weryfikacji — do uzupełnienia."
    )
    "pfc_goal_definition" -> mapOf(
        "f0" to "Cel służby Narodowi — projekt zadania publicznego",
        "f4" to "Opis problemu i dane uzasadniające potrzebę interwencji — do uzupełnienia wiarygodnymi źródłami.",
        "f5" to "Poprawa dostępności i jakości działań służących dobru wspólnemu; cele szczegółowe i wskaźniki do określenia.",
        "f6" to "Grupa beneficjentów do określenia zgodnie z ustawowym zakresem Funduszu i zasadą równego dostępu.",
        "f7" to "Zakres rzeczowy, terytorialny i czasowy — do zatwierdzenia w trybie właściwym dla Funduszu.",
        "f8" to "Działania i koszty muszą odpowiadać zadaniom wskazanym w ustawie tworzącej Fundusz.",
        "f9" to "Realizator do wskazania po weryfikacji formy prawnej, kwalifikowalności i trybu wyboru.",
        "f10" to "Osoba proponowana do funkcji Dyspozytora; powierzenie skuteczne wyłącznie na podstawie aktu właściwego organu.",
        "f14" to "Wyodrębniona ewidencja, kontrola merytoryczna i finansowa, ślad audytowy oraz sprawozdawczość.",
        "f15" to "Ryzyka prawne, finansowe, operacyjne i konflikt interesów; wymagany rejestr ryzyk i działania ograniczające."
    )
    "pfc_minister_request" -> mapOf(
        "f2" to "Wniosek o rozpatrzenie możliwości realizacji Celu służby Narodowi w ramach właściwego państwowego funduszu celowego.",
        "f6" to "Tryb do ustalenia przez właściwy organ na podstawie ustawy tworzącej Fundusz i przepisów szczególnych.",
        "f10" to "Źródła publiczne, darowizny prywatne i wkład własny należy ewidencjonować oddzielnie; kwoty do uzupełnienia.",
        "f12" to "Proponowany realizator i zakres zadań do oceny przez właściwy organ; brak domniemania umocowania.",
        "f13" to "Wniosek o rozpatrzenie możliwości ujęcia zadania w planie finansowym, jeżeli przewiduje to właściwy tryb.",
        "f16" to "Proszę o wskazanie właściwego trybu, podstawy prawnej, wymaganych dokumentów i możliwości rozpatrzenia przedstawionego Celu.",
        "f17" to "Data, miejsce i podpis osoby uprawnionej — do uzupełnienia."
    )
    "common_rights_nonparliamentary_mandate" -> mapOf(
        "f2" to "Deklarowany mandat społeczny / organizacyjny — do opisania na podstawie rzeczywistego aktu lub porozumienia.",
        "f5" to "Zakres reprezentacji wyłącznie w granicach udokumentowanego umocowania; bez kompetencji organu państwa.",
        "f8" to "Zgodnie z dokumentem źródłowym i zasadami podmiotu powierzającego; do uzupełnienia.",
        "f9" to "Uchwała, porozumienie, pełnomocnictwo lub inne dokumenty źródłowe — do dołączenia."
    )
    "pfc_grant_settlement" -> mapOf(
        "f0" to "Sprawozdanie robocze — dane do uzupełnienia po realizacji Celu.",
        "f2" to "Okres sprawozdawczy i termin wynikają z umowy lub instrukcji właściwego dysponenta.",
        "f10" to "Darowizny i wkład własny wykazywać oddzielnie od dotacji publicznej.",
        "f14" to "Oświadczam, że dane zostaną sprawdzone z dokumentacją źródłową przed podpisaniem.",
        "f15" to "Do podpisu osoby uprawnionej po weryfikacji sprawozdania."
    )
    "pfc_regulation_project" -> mapOf(
        "f0" to "Do uzupełnienia: nazwa konkretnego PFC oraz ustawa tworząca Fundusz.",
        "f1" to "Do potwierdzenia: właściwy dysponent Funduszu i organ rozpatrujący wnioski.",
        "f2" to "Cel służby Narodowi — projekt zadania; zgodność z ustawowym zakresem Funduszu wymaga potwierdzenia.",
        "f5" to "Proponowany zakres czynności Dyspozytora; skuteczność wymaga odrębnego aktu właściwego organu.",
        "f6" to "Dobro wspólne, równe traktowanie, jawność, efektywność, oszczędność i rozliczalność.",
        "f9" to "Źródła publiczne, darowizny prywatne i wkład własny — ewidencjonowane odrębnie.",
        "f10" to "Oddzielna ewidencja źródeł, odrębne rachunki lub subkonta zgodnie z wymaganiami prawnymi.",
        "f22" to "Projekt roboczy; organ zatwierdzający, numer, wersja i data wejścia w życie pozostają do uzupełnienia."
    )
    "pfc_funds_entrustment" -> mapOf(
        "f0" to "Cel służby Narodowi — projekt zadania; PFC do wskazania.",
        "f4" to "Podstawa prawna, umowa i akt właściwego organu — do uzupełnienia przed podpisaniem.",
        "f5" to "Proponowane czynności merytoryczne i koordynacyjne, bez domniemania kompetencji publicznych.",
        "f6" to "Uprawnienia wyłącznie w zakresie wyraźnie przyznanym w skutecznym akcie lub umowie.",
        "f7" to "Nie — chyba że konkretny przepis i akt właściwego organu wyraźnie przewidują taki zakres.",
        "f8" to "Rachunek i posiadacz do wpisania wyłącznie na podstawie dokumentu źródłowego.",
        "f9" to "Autoryzacja zgodna z planem finansowym, zasadą rozdziału obowiązków i kontrolą dowodów księgowych.",
        "f15" to "Kontrola, korekta, zwrot środków i odpowiedzialność zgodnie z ustawą, umową i aktem powierzenia.",
    )
    "pfc_grant_application" -> mapOf(
        "f0" to "PFC i właściwy organ — do ustalenia na podstawie konkretnej ustawy i naboru.",
        "f3" to "Cel służby Narodowi — projekt zadania; okres realizacji do określenia.",
        "f4" to "Opis potrzeby, dane źródłowe i zgodność z zadaniami Funduszu — do uzupełnienia i weryfikacji.",
        "f5" to "Cel główny, cele szczegółowe i działania — projekt do konsultacji z właściwym dysponentem.",
        "f7" to "Dyspozytor proponowany; zakres zadań i umocowanie wymagają zatwierdzenia przez właściwy organ.",
        "f8" to "Czynności koordynacyjne i merytoryczne w granicach przyszłej umowy lub aktu powierzenia.",
        "f15" to "Oddzielna ewidencja środków publicznych, darowizn i wkładu własnego.",
        "f17" to "Rozliczenie według warunków właściwego naboru, umowy i przepisów Funduszu."
    )
    else -> emptyMap()
}
