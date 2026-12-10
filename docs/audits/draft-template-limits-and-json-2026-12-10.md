<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Szkic dokumentu: zachowanie limitów szablonu i ścisły odczyt JSON

**10 grudnia 2026, 06:50:02 Europe/Warsaw. Stan: `implemented_on_branch_pending_main`.**
Poprawki zapisano w [commicie `99fd90c260b52bfc296f1e1f9bc0bfc9a51a7717`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/99fd90c260b52bfc296f1e1f9bc0bfc9a51a7717)
na istniejącej gałęzi `fix/ai-model-repairs-20261210`. Rodzic:
`7bc1ef73b9d2d5adacb924d285c90df796dac370`, czyli poprzednia
[ręczna kontynuacja napraw](ai-cancellation-and-output-limit-2026-12-10.md).
Właścicielem obu ustaleń jest `MASTER-03-02`; cały przepływ dokumentu pozostaje częściowy.

## Limit pola podczas edycji i zatwierdzania

**Ustalenie: `DOCUMENT_DRAFT_TEMPLATE_LENGTH_LOSS`.** Parser sprawdzał długość propozycji
AI względem szablonu, ale tworzony `DocumentDraftField` nie zachowywał tego ograniczenia.
Pole z limitem 3 można było następnie zmienić lub potwierdzić jako wartość czteroznakową
i zatwierdzić szkic. Podobnie zachowywało się pole pominięte przez model.

Pole szkicu przechowuje teraz `maxLength`. Konstrukcja, kopiowanie, ręczna edycja
i potwierdzenie poprawionej wartości egzekwują ten sam limit. Parser przekazuje go także
dla pustych pól utworzonych ze szablonu. Domyślna wartość nadal wynosi 16 384 jednostki
UTF-16, a nowy parametr jest ostatni w konstruktorze, co zachowuje dotychczasowe wywołania.

Ten sam limit przekazuje `OfficialFormDraftAdapter.proposeNames`, drugi producent pól
szkicu. Wcześniej zbyt długa korekta przechodziła przegląd i dopiero podgląd formularza
odrzucał ją na podstawie szablonu. Teraz ograniczenie obowiązuje już podczas korekty.
Panel przeglądu sprawdza długość przed wywołaniem operacji domenowej, dzięki czemu
nadmiernie długa edycja nie powoduje nieobsłużonego wyjątku. Odrzucona edycja zachowuje
poprzedni tekst; kod nie skraca wartości ani nie rozcina par surogatów przez obcinanie.

## Jedna kompletna odpowiedź JSON

**Ustalenie: `DOCUMENT_DRAFT_LENIENT_JSON`.** Samo `JSONObject(json)` przyjmowało dodatkowy
tekst po poprawnym obiekcie oraz niestandardową składnię, mimo kontraktu wymagającego
wyłącznie obiektu JSON z propozycją pól.

Parser korzysta teraz z istniejącego, niezmienionego `StrictJsonObjectDecoder`.
Odrzuca dane po obiekcie, drugi obiekt, niestandardową składnię oraz powtórzone nazwy
elementów, także zapisane przez równoważne sekwencje ucieczki. Zachowuje limit 128 KiB
i dotychczasowe sprawdzanie szablonu, nazw pól, źródeł oraz wartości pewności.

Konwersja wejściowego `String` do UTF-8 jawnie odrzuca błędne surowe UTF-16 zamiast
wprowadzać znak zastępczy. Poprawne polskie litery, emoji, cytaty i sekwencje ucieczki
pozostają zachowane. Jest to kontrola surowego wejścia; nie zmieniano istniejącego
zachowania współdzielonego dekodera wobec samotnego surogatu zapisanego jako `\uD800`.
Wyjątki dekodera są zamieniane na stały komunikat bez przyczyny zawierającej treść szkicu.

## Weryfikacja

Przed zmianami odtworzono konkretne błędy: testy limitów dały **13 testów / 3 błędy**,
testy parsera **13 / 3**, a test drugiego producenta **6 / 1**. Błędy pochodziły z nowych
regresji; dotychczasowe scenariusze w tych przebiegach przechodziły.

| Zestaw po poprawce | Wynik | Nowe metody | Przebieg |
|---|---:|---:|---|
| `DocumentDraftTest` | 11/11 | 2 | wspólny |
| `DocumentDraftTemplateLimitsTest` | 4/4 | 4 | wspólny |
| `DocumentDraftProposalParserTest` | 13/13 | 5 | wspólny |
| `DocumentDraftAssistantWorkflowTest` | 20/20 | 0 | wspólny |
| `OfficialFormDraftAdapterTest` | 6/6 | 1 | osobny, po sprawdzeniu drugiego producenta |

Łącznie **54 zaliczone testy, zero błędów, 12 nowych metod regresyjnych** w dwóch
celowanych przebiegach JVM. Pierwszy: 48 testów, 18 rzeczywistych plików produkcyjnych,
4 testowe, JUnit 0,614 s. Drugi: 6 testów, 19 plików produkcyjnych, 1 testowy,
JUnit 0,175 s. Kotlin 2.2.21, JUnit 4.13.2, coroutines 1.9.0, JVM target 17.
Zależności parsera pochodzą z rzeczywistego kodu katalogu, bez atrapy dekodera.

Panel Compose oceniono wyłącznie statycznie. Nie uruchamiano kompilacji Androida,
instrumentacji, emulatora ani natywnej inferencji. Nie powtarzano wcześniejszego
odbioru LLM/instalatora; poprzednie wyniki 105/105 i 43 testów pozostają przy swoich
wersjach. Niezależny przegląd parsera i domeny nie wykazał blokera. `git diff --check`
przechodzi. Tymczasowe logi i polecenia znajdują się w `jvm-validation/runs/`:

- limity przed zmianą: `mobywatel-next-xhcgr9cj`;
- parser przed zmianą: `mobywatel-next-h6pxa7hi`;
- wspólny zielony przebieg: `mobywatel-next-6f2ajrma`;
- adapter przed/po: `mobywatel-next-wxsgsqxf` / `mobywatel-next-78czat6_`.

Dokładne bloby zapisano w `progress.documentDraftRepairContinuation` w roadmapie JSON.
Zdalny commit ma drzewo `bdace341e4d52a3cb9fd2253963c406b4d88fc13`, identyczne z lokalnym
commitem kodu `4943e44425023ab25de310b1e7bf2508b2f7dc11`. API potwierdziło rodzica,
drzewo, głowę gałęzi oraz zero przebiegów Actions dla gałęzi napraw. Main pozostawał
na `00248dddb06bc6b2809d6d18cc2a39027705c662`. Nie zmieniano źródeł istniejących PR,
main, APK ani harmonogramu. Liczba MASTER pozostaje bez zmian: 35 otwartych, 1 ukończone.

## Następny konkretny punkt do sprawdzenia

Przegląd koordynatora instalacji wskazał możliwą utratę stanu przy dwóch instancjach:
A publikuje artefakt, B kończy instalację i aktywuje model, a późny `upsert` A zapisuje
ponownie `active=false`. Wariant z usunięciem przez B wymaga też sprawdzenia, czy A
nie zapisze rekordu nieistniejącego pliku. To kandydat z analizy kodu, **bez odtworzenia
testem i bez potwierdzenia aktualnej ścieżki UI tworzącej dwa koordynatory**.

Następny przebieg powinien najpierw odtworzyć przeplot w celowanej regresji JVM, a potem
ustalić zakres atomowego zatwierdzania i wycofania instalacji. Właściciel: `MASTER-01-02`.
Podłączenie produkcyjnego katalogu, LLM i pełnego przepływu szkicu oraz odrębny odbiór
integracji do main pozostają w istniejącej kolejce.
