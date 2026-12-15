<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Odbiór kopii ustawień: brak pola opcjonalnego a nieobsługiwana wersja

Próba odbiorowa dziesięciu sekcji sprawdzanych przez [walidację wstępną](../../obywatel-android/app/src/main/java/pl/gov/obywatel/android/RestoreArchivePreflight.kt) nie wymaga tworzenia dokumentu. Do poniższych prób użyj **wyłącznie testowej oprawy i dwóch fikcyjnych ustawień**. Nie modyfikuj realnego pliku kopii, nie używaj telefonu użytkownika, dokumentów, PIN-u ani poświadczeń. To scenariusze do wykonania, nie wynik próby na Androidzie.

| Wariant kopii przygotowanej przez oprawę testową | Oczekiwany punkt kontrolny |
| --- | --- |
| Obsługiwana wersja i brak tablicy, która w wybranej sekcji jest historycznie opcjonalna | Sama nieobecność tej tablicy nie kończy walidacji błędem. Jeżeli import przechodzi dalej, sprawdź wynik zapisu ustawień oddzielnie. |
| Ta sama sekcja, to samo źródło, ale jawnie nieobsługiwana wersja | Walidacja wstępna odrzuca sekcję przed zapisami. Potwierdź niezmienność obu punktów kontrolnych, zanim spróbujesz poprawnego pliku. |
| Obsługiwana wersja i jawnie podana wartość niewłaściwego typu zamiast opcjonalnej tablicy | Odrzucenie przed zapisem. Nie traktuj wartości podanej w złym formacie jak pola pominiętego. |

W każdym przypadku zapisz wynik walidacji i osobno wynik odczytu dwóch ustawień. W komunikacie błędu sprawdź nazwę sekcji, nie oczekuj cytatu z prywatnej zawartości. Odtworzenie na urządzeniu, transakcyjność między magazynami i zachowanie przy przerwaniu to odrębne próby. Punkt odniesienia: [przygotowanie odczytu kopii](audit-v2-restore-preflight-2026-12-05.md).
