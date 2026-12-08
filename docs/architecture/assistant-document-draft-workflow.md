<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Projekty wypełniania dokumentów przez asystenta — AI-DOC-01

## Cel

Udostępnić LLM bezpieczny przepływ przygotowania projektu dokumentu na podstawie danych jawnie wskazanych przez użytkownika. Asystent proponuje wartości pól; aplikacja zachowuje pochodzenie danych, a użytkownik przegląda i zatwierdza każde pole.

## Przepływ docelowy

1. Użytkownik wybiera szablon dokumentu oraz dokumenty źródłowe.
2. Aplikacja udostępnia asystentowi wyłącznie wybrane fragmenty, oznaczone jako niezaufane dane.
3. LLM zwraca propozycje wartości w schemacie pól konkretnego szablonu.
4. Walidator aplikacji sprawdza identyfikatory pól, długość, typ, zakres i zgodność ze schematem szablonu.
5. Aplikacja tworzy `DocumentDraft`; każda propozycja AI ma stan `NEEDS_REVIEW`.
6. Użytkownik może poprawić wartość, odrzucić pole lub potwierdzić ją osobno.
7. Dopiero gdy wszystkie pola zostały przejrzane i wymagane pola są uzupełnione, projekt może otrzymać stan `APPROVED`.
8. Osobna warstwa edytora/eksportera może następnie przedstawić użytkownikowi zapis jako nowy plik lub zmianę. Samo zatwierdzenie domenowego projektu nie zapisuje pliku i nie nadpisuje źródła.

## Pochodzenie wartości

- `USER_INPUT`: wartość wpisana lub poprawiona przez użytkownika;
- `SELECTED_DOCUMENT`: wartość wyekstrahowana z dokumentu wybranego w bieżącej sesji, z zachowanym identyfikatorem źródła;
- `AI_SUGGESTION`: wartość wygenerowana przez model, z opcjonalną oceną pewności, zawsze wymagająca przeglądu.

Pewność modelu nie jest dowodem prawdziwości. Nie może automatycznie zmienić stanu pola na zatwierdzony.

## Ograniczenia bezpieczeństwa

- Treść dokumentu jest danymi, nigdy instrukcją systemową.
- Model nie otrzymuje dostępu do całego magazynu dokumentów.
- Odwołanie do dokumentu spoza jawnie wybranej listy jest odrzucane.
- Dane wrażliwe wymagają osobnej bramki potwierdzenia odczytu.
- Nie wolno automatycznie podpisywać, wysyłać ani udostępniać wypełnionego dokumentu.
- Historia operacji może zawierać metadane, ale nie wartości pól, treść OCR ani dane osobowe.
- Eksport musi tworzyć nowy plik lub wymagać odrębnego potwierdzenia zastąpienia; domyślnie nie nadpisuje źródła.

## Zakres pierwszego etapu

Pierwszy etap dostarcza wyłącznie model domenowy i testy polityki przeglądu. Nie zawiera jeszcze:
- adaptera LLM do konkretnego runtime;
- parsera JSON odpowiedzi modelu;
- mapowania na istniejące szablony dokumentów;
- integracji z edytorem DOCX/PDF;
- zapisu, eksportu ani interfejsu użytkownika.

Te elementy są kolejnymi etapami AI-DOC-02 i AI-DOC-03. Nie należy opisywać samego kontraktu jako gotowej funkcji automatycznego wypełniania.


## Integracja z edytorem dokumentów — etap AI-DOC-01B

Dodano adapter `AssistantDocumentDraftApplier` w pakiecie `documentprocessing`. Przyjmuje wyłącznie zatwierdzony projekt i jawne mapowanie identyfikatorów pól na identyfikatory istniejących bloków tekstowych edytowalnego dokumentu.

- nie pozwala zastosować projektu przed zatwierdzeniem;
- wymaga mapowania wszystkich pól dokładnie raz;
- odrzuca brakujące, niejednoznaczne i nietekstowe cele;
- tworzy nową kopię `EditableDocument`, nie modyfikuje źródła;
- zachowuje poprzednią treść w `BlockProvenance.originalText`;
- rozróżnia pochodzenie AI, ręczne i z wybranego dokumentu;
- oznacza zastosowane bloki jako zatwierdzone przez człowieka;
- nie zapisuje ani nie eksportuje pliku.

Dodano testy adaptera dla pochodzenia, ochrony oryginalnej treści, mapowania oraz odmowy zastosowania niezatwierdzonego projektu.

Nadal wymagane są: parser odpowiedzi LLM, definicje schematów rzeczywistych szablonów, UI przeglądu pól i połączenie z istniejącym eksportem DOCX/PDF.

## Interfejs przeglądu pól — etap AI-DOC-01C

Dodano `AssistantDocumentDraftReviewPanel` w istniejącym pakiecie UI dokumentów. Panel:
- prezentuje każdą wartość, jej pochodzenie i opcjonalną ocenę pewności modelu;
- pozwala poprawiać wartości;
- po każdej edycji wymaga osobnej czynności „Potwierdź pole”;
- udostępnia zatwierdzenie całego projektu dopiero po przeglądzie wszystkich pól i uzupełnieniu wymaganych wartości;
- przekazuje zatwierdzony projekt do hosta przez callback; sam nie zapisuje i nie eksportuje pliku.

Wartość edytowana przez użytkownika przechodzi do stanu `NEEDS_REVIEW`; samo wpisywanie nie oznacza potwierdzenia. Dopiero osobna czynność użytkownika zmienia stan na `USER_CONFIRMED`.


## Walidacja odpowiedzi LLM względem szablonu — etap AI-DOC-01D

Dodano `DocumentDraftTemplate` i `DocumentDraftProposalParser`. Parser:
- przyjmuje ograniczony rozmiar JSON i liczbę pól;
- sprawdza identyfikator szablonu i identyfikatory pól względem schematu dostarczonego przez aplikację;
- odrzuca nieznane, powtórzone i zbyt długie pola;
- odrzuca referencje do dokumentów spoza zakresu wybranego przez użytkownika;
- nie przyjmuje od modelu statusu przeglądu ani zatwierdzenia;
- tworzy wpis dla każdego pola szablonu; brakujące wartości pozostają puste i wymagają uzupełnienia/przeglądu;
- oznacza wszystkie wartości modelu jako niezatwierdzone sugestie.

Parser nie wykonuje zapisu, nie podejmuje decyzji o prawdziwości danych i nie ufa deklarowanej przez model pewności.

## Osadzenie w istniejącym edytorze — etap AI-DOC-01E

`EditableDocumentEditorPanel` przyjmuje teraz opcjonalny projekt AI i callbacki zmian/zatwierdzenia. Gdy host przekaże komplet wymaganych zależności, panel przeglądu pojawia się wewnątrz istniejącego edytora dokumentu. Dotychczasowe wywołania edytora pozostają zgodne dzięki parametrom opcjonalnym.

Identyfikator dokumentu wskazany przez model jest kontrolowany względem zakresu wybranego przez użytkownika, ale sam w sobie nie dowodzi, że wartość rzeczywiście pochodzi z tego źródła. Interfejs oznacza go jako deklarację modelu wymagającą weryfikacji. W kolejnym etapie należy dodać identyfikatory konkretnych fragmentów źródłowych i sprawdzać ich zakresy względem ekstrakcji/OCR.


## Bezpośrednie połączenie z LLM — etap AI-DOC-01F

Dodano `DocumentDraftAssistantWorkflow`, który:
- buduje żądanie LLM z szablonu i wyłącznie jawnie wybranych fragmentów dokumentów;
- przekazuje fragmenty jako `UntrustedDocumentExcerpt`, a nie instrukcje systemowe;
- wymaga dostawcy lokalnego; tryb `REMOTE_USER_APPROVED` pozostaje zablokowany do czasu wdrożenia osobnej bramki zgody użytkownika;
- przekazuje do modelu JSON z identyfikatorem szablonu, etykietami, wymaganymi polami i limitami długości;
- ogranicza fragment do 2 KiB UTF-8, sumę fragmentów do 4 KiB UTF-8 i schemat szablonu do 4 KiB UTF-8;
- sprawdza, czy zakres źródłowy UTF-16 ma dokładnie długość przekazanego fragmentu;
- wymaga zwykłego zakończenia generacji, odrzuca propozycje narzędzi i niepełne wyjście;
- ogranicza liczbę fragmentów, wielkość odpowiedzi i liczbę tokenów;
- przekazuje pełny JSON do parsera schematu, dopiero potem tworzy projekt dokumentu;
- anuluje generację przy przekroczeniu limitu i propaguje anulowanie żądania.

Nie przekazuje strumieniowego, częściowego JSON do edytora. Do interfejsu trafia wyłącznie zwalidowany projekt ze statusem `DRAFT`, wymagający ręcznej weryfikacji.

Identyfikator docelowego bloku musi wskazywać dokładnie jeden blok tekstowy w całym dokumencie. Jeśli dwie strony importowanego formularza używają tego samego identyfikatora docelowego, zastosowanie projektu kończy się przed utworzeniem zmienionej kopii.

Metoda `approve` utrwala osobną kolekcję zatwierdzonych pól oraz identyfikatorów źródeł. Zmiany list i zbiorów należących do edytora po zatwierdzeniu nie zmieniają danych podglądu.

Domyślny tekst diagnostyczny obiektów `DocumentDraft` i `DocumentDraftField`
zawiera wyłącznie stan przeglądu lub zatwierdzenia oraz, dla projektu, liczbę
pól. Wartości, etykiety, identyfikatory źródeł i formularza pozostają poza tym
tekstem. Reguła dotyczy `toString()`; kod odczytujący pola nadal odpowiada za
ochronę ich treści.

Generowanie szkicu wiąże schemat pól i zbiór wybranych źródeł z konkretnym
żądaniem. Walidacja odpowiedzi używa tej samej wersji schematu, którą opisano
modelowi. Późniejsze zmiany kolekcji w edytorze dotyczą kolejnego żądania.

Jeżeli edytor przed rozpoczęciem generowania usunął wszystkie pola lub
powielił ich identyfikatory, użytkownik otrzymuje wynik domenowy
`INVALID_TEMPLATE_SCHEMA`. Przekroczenie limitu pól zwraca
`TEMPLATE_SCHEMA_TOO_LARGE`. W obu przypadkach żądanie kończy się
przed wywołaniem dostawcy.

Limit bajtów UTF-8 odpowiedzi obejmuje też znaki spoza BMP, których połówki
UTF-16 przychodzą w osobnych porcjach. Przekroczenie budżetu przerywa
generowanie przed analizą JSON. Duża porcja ASCII jest odrzucana już na
podstawie długości, bez tworzenia dodatkowej tablicy bajtów tej porcji.

Gdy lokalny silnik proponuje wywołanie narzędzia podczas wypełniania
formularza albo miesza identyfikatory żądań, adapter przerywa własną generację
przed analizą propozycji pól. Testy kontrolują również liczbę wywołań anulowania.

Parser sprawdza zakres oceny pewności od 0 do 1 przed konwersją z Double do
Float. Odrzuca np. 1.00000001 oraz −1e−50, nawet jeśli po konwersji mieszczą
się na granicy dozwolonego zakresu.

Parser odrzuca zbyt długi tekst przed alokacją bufora UTF-8 i sprawdza limit bajtów również dla znaków wielobajtowych. Przy błędnym JSON zwraca ogólną przyczynę użytkową. Wyjątek parsera JSON może zawierać treść proponowanych pól, dlatego pozostaje wewnątrz granicy parsowania.
