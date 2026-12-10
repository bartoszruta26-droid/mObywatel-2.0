<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Historia asystenta i ochrona kopii roboczej PDF

**10 grudnia 2026, 08:06:16 Europe/Warsaw. Stan: `implemented_on_branch_pending_main`.**
Kontynuacja na `fix/ai-model-repairs-20261210` po
`73dbdcdbf1e56cfb8235b16b34942da68d36947f` dostarcza jedną połączoną funkcję
historii rozmów i osobną małą naprawę istniejącego edytora PDF.

| Zakres | Commit kodu | Właściciel |
|---|---|---|
| Ochrona kopii PDF przed ponowną ekstrakcją | [`aba5f7f984c8f5fe25640d7b7d6e6bff5e180bba`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/aba5f7f984c8f5fe25640d7b7d6e6bff5e180bba) | MASTER-03-02 |
| Wyszukanie i wznowienie rozmowy | [`af76878f03e575a9f6a08eb9a12516c49188cb18`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/af76878f03e575a9f6a08eb9a12516c49188cb18) | MASTER-03-01 |

## Wyszukanie i wznowienie rozmowy

Zwykły ekran „Asystent” w `MainActivity` oraz okno `AssistantConversationPopup`
otwierały rozmowę z `settingsMode=false`. Przyciski historii i nowej rozmowy
były dostępne tylko w trybie ustawień. Zwykły ekran wyświetlał ostatnie 12
wiadomości bez możliwości odsłonięcia wcześniejszych. Wyszukiwarka w panelu
historii sprawdzała tylko tytuł, tworzony początkowo z pierwszych 80 znaków pytania.

Oba zwykłe wejścia korzystają teraz z istniejących przycisków „Historia / projekty”
i „Nowa rozmowa”. Powrót z panelu historii przywraca rozmowę; w ustawieniach
zachowano odwrotny kierunek powrotu do panelu wejściowego. Okno ma osobne
zamknięcie. Wejście do listy i powrót oraz ponowne otwarcie tego samego ID
zachowują niewysłaną wiadomość. Jawna zmiana rozmowy nadal czyści jej pole wpisu.

`searchConversations` przeszukuje tytuły i wszystkie pytania oraz odpowiedzi.
Dopasowanie jest dosłowne, bez rozróżniania wielkości liter, po przycięciu białych
znaków na końcach. Zachowano dokładny filtr projektu i kolejność: rozmowa domyślna,
następnie ostatnio zmienione. Puste zapytanie pokazuje listę bez pozornego trafienia.
Pole wyszukiwania zachowuje limit 100 znaków. Fragment przy trafieniu obejmuje
maksymalnie 160 punktów kodowych Unicode wraz z wielokropkami, bez przecinania
par surogatów. Wyszukiwanie nie zmienia historii ani domyślnej rozmowy.

UI wykonuje wyszukiwanie na `Dispatchers.Default`. Wyniki i stan błędu są związane
z bieżącą historią, zapytaniem, projektem i wyborem wszystkich projektów;
anulowanie poprzedniego wyszukiwania jest propagowane. Stare wyniki nie są
wyświetlane jako wyniki nowych parametrów.

Otwarcie trafienia odsłania znalezioną starszą wiadomość wraz z poprzednią jako
kontekstem i oznacza ją w rozmowie. Przycisk wcześniejszych wiadomości ujawnia
dalsze 12 wpisów. Indeks jest używany dopiero po porównaniu wiadomości z bieżącym
rekordem i kontroli jego zakresu. `selectChat(id)` działa wewnątrz synchronizowanej
aktualizacji magazynu, po ponownym odczycie danych. Usunięta rozmowa nie zostaje
zapisana jako wybrana ani odtworzona po cichu.

Modele i reguły historii wydzielono do `AssistantHistory.kt`, aby sprawdzać ten
sam kod bez zależności Androida. Implementacja `AssistantHistoryStore`, jej
importy i nagłówek są identyczne bajtowo z bazą poza usunięciem przeniesionych
definicji. Format JSON, szyfrowanie i synchronizacja pozostają dotychczasowe.

## Ochrona edytowanej kopii PDF

Przegląd `PdfOcrReviewPanel` wykazał konkretny ciąg w kodzie: po pierwszej ekstrakcji
edytor aktualizuje `editableDocument`, ale przycisk ponownego otwarcia pozostawał
aktywny. Drugie uruchomienie ponownie czytało źródło i wykonywało
`editableDocument = extracted`, zastępując ręczne poprawki, tabele, obrazy
i kolejność kopii roboczej. Oryginalny plik PDF nie był zmieniany.

Przycisk i sam callback wymagają teraz braku kopii roboczej oraz braku trwającej
ekstrakcji lub OCR. Stan zajętości jest ustawiany przed startem korutyny, więc
zdublowane wywołanie nie rozpoczyna drugiej ekstrakcji. Po przygotowaniu kopii
etykieta wskazuje otwarty edytor. Edycja i eksport nadal korzystają z aktualnego
dokumentu. Nieudana pierwsza ekstrakcja umożliwia ponowienie; nowy URI korzysta
z dotychczasowego osobnego stanu `remember(uri)`.

Ta naprawa obejmuje jednokrotne przygotowanie kopii dla URI. Celowa ponowna
ekstrakcja po późniejszym OCR wymagałaby osobnej, jawnej akcji odrzucenia kopii;
nie dodawano jej w tym zakresie.

## Weryfikacja i jej granice

| Zakres | Sposób sprawdzenia | Wynik |
|---|---|---|
| Dotychczasowe reguły historii | `AssistantHistoryPolicyTest`, bez zmian testu | 4/4 JVM |
| Wyszukiwanie, fragmenty i wybór | `AssistantHistorySearchTest`, pięć nowych metod | 5/5 JVM |
| Nawigacja, okno rozmowy i integracja wyszukiwarki | Niezależny przegląd statyczny obu plików Compose | Bez blokera |
| Ochrona kopii PDF | Przegląd warunków przycisku, callbacku, ponowienia i edycji | Bez blokera; bez wykonania Androida |

**9/9 JVM**, Kotlin 2.2.21, JUnit 4.13.2, JVM target 17; 1 rzeczywisty plik
produkcyjny i 2 pliki testowe, JUnit **0,138 s**, bez ostrzeżeń kompilatora.
Zakres obejmuje późniejsze pytanie i odpowiedź, polskie litery, znaki traktowane
dosłownie, filtr i sortowanie, puste zapytanie, długi fragment z emoji oraz
odrzucenie identyfikatora usuniętego po wyświetleniu listy. Nie dodano testów
odwzorowujących sam warunek przycisku PDF.

Logi i dokładne polecenia są w tymczasowym katalogu
`jvm-validation/runs/mobywatel-next-pbvlh7he`. Testy wykonano na roboczych zmianach
względem `73dbdcdbf1e56cfb8235b16b34942da68d36947f`; sprawdzone bloby są w
`progress.assistantHistoryContinuation`. Wynik 9/9 nie obejmuje Compose,
magazynu Androida, ekstrakcji PDF ani działania na urządzeniu. Nie uruchamiano
Android CI, instrumentacji, emulatora, natywnej inferencji ani budowy APK.

## Pochodzenie i dalsza praca

Commit PDF ma drzewo `2d8b2a25d3e89db59dc09b6f67da9ff5d9ff836c`, identyczne
z lokalnym `e5b9cc5d62728ec2eb81cb41281b31473b17aea2`. Commit historii jest jego
bezpośrednim potomkiem; jego drzewo `2d55cdb290138fe0414a90acf175430284e3d047`
odpowiada lokalnemu `6739a6e920a6b199980d4835dde91e3a10447b65`. API potwierdziło
rodziców, drzewa i głowę gałęzi oraz zero przebiegów Actions dla tej gałęzi.

Main pozostawał na `00248dddb06bc6b2809d6d18cc2a39027705c662`. Źródła istniejących
PR, harmonogram i APK nie były zmieniane. Statusy 36 MASTER są zachowane:
35 otwartych i jedno ukończone. Historyczne wyniki 21, 51, 54, 43 i 105 testów
zachowują własne wersje i zakresy.

Rozmowa nadal używa `localAssistantHelp`. Produkcyjne zaufanie modeli, rzeczywisty
LLM, autoryzacja narzędzi i pełny przepływ szkicu dokumentu pozostają dalszą pracą.
Integracja kandydata do main i odbiór zmienionych ekranów wymagają osobnego etapu.
