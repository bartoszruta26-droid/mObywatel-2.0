<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Anulowanie generowania po nieoczekiwanym błędzie koordynatora AI — 10 grudnia 2026

**Zakres:** MASTER-01-01, MASTER-01-03 i MASTER-03-01. **Status:** kod i testy na gałęzi `fix/ai-model-repairs-20261210`; nie scalono do `main`.

## Przyczyna

`AssistantTurnCoordinator.run` wywoływał `cancelGeneration` przy `CancellationException`, przekroczeniu limitu i błędach protokołu, ale nie przy pozostałych `Exception`. Gdy obsługa `onEvent` rzuciła wyjątek w trakcie odbioru `TextDelta`, lub dostawca zgłosił nieoczekiwaną awarię strumienia, koordynator zwracał `Failed(PROVIDER_FAILURE)` bez jawnego anulowania aktywnej generacji. Adapter natywnego silnika mógł nie otrzymać sygnału sprzątania zasobów.

## Naprawa

Dodano wywołanie `cancelGeneration(request.requestId)` w obsłudze nieoczekiwanego `Exception`. Istniejąca funkcja używa `withContext(NonCancellable)`, aby próbować wykonać `provider.cancel`, i przechwytuje jego wyjątki. Nie zmieniono zawartości wyników, decyzji o narzędziach ani obsługi `CancellationException`.

## Weryfikacja

- **Kod i testy:** [`95c00ec`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/95c00ecb9352070cfae4f4c4e4f54dcccd7908c9).
- **Red:** rzeczywisty `AssistantTurnCoordinator.kt` pobrany z GitHuba (`cb293d0552c6d6296d7f261b849329db8e32e570`) skompilowano w Kotlin/JVM z lokalnymi dublerami kontraktów dostawcy i rejestru. Test błędu odbiorcy odpowiedzi zwrócił `PROVIDER_FAILURE`, ale licznik `provider.cancel` wynosił **0**, nie 1.
- **Green:** po zmianie **3/3 scenariusze**: błąd odbiorcy anuluje generowanie; nieoczekiwany wyjątek w `Flow` dostawcy anuluje generowanie; zakończony strumień `STOP` nie wywołuje zbędnego anulowania.
- Zawartość zmienionego źródła ma Git blob SHA `830b5a242457ce2f341d89c2e40ade8d64f770bf`, identyczny z lokalnie kompilowanym plikiem. Dodano trzy testy do istniejącego `AssistantTurnCoordinatorTest`, którego blob SHA wynosi `f70f822897d1815d146f6f2b06463bb6b65a6d29`.
- **Ograniczenia:** zielone testy uruchomiono na rzeczywistym pliku koordynatora, lecz pozostałe domenowe zależności zastąpiono lokalnymi dublerami. **Nie uruchomiono trzech nowych testów w pełnym zestawie JUnit/Gradle**, ani Android CI, emulatora czy APK. Nie weryfikowano natywnego zwolnienia zasobów na ARM64.

## Ryzyka i punkt wznowienia

Gałąź ma rozbieżną historię z `main`, którego najnowszy commit podczas analizy: `c2a52e5534dc615389004bc723fb502d54342e54`. Nie scalać ani nie tworzyć PR automatycznie, jeśli uruchomi to nieuzgodnione kontrole Androida. Najpierw uruchomić celowane testy projektowe koordynatora w środowisku JVM, następnie przejrzeć nowsze commity na `main`, rozwiązać ewentualne konflikty i zweryfikować dokładny SHA przygotowany do integracji.
