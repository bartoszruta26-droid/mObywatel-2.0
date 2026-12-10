<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Wyjątki argumentów przed i podczas generowania AI — 10 grudnia 2026

**Zakres:** MASTER-01-01, MASTER-01-03 i MASTER-03-01. **Status:** zaimplementowano na `fix/ai-model-repairs-20261210`, nie scalono do `main`.

## Przyczyna

`AssistantTurnCoordinator.run` interpretował każde `IllegalArgumentException` jako `CONTEXT_LIMIT_REACHED` — również gdy wyjątek powstał w `LlmProvider.generate().collect` albo w callbacku `onEvent` po rozpoczęciu generowania. W rezultacie błędnie raportował usterkę jako nieprawidłowy kontekst i nie próbował wywołać `provider.cancel(requestId)`, choć generator mógł nadal pracować. Obsługa pozostałych `Exception` została już wcześniej poprawiona w `95c00ec`, dlatego błąd dotyczył specyficznie tego typu wyjątku.

## Minimalna naprawa

- `providerAttempted` rozdziela błędy wejściowej walidacji od błędów po wejściu w wywołanie dostawcy.
- Gdy `IllegalArgumentException` powstaje po `providerAttempted=true`, koordynator próbuje anulować dostawcę i zwraca `PROVIDER_FAILURE`; nie przedstawia wyjątku strumienia jako limitu kontekstu.
- Błędne dane wykryte w prewalidacji nadal zwracają `CONTEXT_LIMIT_REACHED`, bez wywoływania ani anulowania nieuruchomionego dostawcy.
- Obsługa `CancellationException`, limitów oraz nieoczekiwanych pozostałych wyjątków nie została zmieniona.

## Weryfikacja

- **Kod i testy:** [`d276633`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/d276633a08ef86d780bd3a24a9788c7757d6dfc4).
- **Red:** rzeczywisty plik `AssistantTurnCoordinator.kt` pobrany z GitHuba (`830b5a242457ce2f341d89c2e40ade8d64f770bf`) w Kotlin/JVM z izolowanymi dublerami kontraktów: `onEvent` rzucający `IllegalArgumentException` zwrócił `Failed(CONTEXT_LIMIT_REACHED)`, nie oczekiwany `Failed(PROVIDER_FAILURE)`; brak anulowania generowania. Test zakończył się niepowodzeniem.
- **Green:** po zmianie **6/6** scenariuszy na rzeczywistym pliku `AssistantTurnCoordinator.kt`: dwa przypadki `IllegalArgumentException` z aktywnym dostawcą, nieprawidłowy kontekst przed wywołaniem dostawcy, dwa przypadki innego błędu strumienia oraz normalny koniec bez anulowania.
- Kompilator `kotlinc`, `kotlinx-coroutines-core-jvm`, lokalne duble kontraktów. Zweryfikowany Git blob produkcyjnego pliku: `68ecbfec69a3d9b836d797345bdb4a35d586d7fd`, identyczny z lokalnie uruchomionym źródłem.
- Dwa nowe testy zapisano w `AssistantTurnCoordinatorTest` i rozszerzono kontrolę prewalidacji; Git blob pliku testowego `432071f25d8b0a98eccc80591d54429b4172dd3f`. **Nie zostały uruchomione w pełnym zestawie Gradle/JUnit.** Lokalny zestaw korzystał z własnych dublerów, a nie z całego produkcyjnego grafu zależności.
- Brak Android CI, emulatora, natywnego JNI, nowego APK, nowego PR i scalenia do `main`.

## Punkt wznowienia

Uruchomić celowane testy projektowe `AssistantTurnCoordinatorTest` w środowisku Gradle/JVM, zweryfikować politykę obsługi wyjątków callbacku UI w produkcyjnym adapterze, następnie rozwiązać rozbieżność gałęzi z aktualnym `main` przed wymaganymi kontrolami dokładnego SHA. Nie tworzyć PR uruchamiającego nieuzgodnione kontrole Androida.
