<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Kontrola kolejności zdarzeń strumienia LLM — 10 grudnia 2026

**Zakres:** MASTER-01-03 i MASTER-03-01. **Status:** zaimplementowano na `fix/ai-model-repairs-20261210`, nie scalono do `main`.

## Błąd

Koordynator rozmowy akceptował `TextDelta`, `ToolCallProposed`, `Usage` i `Completed` również bez wcześniejszego `Started`. Dopuszczał powtarzanie `Started` i `Usage`. Taki nieprawidłowy strumień mógł publikować tekst lub propozycje działań, zamiast zatrzymać rundę błędem protokołu.

## Zmiana

- Klasa `AssistantLlmRoundLifecycle` śledzi stan osobno dla każdej rundy modelu.
- Przed przekazaniem tekstu lub propozycji narzędzia koordynator wymaga prawidłowej kolejności zdarzeń. Niepoprawny strumień kończy się `PROVIDER_PROTOCOL_ERROR`; istniejąca obsługa błędu próbuje anulować generowanie.
- `Failed` przed `Started` pozostaje dozwolone (np. brak modelu przy inicjalizacji).
- Kolejny przegląd aktywności korutyny następuje po zakończeniu odbioru strumienia, przed zwróceniem wyniku.
- Dwa dotychczasowe testy limitów strumienia otrzymały `Started` w danych wejściowych, aby testować rzeczywiście limit, a nie naruszenie protokołu.

## Weryfikacja

- **Kod i testy:** [`b4c6c71`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/b4c6c7179a88a7c21261b3631d9ef032c1b0e66d).
- **10/10** lokalnych scenariuszy protokołu Kotlin/JVM; **6/6** testów klasy `AssistantLlmRoundLifecycle` wykonanych w lokalnym JVM z lekkim zamiennikiem API JUnit. Zawartość produkcyjnej klasy, którą testowano, odpowiada dokładnie blobowi `66c9d97e72af7d69cc7549845e0a54ef52e99295` w GitHub.
- **Sześć nowych testów regresyjnych** dodano do `AssistantTurnCoordinatorTest` dla błędów inicjalizacji, tekstu, narzędzi, `Started`, `Completed` i `Usage`. **Nie uruchomiono całej klasy koordynatora ani tych testów w pełnym zestawie Gradle/JUnit.**
- Brak nowych przebiegów Androida, emulatora, kompilacji APK i nowego PR. Nie potwierdzono odbioru interfejsu.

## Dalsze kroki

Wykonać ukierunkowany zestaw `AssistantTurnCoordinatorTest` w środowisku z zależnościami projektu, następnie podłączyć zweryfikowany lokalny LLM do interfejsu rozmowy z zachowaniem wymagań zaufania i autoryzacji narzędzi. Scalenie kumulatywnej gałęzi wymaga osobnego przeglądu i wymaganych kontroli dokładnego SHA.
