<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Ucięte odpowiedzi asystenta rozmowy — 10 grudnia 2026

**Obszary:** MASTER-01-03, MASTER-03-01. **Status:** zaimplementowano na gałęzi; nie scalono do main.

## Przyczyna

`AssistantTurnCoordinator.run` zbiera zdarzenia dostawcy i analizuje `LlmEvent.Completed`. Dla rundy bez propozycji narzędzi rozpoznawał błędnie tylko `TOOL_PROPOSAL`, natomiast `LENGTH` traktował jak pełną odpowiedź. Użytkownik mógł zobaczyć urwany tekst jako `AssistantTurnResult.Completed`.

## Poprawka

- Nowe `AssistantTurnFailure.OUTPUT_TRUNCATED`.
- Po otrzymaniu terminalnego `LlmEvent.Completed` wynik `LENGTH` zwraca `Failed(OUTPUT_TRUNCATED)`, zanim dojdzie do wykonania jakiejkolwiek propozycji narzędzia z tej rundy.
- Dotyczy również odpowiedzi końcowej po poprzednio zakończonej rundzie narzędzia. Już wykonane wcześniejsze działania nie są automatycznie cofane; cały wynik rozmowy nie jest jednak przedstawiany jako kompletny.
- Nie zmieniono działania `STOP` ani prawidłowych propozycji narzędzi kończących się `TOOL_PROPOSAL`.

## Dowody i ograniczenia

- **Kod i testy:** [`53cb483`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/53cb48343a4fb8874bab23d3adaf527347a1c9a8).
- Dodano trzy testy `AssistantTurnCoordinatorTest`: ucięta zwykła odpowiedź; ucięta propozycja narzędzia; ucięta odpowiedź po wcześniejszym wywołaniu narzędzia. **Testy projektowe nie zostały uruchomione**; ich obecność nie stanowi dowodu zaliczenia.
- Lokalne sprawdzenie logiki wyboru wyniku w Kotlin/JVM: **6/6 kombinacji** (`STOP`, `LENGTH`, `TOOL_PROPOSAL` × brak/obecność propozycji), przez odrębny, izolowany program. **Nie jest to kompilacja produkcyjnej klasy, projektowy JUnit ani Android.**
- W tym przebiegu nie uruchomiono Android CI, emulatora, budowania APK ani nie otwarto PR. Brak nowego odbioru pełnego UI.

## Dalsze prace

Uruchomić celowane testy projektowe JVM w środowisku zawierającym zależności, następnie zintegrować tekstowy asystent rozmowy i przepływ dokumentu zgodnie z kolejką. Łączna gałąź wymaga oddzielnego przeglądu, wymaganych kontroli dokładnego SHA i świadomego scalenia do main.
