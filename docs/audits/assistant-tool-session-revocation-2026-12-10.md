<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Unieważnianie oczekujących wywołań narzędzi po zamknięciu sesji — 10 grudnia 2026

**Zakres:** MASTER-01-03, MASTER-03-01. **Status:** zaimplementowano na `fix/ai-model-repairs-20261210`, nie scalono do `main`.

## Ustalenie z analizy kodu

`AssistantToolRegistry.clearSession(sessionId)` usuwał wyłącznie rekord liczników. Operacja `dispatch`, która wcześniej pobrała `SessionCalls` i oczekiwała na `ToolConfirmationGateway.confirm` lub na `AssistantToolExecutionAuthorization.executeIfAuthorized`, zachowywała dostęp do starego rekordu i mogła następnie wywołać `tool.execute`. Nowe wywołanie z tym samym identyfikatorem sesji otrzymywało już nowy licznik, bez możliwości odróżnienia starej operacji. To ustalenie wynika z przeglądu rzeczywistej ścieżki wykonywania; testy integracyjne rejestru nie były jeszcze uruchomione.

## Zmiana

- Każdy `SessionCalls` posiada nieprzenoszalną do nowej sesji instancję `AssistantToolSessionLease`, z atomowym, nieodwracalnym unieważnieniem.
- `clearSession` unieważnia rekord w ramach operacji `ConcurrentHashMap.computeIfPresent` i usuwa go z mapy.
- Stara operacja jest odrzucana po oczekiwaniu na zgodę i przed przekazaniem do autoryzatora. Jeżeli zamknięcie nastąpi wewnątrz asynchronicznego autoryzatora, kontrola `beginExecution()` odmawia rozpoczęcia działania narzędzia.
- Działanie dopuszczone do wykonania **przed** zamknięciem sesji może się zakończyć; zwracany jest jego rzeczywisty wynik zamiast mylącego „odrzucono”. Kod nie cofa ani nie przerywa już rozpoczętych efektów zewnętrznych.
- Ponowne utworzenie sesji o tym samym identyfikatorze otrzymuje niezależny rekord i nową blokadę.

## Dowody i ograniczenia

- **Kod:** [`2898b69`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/2898b691441ff4af3085d3e02c2eac4aadca4747).
- **Kotlin/JVM, `AssistantToolSessionLeaseTest`: 4/4 zaliczone**, wykonane narzędziem `kotlinc` z lokalnym zamiennikiem API JUnit. SHA zawartości testowanego pliku w repozytorium: `c9539f00190aeabee65ea580b8d387f352efe310`; SHA testów: `f53a9001c5729d1999174c77747400134a5e1ea9`. Odpowiadają plikom lokalnym zweryfikowanym `git hash-object`.
- **Testy współbieżności rejestru:** dodano 3 testy `AssistantToolSessionRevocationTest`: zamknięcie podczas zgody, zamknięcie podczas opóźnionej autoryzacji oraz ukończenie rzeczywiście rozpoczętego działania. **Nie uruchomiono ich jeszcze** ani wcześniejszej klasy `AssistantToolRegistryTest`.
- Próba czerwonego etapu w izolowanym szkielecie zawsze dopuszczającym działanie: 0/4. Po wprowadzeniu sprawdzanej implementacji: 4/4. **Nie jest to odtworzenie w pełnym rejestrze projektu**.
- Nie wykonywano kompilacji Androida, emulatora, natywnego JNI, nowego PR ani APK. Nie potwierdzono poprawności całej integracji z Androidem.

## Ryzyka i dalsze kroki

Priorytet to uruchomienie `AssistantToolSessionRevocationTest` i `AssistantToolRegistryTest` w środowisku Gradle/JVM, a także weryfikacja rzeczywistego mechanizmu unieważniania uprawnień sesji po stronie aplikacji. Zamknięcie sesji w rejestrze nie oznacza anulowania działania, które już rozpoczęto. Przed scaleniem wykonać wymagane kontrole dokładnego SHA i przegląd kumulatywnej gałęzi.
