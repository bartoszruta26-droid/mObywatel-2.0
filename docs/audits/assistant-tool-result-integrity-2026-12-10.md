<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Integralność wyniku wykonywanego narzędzia AI — 10 grudnia 2026

**Zakres:** MASTER-01-03, MASTER-03-01. **Status:** zaimplementowano na `fix/ai-model-repairs-20261210`, nie scalono do `main`.

## Przyczyna

Ostatnia poprawka `59c1fdc` wymusiła pojedyncze wywołanie callbacku i zablokowała deklarowanie sukcesu bez uruchomienia narzędzia. `AssistantToolRegistry.dispatch` nadal jednak przyjmował wynik `AssistantToolExecutionAuthorizationResult.Executed(result)` od adaptera autoryzacji, nawet jeżeli callback `tool.execute()` zwrócił inny wynik. Adapter mógł ukryć porażkę zapisu lub podmienić zawartość odpowiedzi po rzeczywistym wykonaniu.

## Naprawa

- `AssistantToolRegistry` przechwytuje wynik faktycznie zakończonego wywołania narzędzia w `AtomicReference<AssistantToolResult?>`, niezależnie od przekazania go do adaptera autoryzacji.
- Przy `Executed` zwracany jest utrwalony wynik callbacku, a nie dostarczony przez adapter wynik zastępczy.
- Jeżeli callback nie zakończył się wynikiem, deklaracja `Executed` nadal zostaje odrzucona jako `EXECUTION_AUTHORIZATION_UNAVAILABLE`.
- Niezmienione pozostają: blokada dwukrotnego wykonania, unieważnienie starej sesji, uprzednia kontrola uprawnień, jawne potwierdzenie działań modyfikujących dane oraz propagowanie anulowania.

## Weryfikacja

- **Kod i testy:** [`d654fc7`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/d654fc7e861672a82647608eaf18f090eab622b9).
- **Red:** na bazie produkcyjnej klasy z commita `f244e7e`, dwa nowe testy `AssistantToolAuthorizationBoundaryTest` nie powiodły się z powodu błędnego przypisania wyniku; łącznie 10/12 zaliczonych.
- **Green:** po wprowadzeniu poprawki, ten sam zestaw 12/12 testów Kotlin/JVM zaliczony, obejmując cztery testy `AssistantToolSessionLeaseTest`, trzy `AssistantToolSessionRevocationTest` i pięć `AssistantToolAuthorizationBoundaryTest`.
- Rzeczywiste pliki `AssistantToolRegistry.kt` i `AssistantToolSessionLease.kt` oraz testy skompilowano narzędziem `kotlinc` z biblioteką `kotlinx-coroutines-core-jvm`, lekkim lokalnym zamiennikiem `org.junit` i minimalnym typem `LlmToolCallProposal` zgodnym z kontraktem. To nie jest pełna kompilacja projektu ani uruchomienie jego Gradle/JUnit.
- Zweryfikowano Git blob SHA plików produkcyjnych i nowych testów: `8e6f521535a0883bb5039830799e7d1a32d62914` i `a44fb7ef6fc2c8baa84b705de1fa76bf526dcbc9`, identyczne z testowanymi lokalnie.
- Nie wykonywano emulatora, Android CI, kompilacji APK ani scalenia do `main`.

## Dalsze kroki

Uruchomić całą klasę `AssistantToolRegistryTest` i pozostałe celowane testy w rzeczywistym środowisku Gradle/JVM. Osobno zbadać przypadek `Rejected` zwróconego przez adapter po faktycznym wykonaniu efektu i cykl życia callbacków uruchamianych asynchronicznie. Dopiero po odbiorze i potwierdzonych kontrolach dokładnego SHA integrować gałąź z `main`. Nadal otwarte są: produkcyjny katalog zaufania i podłączenie silnika LLM do interfejsu rozmowy.
