<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Użyteczne źródła uzupełniania formularzy

**10 grudnia 2026, 08:26:14 Europe/Warsaw. Stan: `implemented_on_branch_pending_main`.**
[Commit `29611e2c07666b8953abfec0855d7ec39c0eadf2`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/29611e2c07666b8953abfec0855d7ec39c0eadf2)
na `fix/ai-model-repairs-20261210` naprawia `OFFICIAL_PREFILL_UNUSABLE_SOURCES`
w `MASTER-03-02`. Bazą jest `e05a45835a34587a1e28b5716f303c20db3e94aa`.

## Przyczyna i odtworzenie

Lista źródeł w `OfficialFormPrefill` sprawdzała wyłącznie obecność dokumentu
w `records`. `OfficialDocumentStore.loadWithDefaults` dodaje również rekordy
z domyślnymi wskazówkami formularzy. Taki rekord nie musi zawierać imienia ani
nazwiska, które można przenieść. Wybór widocznego źródła kończył się wtedy
komunikatem o braku zgodnych pól.

Przed zmianą adaptera wykonano diagnozę JVM z rzeczywistym
`OfficialFormDraftAdapter` i wbudowanymi zasobami `large_family.json` oraz
`ehic.json`. Źródło Karty Dużej Rodziny ma domyślne wartości tylko w `f6` i `f7`;
oba formularze mają „Imię i nazwisko” w `f0`.

| Dane źródła | Dotychczasowy warunek menu | Wynik rzeczywistego adaptera |
|---|---|---|
| Same wbudowane wartości domyślne | Oferuje `large_family` | Brak propozycji |
| Te same wartości i syntetyczne `f0 = Osoba Testowa` | Oferuje `large_family` | Jedna propozycja `field_0` |

To diagnoza rozbieżności predykatu z adapterem, nie nieudany test JUnit ani
wykonanie ekranu Androida. Polecenia, kod i log zapisano w tymczasowym katalogu
`jvm-validation/eligibility-baseline-20261210`. Adapter bazy ma blob
`96cd7f62040e9f3c542eff3a047329d4e0c2ecc7`.

Osobny odczyt indeksu wbudowanych zasobów potwierdził 325 definicji, 324
z niepustą mapą wartości domyślnych i 181 z obsługiwaną etykietą danych osobowych.
Żadna z tych definicji nie wypełniała domyślnie takiego pola. Są to liczby
zasobów z badanej bazy, a nie pomiar liczby pozycji menu na urządzeniu.

## Dostarczona zmiana

`hasNameProposal` i `proposeNames` korzystają ze wspólnej funkcji dopasowania.
Lista dopuszcza źródło dopiero wtedy, gdy może ono uzupełnić co najmniej jedno
puste pole docelowe. Zachowano dotychczasowe warunki: różne identyfikatory
dokumentów, dokładna etykieta „Imię”, „Nazwisko” albo „Imię i nazwisko”,
jednoznaczność etykiety po obu stronach, niepusta po przycięciu wartość źródłowa
oraz limit długości pola docelowego. Istniejąca wartość docelowa, także spacja,
nadal wyklucza nadpisanie. Samo sprawdzenie dostępności nie tworzy szkicu ani UUID.

Tytuły i szablony źródeł są przygotowywane w `Dispatchers.IO`, a wynik jest
pamiętany względem kontekstu, identyfikatora dokumentu i przekazanego `records`.
Zmiana lokalnych pól przelicza tylko kwalifikację względem aktualnego
`local.toMap()`; nie ponawia odczytu metadanych. Wpisanie lub usunięcie wartości
zmienia listę dostępnych źródeł. Kliknięcie tworzy nową propozycję na podstawie
bieżących wartości, zamiast używać szkicu utworzonego podczas filtrowania.

Interfejs rozróżnia wczytywanie, brak pasujących danych, brak poprawnych źródeł,
częściowe pominięcia i błąd całego odczytu. Niepoprawny szablon pojedynczego
źródła jest pomijany bez odrzucania pozostałych. Anulowanie jest propagowane.
Przegląd pól, odrzucanie propozycji, końcowa ochrona niepustych pól oraz odrębny
zapis formularza pozostają zachowane.

## Weryfikacja i jej granice

| Zakres | Metoda | Wynik |
|---|---|---|
| Dotychczasowe reguły adaptera | Niezmieniony `OfficialFormDraftAdapterTest` | 6/6 JVM |
| Kwalifikacja źródeł | Nowy `OfficialFormSourceEligibilityTest` | 4/4 JVM |
| Ładowanie metadanych, stan i zatwierdzenie | Niezależny przegląd statyczny oraz prześledzenie wywołania w rodzicu | Bez ustaleń blokujących |

**10/10 testów JVM, 0 błędów, JUnit 0,112 s.** Kotlin 2.2.21, JUnit 4.13.2,
JVM target 17; kompilacja objęła 19 rzeczywistych plików produkcyjnych wraz
z zależnościami domeny i 2 pliki testowe. Nowe cztery metody obejmują wartości
domyślne i puste, ten sam dokument, niejednoznaczne etykiety, zajęte pola,
zmianę pól docelowych oraz granice długości. Testy mają literalnie określone
wyniki i sprawdzają brak mutacji map. Ostrzeżenia kompilatora dotyczą istniejących
plików katalogu modeli; nie zgłoszono ostrzeżeń zmienionego adaptera i testów.

Logi i polecenia: `jvm-validation/runs/mobywatel-next-39ci5xxy` w obszarze
tymczasowym. Przebieg wykonano na zmianach roboczych względem bazy `e05a458…`;
bloby walidowanych plików zapisano w
`progress.officialFormSourceEligibilityContinuation` w roadmapie JSON.
Nie ponawiano wcześniejszych dużych zestawów, Android CI, kompilacji Androida,
instrumentacji, emulatora ani budowy APK. Wynik 10/10 nie obejmuje Compose ani
odczytów magazynów Androida podczas działania aplikacji.

Rodzic nadal stosuje `key(type.id, documentFields, records)`, więc zaobserwowana
zmiana tych danych unieważnia stan propozycji. Aktualność wobec zewnętrznej
zmiany trwałego magazynu, której rodzic nie zaobserwował, jest osobnym zakresem.
Metody `OfficialDocumentContentRepository.fields/title` zachowują istniejącą
politykę wartości zastępczych dla części błędów odczytu; nowy komunikat nie
zapewnia pełnego wykrywania takich awarii.

Przy analizie stanu Compose wykorzystano przez Context7 oficjalną
[dokumentację zarządzania stanem](https://developer.android.com/develop/ui/compose/state).
Indeks nie udostępniał wersji odpowiadającej BOM 2024.12.01; użyto aktualnej
dokumentacji, bez deklarowania zgodności wersji ani wykonania Compose.

## Pochodzenie i dalsza praca

Commit kodu ma rodzica `e05a45835a34587a1e28b5716f303c20db3e94aa` i drzewo
`3a4e54bb13e43e02422b1e5f1d7bc07e2547ca9b`, identyczne z lokalnym commitem
`86c8bea74a8f117cb1eacbe97fdf0e738c0e0b77`. Odczyt API o podanym czasie
potwierdził głowę gałęzi, rodzica, drzewo i zero przebiegów Actions tej gałęzi.
Main pozostawał na `00248dddb06bc6b2809d6d18cc2a39027705c662`.

Nie przesuwano źródeł istniejących PR, nie tworzono nowego PR ani nie zmieniano
harmonogramu. Wszystkie 36 statusów MASTER i wcześniejsze dowody zachowano:
35 zadań otwartych i jedno ukończone. `MASTER-03-02` pozostaje częściowe.
Następne prace obejmują pełny przepływ wybranego dokumentu przez analizę,
szkic i zatwierdzenie oraz osobny odbiór integracji do main i zmienionego UI.
