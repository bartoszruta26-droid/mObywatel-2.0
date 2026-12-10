<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Granica jednokrotnego wykonania autoryzacji narzędzi AI — 10 grudnia 2026

**Zakres:** MASTER-01-03, MASTER-03-01. **Status:** zaimplementowano na gałęzi `fix/ai-model-repairs-20261210`; nie scalono do `main`.

## Przyczyna

`AssistantToolRegistry` przekazuje funkcję wykonującą narzędzie do `AssistantToolExecutionAuthorization.executeIfAuthorized`. Kontrakt adaptera wymaga jednokrotnego wywołania funkcji i niewykonywania jej po odmowie. Rejestr sprawdzał ważność sesji, ale nie egzekwował sam granicy pojedynczego wywołania. Jeśli adapter wywołał funkcję dwukrotnie, skutkiem mogły być dwa zapisy. Jeśli zachował funkcję do użycia po zwróceniu `Rejected`, mógł wykonać narzędzie później. Mógł też zwrócić `Executed(Success)` bez wywołania funkcji — rejestr prezentował pozorny sukces.

## Zmiana

- Każde `dispatch` ma lokalny atomowy stan `0=oczekuje / 1=wywołanie dopuszczone / 2=autoryzacja zakończona`.
- `compareAndSet(0, 1)` jest punktem rozstrzygającym: wyłącznie pierwszy callback może uruchomić narzędzie; powtórzenie zwraca `EXECUTION_FAILED`.
- W bloku `finally` `compareAndSet(0, 2)` wygasza niewykorzystany callback bez względu na odmowę, wyjątek lub anulowanie; późny callback zwraca `PERMISSION_REVOKED`.
- Deklaracja `Executed` bez rozpoczęcia działania zwraca `EXECUTION_AUTHORIZATION_UNAVAILABLE`.
- Dotychczasowe ograniczenia sesji, autoryzacja na żywo, jawna zgoda dla zapisów, kontrola anulowania i faktyczne wyniki już rozpoczętych działań pozostają w mocy.
- Poprawka nie anuluje skutków, które rozpoczęły się przed zamknięciem sesji, i nie zastępuje wymogu kontroli bieżących uprawnień przez adapter.

## Weryfikacja

- **Kod i testy:** [`59c1fdc`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/59c1fdc66c645281bcf5a59d4fef44a0c5d624a8).
- **Red:** `kotlinc` skompilował rzeczywisty rejestr z poprzedniego commita. Trzy nowe testy regresyjne `AssistantToolAuthorizationBoundaryTest` nie powiodły się zgodnie z oczekiwaniami: podwójne wykonanie zapisu, wykonanie callbacku po odmowie i deklarowany sukces bez wykonania. Dotychczasowe 7 testów przeszło; wynik **7/10**.
- **Green:** po zmianie produkcyjnej klasy, przy identycznym zbiorze testów: **10/10 zaliczonych**. W tym 4 testy `AssistantToolSessionLeaseTest`, 3 testy `AssistantToolSessionRevocationTest` i 3 nowe testy granicy autoryzacji.
- Testy wykonywano na **rzeczywistych produkcyjnych plikach rejestru i dzierżawy**, z `kotlinx-coroutines-core-jvm` oraz lokalnym zamiennikiem `org.junit`; `LlmToolCallProposal` zostało odtworzone w minimalnej postaci z kontraktu projektu. Nie wykonywano pełnego zestawu Gradle/JUnit ani Androida. Nie deklaruje się odbioru pełnego UI.
- Zweryfikowane obiekty Git blob odpowiadają skompilowanym plikom: rejestr `489d8f8e52ccab32bd1d885acb601249e806c417`; nowe testy `d294eec7be169228a82a31c9a338697355f3f36f`.
- Testy ograniczają wykonanie powtórnego i późnego callbacku; nie są dowodem poprawności nieznanych adapterów autoryzacji ani integracji z urządzeniem.

## Dalszy zakres

Uruchomić pełne `AssistantToolRegistryTest`, `AssistantToolSessionRevocationTest` i `AssistantToolAuthorizationBoundaryTest` w projektowym środowisku Gradle/JVM, zweryfikować wymuszanie bieżących uprawnień aplikacji i rozliczanie rzeczywistych wyników narzędzi. Następnie realizować podłączenie LLM do interfejsu po dostarczeniu produkcyjnego katalogu zaufania. Przed scaleniem wykonać przegląd i wymagane kontrole dokładnego SHA.
