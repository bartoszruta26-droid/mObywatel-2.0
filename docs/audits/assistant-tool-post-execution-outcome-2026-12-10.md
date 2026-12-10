<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Integralność wyniku narzędzia przy późnej odmowie autoryzatora — 10 grudnia 2026

**Zakres:** MASTER-01-03, MASTER-03-01. **Status:** zaimplementowano na `fix/ai-model-repairs-20261210`; nie scalono do `main`.

## Przyczyna

Poprzednie poprawki `59c1fdc` i `d654fc7` blokowały podwójny callback i podstawianie dowolnego wyniku przez adapter `AssistantToolExecutionAuthorization`. Nadal jednak dwa scenariusze rozbieżności pozostawały możliwe: gdy adapter wywoła `action()`, doczeka jego zakończenia i **dopiero później** (1) zwróci `Rejected` lub (2) rzuci zwykły wyjątek, rejestr zgłaszał `Rejected` mimo faktycznie wykonanego działania. Użytkownik mógł nieświadomie ponowić zapis lub inną operację z efektem.

## Minimalna naprawa

- `AssistantToolRegistry.dispatch` sprawdza zapamiętany `actualResult` po zakończeniu wywołania adaptera, **przed** analizą jego deklaracji `Executed/Rejected`.
- Po wyjątku adaptera innym niż `CancellationException` zwraca zapisany wynik narzędzia, o ile działanie zakończyło się i wynik został przechwycony.
- Brak faktycznie zakończonego wywołania wciąż powoduje odrzucenie, podobnie jak dotychczas. Rejestr nadal wymaga uprawnień, scope dokumentów i zgody na działanie, uniemożliwia powtórny callback i zachowuje propagowanie anulowania.
- Poprawka nie gwarantuje transakcyjnego cofania efektów ani nie dowodzi poprawności nieznanych adapterów autoryzacji.

## Dowody

- **Kod i testy:** [`6b06ebd`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/6b06ebd54b4cbb961b0f1af0d592b3d15e2dd86d).
- Testy napisano przed poprawką. **RED:** nowy scenariusz odmowy po zakończonym zapisie dał `Rejected(EXECUTION_AUTHORIZATION_REVOKED)`, a scenariusz wyjątku po zapisie dał `Rejected(EXECUTION_AUTHORIZATION_UNAVAILABLE)`. Wynik starych 12 i dwóch nowych: **12/14**.
- **GREEN:** po poprawce **14/14** celowanych testów Kotlin/JVM, w tym 4 testy blokady sesji, 3 testy unieważniania oraz 7 testów granicy autoryzacji. Kompilator `kotlinc`, `kotlinx-coroutines-core-jvm`, lokalny zamiennik `org.junit`; `LlmToolCallProposal` wzięto z minimalnej zgodnej struktury kontraktu.
- Zweryfikowano identyczność przetestowanych plików i zapisanych Git blob SHA: rejestr `e7d4962395bc598311c2206f2f02e80cdfe8570c`, testy `9d717a5731e172201437eab1b61c6321a0d0cab9`.
- **Ograniczenia:** projektowy `AssistantToolRegistryTest` (25 testów), pełne Gradle, Android, emulator, APK i CI nie były wykonywane. Brak scalenia do `main`.

## Następny krok

Uruchomić cały zestaw `AssistantToolRegistryTest` i testy współbieżności w rzeczywistym środowisku Gradle/JVM, a następnie zbadać callback rozpoczęty przed końcem autoryzacji, lecz kończący się po jej zwróceniu, aby nie zgłaszać przedwczesnego sukcesu lub nie ukryć efektu. Dalsza integracja LLM z ekranem rozmowy wymaga produkcyjnego katalogu zaufania i sprawdzenia `runtimeReady`.
