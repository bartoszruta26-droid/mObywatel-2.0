// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Schema-backed forms for authentic UN/WHO source records and the user's
 * own international public-service documentation.
 *
 * The forms preserve provenance and do not manufacture UN/WHO credentials,
 * document symbols, state recognition, or public authority.
 */
internal val internationalRepresentationDocumentTypes = listOf(
    OfficialDocType(
        "un_charter_record",
        "Karta źródłowa Karty Narodów Zjednoczonych",
        listOf(
            "Status rekordu: karta źródłowa / projekt analizy",
            "Pełny tytuł aktu",
            "Data podpisania",
            "Data wejścia w życie",
            "Miejsce sporządzenia",
            "Depozytariusz / źródło urzędowe",
            "Zakres przedmiotowy i struktura organów",
            "Wskazane artykuły i zagadnienia",
            "Oficjalny adres źródłowy",
            "Data ostatniej weryfikacji",
            "Uwagi i historia zmian"
        ),
        "Rekord informacyjny dotyczący aktu założycielskiego ONZ. Nie jest dokumentem wystawionym przez ONZ ani samodzielnym źródłem uwierzytelnienia."
    ),
    OfficialDocType(
        "un_official_document_record",
        "Rejestr oficjalnego dokumentu ONZ",
        listOf(
            "Lokalny numer rekordu",
            "Oficjalny symbol dokumentu ONZ",
            "Tytuł dokumentu",
            "Organ wydający / autor",
            "Seria / typ dokumentu",
            "Data publikacji / posiedzenia",
            "Sesja i punkt porządku obrad",
            "Język / wersja",
            "Status dystrybucji",
            "Oficjalny adres URL",
            "Źródło: ODS / UN Digital Library / inne",
            "Data weryfikacji i suma kontrolna",
            "Uwagi"
        ),
        "Symbol ONZ wpisuje się wyłącznie po weryfikacji w ODS lub UN Digital Library. Numer lokalny aplikacji nie może udawać symbolu ONZ."
    ),
    OfficialDocType(
        "un_general_assembly_resolution",
        "Karta rezolucji lub decyzji Zgromadzenia Ogólnego ONZ",
        listOf(
            "Lokalny numer rekordu",
            "Symbol rezolucji / decyzji",
            "Tytuł",
            "Organ: Zgromadzenie Ogólne",
            "Sesja / data przyjęcia",
            "Punkt porządku obrad",
            "Treść i główne postanowienia",
            "Wynik głosowania / tryb przyjęcia",
            "Adresaci i podmioty wykonujące",
            "Charakter i skutki prawne — analiza",
            "Oficjalny adres źródłowy",
            "Powiązane dokumenty",
            "Data weryfikacji"
        ),
        "Rezolucje i decyzje są aktami organu ONZ, ale ich skutki zależą od Karty NZ, kompetencji organu i treści konkretnego dokumentu."
    ),
    OfficialDocType(
        "un_security_council_resolution",
        "Karta rezolucji Rady Bezpieczeństwa ONZ",
        listOf(
            "Lokalny numer rekordu",
            "Symbol rezolucji",
            "Tytuł / sytuacja objęta rezolucją",
            "Organ: Rada Bezpieczeństwa",
            "Data przyjęcia",
            "Podstawa i kontekst posiedzenia",
            "Treść postanowień",
            "Adresaci / państwa / podmioty",
            "Wskazanie postanowień podejmowanych na podstawie rozdziału VI lub VII Karty NZ",
            "Status wykonania / raporty",
            "Oficjalny adres źródłowy",
            "Powiązane posiedzenia i dokumenty",
            "Data weryfikacji"
        ),
        "Karta opisuje konkretną rezolucję. Nie jest decyzją Rady Bezpieczeństwa ani potwierdzeniem obowiązków określonego państwa."
    ),
    OfficialDocType(
        "un_treaty_status_record",
        "Karta statusu traktatu w systemie ONZ",
        listOf(
            "Lokalny numer rekordu",
            "Pełny tytuł traktatu / konwencji",
            "Numer rozdziału / pozycji w UN Treaty Collection",
            "Data przyjęcia / otwarcia do podpisu",
            "Depozytariusz",
            "Podpis danego państwa",
            "Ratyfikacja / zatwierdzenie / przystąpienie",
            "Data wejścia w życie traktatu",
            "Zastrzeżenia / deklaracje / sprzeciwy",
            "Status obowiązywania wobec wskazanego państwa",
            "Oficjalny adres źródłowy",
            "Data ostatniej weryfikacji"
        ),
        "Status traktatu wymaga weryfikacji dla konkretnego państwa, daty, zastrzeżeń i wejścia w życie. Aplikacja nie wydaje poświadczeń depozytariusza."
    ),
    OfficialDocType(
        "un_credentials_dossier",
        "Teczka pełnomocnictw i uwierzytelnienia przedstawiciela",
        listOf(
            "Osoba / skład delegacji",
            "Państwo lub podmiot wysyłający",
            "Organ wystawiający listy uwierzytelniające",
            "Rodzaj dokumentu: credentials / nominacja / nota / pełnomocnictwo",
            "Numer i data dokumentu źródłowego",
            "Podpis i funkcja osoby uprawnionej do wystawienia",
            "Adresat i organ ONZ / konferencja",
            "Data złożenia",
            "Potwierdzenie przyjęcia / wynik badania pełnomocnictw",
            "Zakres reprezentacji i sesja",
            "Oficjalny dowód / adres źródłowy",
            "Status weryfikacji",
            "Uwagi"
        ),
        "Wzór ewidencyjny nie tworzy listów uwierzytelniających. W przypadku przedstawicieli państw przy Zgromadzeniu Ogólnym stosuje się regulamin i procedury ONZ, w tym reguły 27–29."
    ),
    OfficialDocType(
        "un_human_rights_submission",
        "Wystąpienie / zgłoszenie do mechanizmu praw człowieka ONZ",
        listOf(
            "Lokalny numer sprawy",
            "Właściwy mechanizm / organ / procedura",
            "Autor i charakter wystąpienia",
            "Osoba lub podmiot, którego sprawa dotyczy",
            "Zgoda i podstawa przekazania danych",
            "Opis faktów i chronologia",
            "Państwo / obszar / organy, których dotyczy sprawa",
            "Wskazane prawa i instrumenty międzynarodowe",
            "Źródła i dokumenty potwierdzające",
            "Wnioski / postulowane działania",
            "Tryb i wymogi dopuszczalności",
            "Adres wysyłki / oficjalny formularz",
            "Data nadania i potwierdzenie odbioru",
            "Numer referencyjny nadany przez ONZ",
            "Ochrona danych, poufność i ryzyko odwetu"
        ),
        "Wzór wystąpienia autora lub organizacji. Złożenie komunikacji nie oznacza, że ONZ ją przyjęła, potwierdziła zarzuty albo wszczęła postępowanie."
    ),
    OfficialDocType(
        "un_international_memorandum",
        "Memorandum do organu systemu Narodów Zjednoczonych",
        listOf(
            "Numer lokalny i wersja",
            "Autor / podmiot nadawcy",
            "Charakter reprezentacji i źródło umocowania",
            "Adresat / organ ONZ",
            "Tytuł i przedmiot memorandum",
            "Streszczenie wykonawcze",
            "Stan faktyczny i chronologia",
            "Podstawa prawna i dokumenty źródłowe",
            "Analiza kompetencji adresata i dopuszczalności",
            "Wnioski i konkretne postulaty",
            "Wykaz załączników",
            "Oświadczenie o pochodzeniu i statusie dokumentu",
            "Data, podpis i kanał wysyłki",
            "Dowód nadania / odbioru / numer referencyjny"
        ),
        "Pismo własne kierowane do organu ONZ. Nie nadawać mu symbolu A/…, S/… ani statusu dokumentu sesyjnego bez formalnego nadania przez właściwy organ."
    ),
    OfficialDocType(
        "un_human_rights_report",
        "Raport obywatelski o sytuacji praw człowieka",
        listOf(
            "Numer lokalny / wersja",
            "Autorzy i kwalifikacje",
            "Obszar geograficzny i okres raportowania",
            "Cel i zakres raportu",
            "Metodologia i ograniczenia",
            "Źródła pierwotne i wtórne",
            "Opis ustaleń i zdarzeń",
            "Dane ilościowe / jakościowe i sposób weryfikacji",
            "Właściwe normy międzynarodowe",
            "Stanowiska organów / odpowiedzi zainteresowanych",
            "Wnioski i zalecenia",
            "Ochrona źródeł, świadków i danych osobowych",
            "Konflikty interesów i finansowanie",
            "Data publikacji i historia korekt"
        ),
        "Raport autorski lub organizacyjny. Nie jest raportem OHCHR, organu traktatowego ani ONZ, chyba że został formalnie przyjęty lub wydany przez ten organ."
    ),
    OfficialDocType(
        "who_constitution_record",
        "Karta źródłowa Konstytucji Światowej Organizacji Zdrowia",
        listOf(
            "Status rekordu",
            "Pełny tytuł dokumentu",
            "Data przyjęcia",
            "Data wejścia w życie",
            "Organizacja i charakter prawny",
            "Cele i funkcje WHO",
            "Organy zarządzające",
            "Artykuły istotne dla analizowanej sprawy",
            "Oficjalny adres źródłowy",
            "Wersja / poprawki / data weryfikacji",
            "Uwagi"
        ),
        "WHO jest wyspecjalizowaną agencją systemu Narodów Zjednoczonych. Karta opisuje jej konstytucję, mandat i strukturę; nie jest dokumentem wystawionym na rzecz użytkownika."
    ),
    OfficialDocType(
        "who_ihr_status_record",
        "Karta statusu Międzynarodowych Przepisów Zdrowotnych (2005)",
        listOf(
            "Lokalny numer rekordu",
            "Tytuł i wersja tekstu IHR",
            "Rezolucja przyjmująca",
            "Poprawki i daty przyjęcia",
            "Data wejścia w życie wskazanej wersji",
            "Państwo / podmiot, którego status jest analizowany",
            "Status poprawek wobec tego państwa",
            "Zastrzeżenia / odrzucenia / komunikaty",
            "Obowiązujące postanowienia dla wskazanego państwa",
            "Oficjalny tekst i załącznik ze statusem państw",
            "Data ostatniej weryfikacji",
            "Uwagi prawne"
        ),
        "Ważny rekord prawny: WHO publikuje tekst IHR z poprawkami 2014, 2022 i 2024. Data wejścia w życie i zakres obowiązywania muszą być sprawdzane dla każdego państwa oddzielnie."
    ),
    OfficialDocType(
        "who_fctc_status_record",
        "Karta statusu Ramowej konwencji WHO o ograniczeniu użycia tytoniu",
        listOf(
            "Numer lokalny",
            "Pełny tytuł konwencji",
            "Data przyjęcia i wejścia w życie",
            "Depozytariusz",
            "Państwo, którego status dotyczy",
            "Podpis / ratyfikacja / przystąpienie",
            "Zastrzeżenia / deklaracje",
            "Obowiązki i zakres stosowania",
            "Oficjalny adres źródłowy",
            "Data weryfikacji"
        ),
        "Rekord statusu traktatowego. Nie zakładać, że każde państwo jest stroną konwencji; sprawdzić podpis, ratyfikację, wejście w życie i depozytariusza."
    ),
    OfficialDocType(
        "who_pandemic_agreement_status",
        "Karta statusu Porozumienia WHO w sprawie pandemii",
        listOf(
            "Numer lokalny / wersja",
            "Pełny tytuł instrumentu",
            "Organ przyjmujący i data przyjęcia",
            "Status proceduralny: projekt / przyjęty / otwarty do podpisu / obowiązujący",
            "Tekst przyjęty i dokument źródłowy",
            "Status załączników / instrumentów wykonawczych",
            "Podpis / ratyfikacja / przystąpienie danego państwa",
            "Warunki wejścia w życie",
            "Zakres obowiązków po wejściu w życie",
            "Oficjalny adres źródłowy",
            "Data weryfikacji"
        ),
        "Nie oznaczać instrumentu jako obowiązującego wobec państwa bez potwierdzenia podpisu, ratyfikacji, warunków wejścia w życie i statusu depozytariusza."
    ),
    OfficialDocType(
        "who_classification_record",
        "Karta klasyfikacji WHO: ICD / ICF / ICHI",
        listOf(
            "Numer lokalny",
            "Rodzina klasyfikacji: ICD / ICF / ICHI",
            "Pełna nazwa i wersja",
            "Cel i zakres zastosowania",
            "Właściwy organ / źródło WHO",
            "Data wydania / aktualizacji",
            "Zakres kodowania i terminologia",
            "Licencja / warunki użycia / tłumaczenie",
            "Powiązane narzędzia i dokumentacja",
            "Oficjalny adres źródłowy",
            "Data weryfikacji"
        ),
        "Klasyfikacje WHO są standardami terminologicznymi i klasyfikacyjnymi. Nie są same w sobie indywidualną diagnozą, orzeczeniem ani decyzją administracyjną."
    ),
    OfficialDocType(
        "who_guideline_record",
        "Karta wytycznej lub rekomendacji WHO",
        listOf(
            "Numer lokalny",
            "Pełny tytuł wytycznej",
            "Organ / departament WHO",
            "Data publikacji i wersja",
            "Dziedzina i populacja docelowa",
            "Pytanie kliniczne / zdrowia publicznego",
            "Rodzaj rekomendacji i siła zalecenia",
            "Metodyka i jakość dowodów",
            "Warunki stosowania i ograniczenia",
            "Data przeglądu / aktualizacji",
            "Oficjalny adres źródłowy",
            "Uwagi dotyczące prawa krajowego"
        ),
        "Karta indeksuje oficjalną wytyczną WHO. Rekomendacja techniczna nie jest automatycznie przepisem prawa krajowego ani indywidualnym zaleceniem dla pacjenta."
    ),
    OfficialDocType(
        "who_public_health_report",
        "Raport zdrowia publicznego i współpracy z WHO",
        listOf(
            "Numer lokalny / wersja",
            "Autorzy i kwalifikacje",
            "Organizacja / inicjatywa",
            "Adresat i cel raportu",
            "Obszar geograficzny i populacja",
            "Okres analizy",
            "Metodologia i źródła danych",
            "Wyniki i wskaźniki",
            "Odniesienia do dokumentów WHO / ONZ",
            "Analiza i ograniczenia",
            "Rekomendacje i adresaci",
            "Ochrona danych / zgody / etyka",
            "Finansowanie i konflikty interesów",
            "Data, podpisy i historia zmian"
        ),
        "Raport własny, nie raport WHO. Nie ujawniać danych pacjentów ani nie przypisywać autorom akredytacji WHO."
    ),
    OfficialDocType(
        "nations_service_card",
        "Karta służby Posła Narodów",
        listOf(
            "Status i wersja dokumentu",
            "Imię i nazwisko osoby pełniącej służbę",
            "Nazwa funkcji przyjęta w projekcie",
            "Charakter służby i deklarowana misja",
            "Źródło powołania / dokument mandatu",
            "Podmiot lub wspólnota reprezentowana",
            "Zakres terytorialny i przedmiotowy działań",
            "Zakres reprezentacji i ograniczenia",
            "Zasady służby i odpowiedzialności",
            "Powiązany protokół ślubowania",
            "Data rozpoczęcia / okres aktualności",
            "Rejestr czynności i sprawozdań",
            "Oznaczenie pochodzenia dokumentu"
        ),
        "Karta dokumentuje funkcję i zobowiązania w ramach projektu. Zachowuje nazwę „Poseł Narodów”, ale sama nie zastępuje aktu źródłowego ani nie tworzy akredytacji ONZ."
    ),
    OfficialDocType(
        "nations_service_declaration",
        "Deklaracja służby wszystkim narodom",
        listOf(
            "Numer lokalny / wersja",
            "Imię i nazwisko osoby składającej deklarację",
            "Data i miejsce",
            "Treść deklaracji",
            "Zakres służby: prawa człowieka / zdrowie / pokój / pomoc / edukacja",
            "Zasady równości i niedyskryminacji",
            "Zasady jawności, odpowiedzialności i korekty błędów",
            "Forma reprezentacji: własna / organizacyjna / wspólnotowa / państwowa",
            "Źródło umocowania, jeśli dotyczy",
            "Ochrona danych i praw osób trzecich",
            "Podpis i świadkowie — jeżeli dotyczy",
            "Status dokumentu"
        ),
        "Osobista deklaracja służby. Nie jest deklaracją Narodów Zjednoczonych, nominacją Sekretarza Generalnego ani akredytacją."
    ),
    OfficialDocType(
        "nations_appointment_act",
        "Akt przyjęcia powołania do służby narodom",
        listOf(
            "Status dokumentu i wersja",
            "Imię i nazwisko osoby przyjmującej powołanie",
            "Nazwa funkcji i podmiotu powołującego",
            "Dokument / organ źródłowy powołania",
            "Treść przyjętego powołania",
            "Data i sposób przyjęcia",
            "Zakres zadań i odpowiedzialności",
            "Zakres reprezentacji i ograniczenia",
            "Okres obowiązywania i warunki zakończenia",
            "Zasady jawności i sprawozdawczości",
            "Załączniki i dowody źródłowe",
            "Podpisy i data"
        ),
        "Dokument własny dokumentujący przyjęcie powołania. Nie jest aktem nominacji wydanym przez ONZ, WHO ani polski organ państwowy."
    ),
    OfficialDocType(
        "nations_representative_dossier",
        "Teczka przedstawiciela międzynarodowego i mikronacji",
        listOf(
            "Nazwa reprezentowanego podmiotu",
            "Charakter podmiotu i deklarowany status",
            "Dokument ustanowienia / konstytucja / statut",
            "Ludność / wspólnota i sposób określenia",
            "Terytorium / obszar i źródło tytułu do dysponowania",
            "Organy i sposób wykonywania władzy",
            "Zakres niezależności administracyjnej",
            "Stosunki i porozumienia z innymi podmiotami",
            "Uznanie / brak uznania / spory i zastrzeżenia",
            "Akt nominacji przedstawiciela",
            "Pełnomocnictwo / listy uwierzytelniające",
            "Zakres i okres reprezentacji",
            "Oficjalne potwierdzenia / odpowiedzi adresatów",
            "Historia zmian i dokumenty źródłowe"
        ),
        "Teczka ewidencyjna umożliwia dokumentowanie deklarowanej państwowości, ludności, terytorium, organów, tytułu do obszaru, faktycznego władania i relacji międzynarodowych. Nie przesądza automatycznie o statusie prawnomiędzynarodowym."
    ),
    OfficialDocType(
        "nations_humanitarian_mission",
        "Karta misji humanitarnej Posła Narodów",
        listOf(
            "Numer i nazwa misji",
            "Organizator i podstawa ustanowienia",
            "Kierownik / osoby odpowiedzialne",
            "Obszar i okres działania",
            "Społeczność i potrzeby odbiorców",
            "Cel i zakres pomocy",
            "Partnerzy i dokumenty współpracy",
            "Zasoby, budżet i źródła finansowania",
            "Ochrona dzieci i osób wymagających wsparcia",
            "Bezpieczeństwo, zgody i ochrona danych",
            "Plan działań i mierniki",
            "Rejestr pomocy i wydatków",
            "Raport końcowy i działania naprawcze"
        ),
        "Dokument własny organizatora misji. Nie jest mandatem misji ONZ ani upoważnieniem do korzystania z oznaczeń, immunitetów lub przywilejów ONZ."
    ),
    OfficialDocType(
        "nations_annual_service_report",
        "Roczny raport służby na rzecz narodów",
        listOf(
            "Rok i numer raportu",
            "Osoba / organizacja składająca raport",
            "Podstawa i zakres raportowania",
            "Obszary służby",
            "Wykaz działań i wystąpień",
            "Liczba i charakter odbiorców — dane zagregowane",
            "Rezultaty i mierniki",
            "Współpraca z instytucjami / partnerami",
            "Korespondencja i odpowiedzi instytucji",
            "Finanse i rozliczenie zasobów",
            "Skargi, ryzyka i działania naprawcze",
            "Wnioski i plan na kolejny okres",
            "Data, podpis i załączniki"
        ),
        "Sprawozdanie własne. Nie należy przedstawiać go jako raportu ONZ ani WHO bez formalnego przyjęcia lub wydania przez właściwy organ."
    ),

    OfficialDocType(
        "un_ecosoc_consultative_status_application",
        "Wniosek organizacji o status konsultacyjny ECOSOC",
        listOf(
            "Nazwa organizacji — zgodna z dokumentem rejestracyjnym",
            "Forma prawna, kraj rejestracji i numer rejestrowy",
            "Data utworzenia i okres co najmniej dwóch lat działalności",
            "Adres fizycznej siedziby i dane kontaktowe",
            "Statut / konstytucja / regulamin wraz ze zmianami",
            "Cele statutowe i ich związek z kompetencjami ECOSOC",
            "Struktura członkowska, organy i demokratyczny tryb podejmowania decyzji",
            "Zakres reprezentacji i sposób upoważniania przedstawicieli",
            "Opis bieżących i zakończonych działań z datami, miejscami i rezultatami",
            "Sprawozdanie merytoryczne z ostatnich dwóch lat",
            "Sprawozdania finansowe, źródła przychodów i wydatki",
            "Dowód statusu non-profit / NGO wydany przez właściwy organ",
            "Wykaz afiliacji, partnerów i powiązań",
            "Oświadczenie o niezależności i przejrzystości",
            "Osoba kontaktowa i dane osoby odpowiedzialnej za wniosek",
            "Data złożenia, potwierdzenie systemu i korespondencja z NGO Branch",
            "Status procedury: przygotowanie / złożono / uzupełnienie / rekomendacja / decyzja"
        ),
        "Teczka przygotowawcza do wniosku online ECOSOC. Wymagane jest wykazanie oficjalnego istnienia NGO przez co najmniej dwa lata, rzeczywistej działalności, demokratycznego zarządzania i rozliczalności. Wpis w aplikacji nie jest przyznaniem statusu."
    ),
    OfficialDocType(
        "un_dgc_association_application",
        "Wniosek organizacji o stowarzyszenie z Departamentem Komunikacji Globalnej ONZ",
        listOf(
            "Nazwa organizacji zgodna z rejestrem",
            "Kraj, forma prawna, numer i data rejestracji",
            "Adres siedziby, strona internetowa i dane kontaktowe",
            "Statut / konstytucja / regulamin",
            "Urzędowy dowód statusu prawnego i non-profit",
            "Ostatnie sprawozdanie finansowe lub zestawienie przychodów i wydatków oraz bilans",
            "Cele i obszary działalności organizacji",
            "Działania informacyjne dotyczące ONZ i Karty NZ",
            "Doświadczenie w komunikacji publicznej i edukacji",
            "Osoba kontaktowa / focal point",
            "Wypełniony formularz DGC i data wysłania",
            "Potwierdzenie odbioru i korespondencja",
            "Decyzja DGC i data weryfikacji statusu"
        ),
        "Wniosek do Civil Society Unit DGC. Stowarzyszenie z DGC jest odrębne od statusu konsultacyjnego ECOSOC i nie daje automatycznie prawa do wystąpień na posiedzeniach międzyrządowych."
    ),
    OfficialDocType(
        "un_event_adhoc_accreditation_request",
        "Wniosek o akredytację organizacji na konkretne wydarzenie ONZ",
        listOf(
            "Nazwa wydarzenia, organ, miejsce i daty",
            "Oficjalna strona wydarzenia i zasady akredytacji",
            "Nazwa organizacji zgodna z dokumentem rejestracyjnym",
            "Urzędowy dokument potwierdzający status prawny",
            "Statut / konstytucja organizacji",
            "List intencyjny na papierze firmowym podpisany przez kierownika organizacji",
            "Uzasadnienie związku organizacji z tematyką wydarzenia",
            "Wykaz ostatnich działań organizacji związanych z tematem",
            "Imię, nazwisko i funkcja zgłaszanego przedstawiciela",
            "Dane kontaktowe osoby odpowiedzialnej",
            "Dodatkowe dokumenty wymagane przez sekretariat wydarzenia",
            "Data złożenia i potwierdzenie w portalu",
            "Decyzja / odmowa / prośba o uzupełnienie",
            "Zakres przyznanej akredytacji i okres ważności"
        ),
        "Akredytacja ad hoc jest ograniczona do konkretnego wydarzenia i jego regulaminu. Nie jest stałym statusem przy ONZ ani akredytacją państwową."
    ),
    OfficialDocType(
        "un_ecosoc_written_statement",
        "Oświadczenie pisemne NGO do ECOSOC lub komisji funkcjonalnej",
        listOf(
            "Nazwa i status NGO przy ECOSOC oraz numer identyfikacyjny",
            "Kategoria statusu konsultacyjnego",
            "Organ / komisja / sesja i punkt porządku obrad",
            "Termin i limit słów określony przez organizatora",
            "Tytuł oświadczenia i streszczenie",
            "Treść stanowiska i konkretne rekomendacje",
            "Związek tematu z mandatem ECOSOC",
            "Źródła, dane i metodologia",
            "Konsultacje z członkami / społecznościami, których dotyczy stanowisko",
            "Imię i funkcja osoby zatwierdzającej oświadczenie",
            "Potwierdzenie umocowania autora",
            "Data i kanał złożenia",
            "Potwierdzenie przyjęcia / numer dokumentu / adres publikacji"
        ),
        "Właściwe dla organizacji posiadającej odpowiedni status konsultacyjny i składającej tekst w ramach procedury oraz terminów danego organu. Numer dokumentu ONZ wpisuje się dopiero po jego nadaniu."
    ),
    OfficialDocType(
        "un_ecosoc_oral_statement_request",
        "Wniosek i teczka wystąpienia ustnego NGO na forum ECOSOC",
        listOf(
            "Nazwa NGO i potwierdzony status konsultacyjny",
            "Organ, komisja, sesja i punkt agendy",
            "Reguła proceduralna / zaproszenie dopuszczające wystąpienie",
            "Termin rejestracji mówcy i limit czasu",
            "Imię, nazwisko i funkcja mówcy",
            "Dokument umocowania mówcy przez NGO",
            "Tytuł i tekst wystąpienia",
            "Źródła i dane przywoływane w wystąpieniu",
            "Oświadczenie o interesach i reprezentowanej perspektywie",
            "Język wystąpienia i potrzeby dostępności",
            "Data zgłoszenia i potwierdzenie rejestracji",
            "Decyzja organizatora / lista mówców",
            "Data wystąpienia i zapis / protokół, jeśli dostępny"
        ),
        "Sam wniosek nie daje prawa do zabrania głosu. Możliwość wystąpienia zależy od statusu NGO, regulaminu organu, punktu agendy, limitu czasu i decyzji organizatora."
    ),
    OfficialDocType(
        "ohchr_special_procedures_submission",
        "Zgłoszenie osoby lub NGO do procedur specjalnych OHCHR",
        listOf(
            "Zgłaszający: osoba fizyczna / grupa / organizacja",
            "Dane kontaktowe i prośba o poufność danych zgłaszającego",
            "Mandat tematyczny właściwego eksperta ONZ",
            "Osoba / grupa, której dotyczy sprawa",
            "Państwo i podmiot, któremu przypisuje się działanie lub zaniechanie",
            "Data, miejsce i szczegółowa chronologia zdarzeń",
            "Opis faktów bez niepotwierdzonych wniosków",
            "Prawa człowieka i normy międzynarodowe, których dotyczy sprawa",
            "Działania podjęte na poziomie krajowym i odpowiedzi organów",
            "Dowody: dokumenty, zdjęcia, oświadczenia i źródła",
            "Zgoda osoby poszkodowanej na ujawnienie danych, jeśli jest wymagana lub możliwa",
            "Ryzyko odwetu, zagrożenia i środki ochrony",
            "Oczekiwane działanie eksperta / pilność sprawy",
            "Data wysłania przez oficjalny portal i numer referencyjny"
        ),
        "Zgłoszenia mogą składać osoby fizyczne, grupy i organizacje społeczeństwa obywatelskiego. Ekspert samodzielnie ocenia, czy podejmie działanie; zgłoszenie nie oznacza wszczęcia postępowania ani potwierdzenia zarzutów."
    ),
    OfficialDocType(
        "who_civil_society_engagement_request",
        "Wniosek o udział organizacji społeczeństwa obywatelskiego we współpracy z WHO",
        listOf(
            "Nazwa organizacji i kraj rejestracji",
            "Forma prawna, numer rejestrowy i dokument statusu",
            "Statut i cele dotyczące zdrowia publicznego",
            "Obszary specjalizacji i kompetencje zespołu",
            "Działalność krajowa i międzynarodowa oraz rezultaty",
            "Zgodność proponowanej współpracy z mandatem WHO",
            "Proponowana forma: konsultacja / zaproszenie / współpraca techniczna / udział w wydarzeniu",
            "Wskazany departament, biuro regionalne lub wydarzenie WHO",
            "Osoba kontaktowa i przedstawiciele",
            "Zasady konfliktu interesów i źródła finansowania",
            "Ochrona danych, etyka i bezpieczeństwo uczestników",
            "Załączniki i dowody działalności",
            "Data zgłoszenia, korespondencja i decyzja WHO"
        ),
        "Teczka przygotowawcza do konkretnego trybu współpracy z WHO. Nie istnieje jeden uniwersalny formularz nadający każdej osobie status przedstawiciela WHO; wymagania zależą od mechanizmu i wydarzenia."
    ),
    OfficialDocType(
        "un_individual_civil_society_submission",
        "Indywidualne memorandum lub informacja obywatelska do ONZ",
        listOf(
            "Autor i sposób kontaktu",
            "Charakter wystąpienia: własne stanowisko / ekspert / pełnomocnik",
            "Organ lub mechanizm ONZ będący adresatem",
            "Temat i związek z mandatem adresata",
            "Stan faktyczny, dane i źródła",
            "Podstawa prawna i właściwe instrumenty",
            "Konkretne pytania lub postulaty",
            "Dokumenty załączone i ich pochodzenie",
            "Oświadczenie o reprezentacji i zakresie umocowania",
            "Zgody na przekazanie danych osób trzecich",
            "Data, kanał złożenia i potwierdzenie odbioru",
            "Numer referencyjny, jeśli został nadany"
        ),
        "Dokument do korespondencji lub otwartego mechanizmu konsultacyjnego. Nie tworzy statusu NGO, prawa wstępu na posiedzenia ani prawa do wystąpienia ustnego. Wystąpienie we własnym imieniu należy odróżnić od reprezentowania innych osób."
    )

)
