// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Editable working forms for the non-parliamentary civic-service concept.
 * These are private/project records, not instruments that confer public office
 * or statutory powers.
 */
internal val nonParliamentaryMandateDocumentTypes = listOf(
    OfficialDocType(
        "common_rights_nonparliamentary_mandate_act",
        "Akt przyjęcia powołania i ustanowienia mandatu społecznego — projekt",
        listOf(
            "Status dokumentu i wersja",
            "Imię i nazwisko osoby składającej deklarację",
            "Nazwa wspólnoty / organizacji / inicjatywy — jeżeli dotyczy",
            "Rodzaj mandatu: osobiste zobowiązanie / mandat społeczny / mandat organizacyjny",
            "Treść przyjętego powołania do dobrowolnej służby Narodowi",
            "Data i sposób przyjęcia powołania",
            "Podmiot lub osoby powierzające mandat — jeżeli istnieją",
            "Uchwała / porozumienie / inny dokument źródłowy — numer i data",
            "Cel służby i obszar podejmowanych działań",
            "Zakres czynności: konsultacje, petycje, inicjatywy, edukacja i pomoc społeczna",
            "Zakres reprezentacji oraz krąg osób, których stanowisko jest reprezentowane",
            "Wyraźne ograniczenia reprezentacji i czynności wymagających odrębnego umocowania",
            "Okres obowiązywania i zasady aktualizacji",
            "Warunki zakończenia, odwołania lub wygaśnięcia zobowiązania",
            "Zasady jawności, dokumentowania, sprawozdawczości i ochrony danych",
            "Zasady konfliktu interesów, odpowiedzialności i ochrony osób trzecich",
            "Data, miejsce i podpis osoby składającej deklarację",
            "Załączniki i dokumenty źródłowe"
        ),
        "Edytowalny dokument prywatny / społeczny. Dokumentuje przyjęcie dobrowolnego zobowiązania i mandat wewnętrzny lub społeczny. Samodzielnie nie ustanawia organu państwa, mandatu posła na Sejm RP, immunitetu, kompetencji władczych ani prawa do dysponowania środkami publicznymi. Każde umocowanie publiczne wymaga odrębnej, właściwej podstawy prawnej i aktu uprawnionego organu."
    ),
    OfficialDocType(
        "common_rights_nonparliamentary_oath",
        "Protokół dobrowolnego ślubowania służby Narodowi",
        listOf(
            "Status protokołu: projekt / złożono / potwierdzono / odwołano",
            "Imię i nazwisko osoby składającej ślubowanie",
            "Rodzaj służby i deklarowanego mandatu",
            "Treść roty ślubowania",
            "Data i miejsce złożenia ślubowania",
            "Osoba przyjmująca ślubowanie — jeżeli została wskazana",
            "Świadkowie / osoby obecne — dobrowolnie",
            "Sposób utrwalenia: podpis / protokół / nagranie / inny dowód",
            "Numer i data protokołu",
            "Dobrowolnie przyjęte standardy: prawda, sprawiedliwość, pokój, jawność i odpowiedzialność",
            "Zobowiązanie do poszanowania Konstytucji, ustaw, praw i wolności osób trzecich",
            "Ograniczenia: brak przymusu, immunitetu i kompetencji publicznych bez podstawy ustawowej",
            "Podpis osoby składającej ślubowanie",
            "Podpis osoby przyjmującej / świadków — jeżeli dotyczy",
            "Załączniki / dowody złożenia"
        ),
        "Protokół dokumentuje dobrowolne oświadczenie. Nie zastępuje ślubowania poselskiego z art. 104 Konstytucji RP ani ślubowania wymaganego ustawą dla określonej służby lub urzędu. Nie nadaje statusu funkcjonariusza ani uprawnień publicznych."
    ),
    OfficialDocType(
        "common_rights_nonparliamentary_statute",
        "Projekt statutu Urzędu Przedstawiciela Służby Publicznej — dokument edytowalny",
        listOf(
            "Tytuł i wersja projektu statutu",
            "Preambuła: dobro wspólne, służba, godność i prawa człowieka",
            "Rozdział I — nazwa, charakter i cele przedsięwzięcia",
            "Rozdział II — zasady działania i dobrowolność uczestnictwa",
            "Rozdział III — status prawny i granice działania",
            "Rozdział IV — mandat społeczny, powołanie i ślubowanie",
            "Rozdział V — zadania przedstawicielskie, konsultacyjne i edukacyjne",
            "Rozdział VI — struktura organizacyjna i podział ról",
            "Rozdział VII — zasady podejmowania decyzji i dokumentowania",
            "Rozdział VIII — jawność, sprawozdawczość i dostęp do informacji",
            "Rozdział IX — finanse, darowizny, rachunkowość i kontrola",
            "Rozdział X — konflikt interesów, ochrona danych i odpowiedzialność",
            "Rozdział XI — zmiana statutu, zawieszenie i zakończenie działalności",
            "Postanowienia przejściowe i końcowe",
            "Organ / osoby uchwalające statut i podstawa ich umocowania",
            "Data, miejsce, podpisy i wykaz załączników"
        ),
        "Edytowalny projekt statutu do dalszego opracowania. Statut może regulować prywatną organizację, inicjatywę lub wspólnotę w granicach prawa. Sam statut nie tworzy organu władzy publicznej, nie nadaje mandatu parlamentarnego ani kompetencji do wydawania wiążących poleceń lub dysponowania środkami PFC. Jeżeli projekt ma ustanawiać organ publiczny, wymagane jest rozstrzygnięcie w odpowiednim akcie prawnym."
    ),
    OfficialDocType(
        "common_rights_nonparliamentary_competency_scheme",
        "Schemat kompetencyjny mandatu nieparlamentarnego",
        listOf(
            "Poziom I — osobiste powołanie i dobrowolne zobowiązanie",
            "Poziom II — mandat społeczny / organizacyjny i źródło umocowania",
            "Poziom III — funkcja lub urząd ustanowiony właściwym aktem prawnym",
            "Poziom IV — konkretne kompetencje i warunki ich wykonywania",
            "Czynności dopuszczalne bez szczególnego umocowania",
            "Czynności wymagające zgody, umowy, pełnomocnictwa lub uchwały",
            "Kompetencje zastrzeżone dla organów władzy publicznej",
            "Podstawa prawna każdej kompetencji publicznej",
            "Zakres terytorialny, przedmiotowy i czasowy działania",
            "Podział ról: inicjator / reprezentant / koordynator / księgowość / kontrola",
            "Zasady rozdziału obowiązków i kontroli wydatków",
            "Odpowiedzialność, jawność, sprawozdawczość i kontrola",
            "Dokument źródłowy potwierdzający każdą kompetencję",
            "Data przeglądu schematu i osoba odpowiedzialna"
        ),
        "Schemat służy do rozdzielania deklaracji, mandatu społecznego, urzędu ustanowionego prawem i kompetencji. Nie należy wywodzić kompetencji publicznych wyłącznie z osobistego powołania, ślubowania, nazwy funkcji lub statutu prywatnego."
    ),
    OfficialDocType(
        "pfc_goal_definition",
        "Karta ustanowienia Celu w ramach państwowego funduszu celowego — projekt",
        listOf(
            "Nazwa Celu",
            "Państwowy fundusz celowy i ustawa tworząca Fundusz",
            "Właściwy dysponent Funduszu i organ zatwierdzający",
            "Podstawa ustawowa zadania i zgodność z zakresem Funduszu",
            "Problem publiczny i uzasadnienie potrzeby",
            "Cel główny i cele szczegółowe",
            "Beneficjenci i kryteria równego dostępu",
            "Zakres rzeczowy, terytorialny i czasowy",
            "Działania, świadczenia i koszty kwalifikowalne",
            "Proponowany realizator i osoba odpowiedzialna merytorycznie",
            "Proponowany Dyspozytor Celu — wyłącznie w zakresie prawnie powierzonej funkcji",
            "Budżet, źródła finansowania i wkład własny",
            "Mierniki produktu, rezultatu i jakości",
            "Harmonogram i kamienie milowe",
            "Zasady rachunkowości, rozdzielenia źródeł i kontroli",
            "Ryzyka, konflikt interesów i środki zaradcze",
            "Tryb zatwierdzenia, zmiany i zakończenia Celu",
            "Załączniki: kosztorys, plan, regulamin, opinie i dokumenty źródłowe"
        ),
        "Karta projektowa zadania, a nie akt ustanawiający państwowy fundusz celowy ani pozycję jego planu finansowego. Cel może być realizowany w ramach PFC tylko wtedy, gdy mieści się w zadaniach określonych ustawą i zostanie przyjęty w prawnie właściwym trybie. Wpisanie osoby jako proponowanego Dyspozytora nie nadaje jej kompetencji."
    ),
    OfficialDocType(
        "pfc_minister_request",
        "Wniosek do właściwego ministra o rozpatrzenie Celu PFC i trybu jego realizacji",
        listOf(
            "Adresat: minister / dysponent właściwego Funduszu",
            "Dane wnioskodawcy i podstawa reprezentacji",
            "Nazwa i opis proponowanego Celu",
            "Nazwa Funduszu i ustawa tworząca Fundusz",
            "Przepisy określające zadania Funduszu",
            "Uzasadnienie zgodności Celu z ustawowym zakresem Funduszu",
            "Proponowany tryb: dotacja / umowa / konkurs / inny tryb ustawowy",
            "Opis beneficjentów, kryteriów i zasad równego dostępu",
            "Plan rzeczowy, harmonogram i wskaźniki",
            "Wnioskowana kwota i szczegółowy kosztorys",
            "Źródła finansowania: środki publiczne / darowizny / wkład własny — odrębnie",
            "Proponowany realizator i zakres jego odpowiedzialności",
            "Proponowany zakres czynności Dyspozytora — do zatwierdzenia przez uprawniony organ",
            "Propozycja ujęcia zadania w planie finansowym — jeżeli właściwy tryb na to pozwala",
            "Zasady kontroli, rachunkowości, sprawozdawczości i zwrotu środków",
            "Wykaz załączników i dokumentów źródłowych",
            "Żądanie / wniosek końcowy",
            "Data, miejsce, podpis osoby uprawnionej"
        ),
        "Wniosek roboczy. Adresata, tryb, podstawę prawną i załączniki należy dostosować do konkretnego Funduszu. Samo złożenie wniosku nie ustanawia Celu w planie finansowym, nie przyznaje dotacji i nie czyni wnioskodawcy dysponentem PFC."
    )
)
