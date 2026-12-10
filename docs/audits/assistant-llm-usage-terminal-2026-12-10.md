<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Strumień LLM: zdarzenia po rozliczeniu i po zakończeniu — 10 grudnia 2026

**Zakres:** MASTER-01-03, MASTER-03-01. **Status:** zaimplementowano na `fix/ai-model-repairs-20261210`; nie scalono do `main`.

## Potwierdzony błąd

`AssistantLlmRoundLifecycle` wymagał już `Started` przed publikacją tekstu i propozycji narzędzi oraz odrzucał powtórne `Usage`. Jednak `TextDelta` i `ToolCallProposed` po `Usage` nadal przechodziły. Zdarzenie `Usage` w adapterze llama.cpp jest końcowym rozliczeniem tokenów i poprzedza `Completed`. Nie powinno pojawić się po nim nic poza zdarzeniem końcowym, inaczej treść/wywołanie nie należałoby do rozliczonego strumienia.

Klasa pomocnicza dopuszczała też dalsze zdarzenia po `Completed` lub `Failed`, chociaż sam koordynator miał osobną kontrolę tej sytuacji. Ujednolicono oba zabezpieczenia.

## Naprawa

- `AssistantLlmRoundLifecycle` blokuje `TextDelta` i `ToolCallProposed` po `Usage`.
- Zdarzenia `Completed` i `Failed` kończą stan jednej rundy; wszelkie następne zdarzenia są odrzucane.
- `Completed` nadal wymaga `Started`; `Failed` bez `Started` pozostaje poprawne dla błędów inicjalizacji modelu.
- Zasady obowiązują przed powiadomieniami `AssistantTurnCoordinator.onEvent` i przed jakąkolwiek dyspozycją proponowanych narzędzi, ponieważ koordynator używa `accepts` na wejściu do obsługi zdarzenia.

## Dowody weryfikacji

- **Kod i testy:** [`f50a93d`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/f50a93d0c5c91390c416badfc978456b6036546d).
- **Red:** `kotlinc` uruchomił scenariusze na oryginalnym pliku o blobie `66c9d97e72af7d69cc7549845e0a54ef52e99295`. Wynik: oczekiwane niepowodzenie `text after usage rejected` — `actual=[true, true, true, true]` zamiast `[true, true, true, false]`.
- **Green:** po zmianie osiem bezpośrednich scenariuszy Kotlin/JVM **8/8**, w tym kompletne odpowiedzi z i bez `Usage`, narzędzia, błędy inicjalizacji, niedozwolone treści po `Usage` i po terminatorze.
- **Testy regresyjne:** `AssistantLlmRoundLifecycleTest` ma obecnie **10 testów**, z czego 4 nowe. Wykonano je na rzeczywistej klasie przez `kotlinc` z lekkim lokalnym zamiennikiem `org.junit`; wynik **10/10**. To nie jest pełne wykonanie zestawu Gradle/JUnit. Blob produkcyjnej klasy w GitHub `9c1db49cb8600df088021bb7d0db17d3a520deb4` odpowiada dokładnie lokalnie przetestowanemu plikowi.
- **Granice:** w tym przebiegu nie uruchomiono builda Androida, emulatora, natywnego JNI ani APK. Nie wykonano pełnych testów `AssistantTurnCoordinatorTest` ani nie scalono gałęzi.

## Następny krok

Uruchomić celowane testy projektowe `AssistantTurnCoordinatorTest` z zależnościami Gradle, a następnie podłączać zweryfikowany LLM do interfejsu rozmowy z poszanowaniem zaufanego katalogu i uprawnień narzędzi. Przed scaleniem wykonać przegląd i wymagane kontrole dokładnego SHA; nie twierdzić, że `MASTER-01-03` lub cały LLM jest ukończony.
