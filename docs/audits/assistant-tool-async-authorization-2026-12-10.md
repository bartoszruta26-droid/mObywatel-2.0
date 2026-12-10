<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Wywołanie narzędzia rozpoczęte przed przedwczesnym końcem autoryzacji — 10 grudnia 2026

**Obszar:** MASTER-01-03, MASTER-03-01. **Status:** zaimplementowano na `fix/ai-model-repairs-20261210`, poza `main`.

## Przyczyna źródłowa

`AssistantToolRegistry.dispatch` przechowywał poprawny wynik callbacku wyłącznie po jego zakończeniu. Jeżeli adapter autoryzacji uruchomił callback w osobnej korutynie i zakończył `executeIfAuthorized` przed końcem callbacku, rejestr odczytywał `actualResult == null` i zbyt wcześnie zwracał `Rejected` — także gdy narzędzie właśnie zapisywało dokument lub później zwracało błąd. Skutkiem mogła być powtórna próba działania, którego rzeczywisty wynik był jeszcze nieznany.

## Zmiana

- Każde wywołanie rejestru otrzymuje sygnał zakończenia `CompletableDeferred<Unit>`. Callback, który przeszedł straż jednorazowego wykonania `actionState`, kończy ten sygnał w `finally`, również po anulowaniu.
- Po zakończeniu `executeIfAuthorized` rejestr sprawdza, czy callback został już uruchomiony. Jeśli tak, **czeka na jego koniec** i dopiero potem zwraca przechwycony rzeczywisty wynik `AssistantToolResult`.
- Adapter kończący się odmową, zwykłym wyjątkiem lub podstawionym sukcesem nie może nadpisać wyniku dopuszczonego i zakończonego działania.
- Callback uruchomiony *dopiero po* zakończeniu adaptera nadal jest blokowany przez wcześniejsze `actionState.compareAndSet(0, 2)`. Czekanie nie udziela nowych uprawnień. Zawieszenie jest anulowalne zgodnie z kontraktem Kotlin Coroutines.
- Rozpoczętego działania nie wycofuje się automatycznie. Jeśli narzędzie nigdy nie zakończy pracy, wywołanie pozostaje zawieszone do anulowania nadrzędnej korutyny; operacje z efektami nadal wymagają osobnego nadzoru czasu i idempotencji.

## Testy i dowody

- **Kod i testy:** [`877a625`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/877a62531c812467607974775a96056ee3dbb7c6).
- **Red:** na poprzednim kodzie `73e3543` przeszło 14/17 testów. Trzy nowe testy w `AssistantToolAsyncAuthorizationTest` odtworzyły: przedwczesne `Rejected`, wyjątek adaptera podczas trwającego zapisu oraz fałszywy `Executed(Success)` podczas rzeczywistej awarii narzędzia.
- **Green:** po zmianie 17/17 testów Kotlin/JVM; zestaw powtórzono **20 razy**, bez niepowodzeń. W zestawie: `AssistantToolSessionLeaseTest` (4), `AssistantToolSessionRevocationTest` (3), `AssistantToolAuthorizationBoundaryTest` (7), `AssistantToolAsyncAuthorizationTest` (3).
- Testowano rzeczywiste produkcyjne klasy `AssistantToolRegistry` i `AssistantToolSessionLease` z `kotlinx-coroutines-core-jvm`, lokalnym zamiennikiem `org.junit` oraz minimalnym typem `LlmToolCallProposal` zgodnym z kontraktem. Nie uruchomiono pełnego Gradle/JUnit ani 25 dotychczasowych testów `AssistantToolRegistryTest`.
- Zdalne Git blob SHA zgadzają się z lokalnie zweryfikowanymi plikami: rejestr `45d0dc5f07c6b37d979cb7189daafb79c7fb1a41`; nowe testy `31513ba7a3559501d731d518e5a3bd06ce4edb5a`.
- **Bez** Android CI, emulatora, natywnego JNI, nowego APK, nowego PR i scalenia do `main`.

## Punkt wznowienia

Uruchomić 25 istniejących scenariuszy `AssistantToolRegistryTest` z projektem oraz wszystkie nowe testy w właściwym Gradle/JUnit. Zweryfikować konkretny adapter autoryzacji w aplikacji, w tym anulowanie i ograniczanie czasu operacji. Po kontroli zaufania modelu kontynuować podłączanie lokalnego LLM do interfejsu rozmowy; nie traktować całego MASTER-01-03 ani aplikacji jako odebranych.
