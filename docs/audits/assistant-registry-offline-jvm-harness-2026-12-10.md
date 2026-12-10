<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Powtarzalne testy regresji rejestru narzędzi AI — 10 grudnia 2026

**Zakres:** MASTER-01-03, MASTER-03-01. **Status:** narzędzie i wyniki zapisane na gałęzi `fix/ai-model-repairs-20261210`, poza `main`.

## Cel i zmiana

Dotychczasowe poprawki autoryzacji narzędzi miały lokalne zestawy regresji, ale 25 istniejących testów `AssistantToolRegistryTest` nie było wykonywanych łącznie z 17 nowymi testami współbieżności. Wprowadzono jedno polecenie **offline** do powtarzania ich w kolejnych turach bez kompilacji Androida:

```bash
bash scripts/test-assistant-registry-jvm.sh
```

Skrypt kompiluje rzeczywiste produkcyjne `LlmProvider.kt` (w tym `LlmToolCallProposal`), `AssistantToolSessionLease.kt`, `AssistantToolRegistry.kt`, pięć klas testowych oraz prywatny, minimalny zamiennik API JUnit. Używa `kotlinc`, `kotlin` i `kotlinx-coroutines-core-jvm.jar`, nie korzysta z Gradle, SDK Androida, emulatora ani sieci. Pliki klas i JAR są tymczasowe. Testy z `@Test(timeout=...)` otrzymują ograniczony czas, pozostałe domyślnie 15 s.

## Weryfikacja rzeczywistych plików

- **Kod narzędzia:** [`4ba133e`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/4ba133eafeddceee5a346a3e9fcd17ee5253c9f4).
- Testy z kodem pobranym z GitHuba i zweryfikowanym przez `git hash-object`: produkcyjny rejestr blob `45d0dc5f07c6b37d979cb7189daafb79c7fb1a41`; dzierżawa sesji `c9539f00190aeabee65ea580b8d387f352efe310`; pełny `LlmProvider.kt` `94eb6882539b6a565cc0b17891cb61b2fe2332c5`; historyczny test rejestru `33d3f5bafadf44cb5eac8eb5fc6ee496b0871731`.
- **GREEN:** `AssistantToolRegistryTest` **25/25**, `AssistantToolSessionLeaseTest` **4/4**, `AssistantToolSessionRevocationTest` **3/3**, `AssistantToolAuthorizationBoundaryTest` **7/7**, `AssistantToolAsyncAuthorizationTest` **3/3**. Razem **42/42**, kod zakończenia 0.
- **Kontrola wykrywania błędu (mutacja, wyłącznie w lokalnej kopii):** pominięto warunek odmowy dla narzędzia spoza listy dozwolonych. Ten sam skrypt wykrył regresję `AssistantToolRegistryTest.rejectsUnknownAndNonAllowlistedToolsWithoutExecution` i zakończył się kodem 1, **41/42**. Po przywróceniu źródła **42/42**. Zmodyfikowana kopia nigdy nie została zapisana na GitHubie.
- Zweryfikowane SHA plików skryptu, modułu pomocniczego i README w zdalnym drzewie: `aa542c94e5df4d8e4a4b1d882016b178f6d874a4`, `56bc1d9de42bc9a2c32be078145060584032aad5`, `8e83c2952d32e26ad6f6e1752e54c60e4edf8935`, `212797bc3a31709835492041371c14dcad1323fb`.

## Granice wniosku

Jest to **izolowany zestaw diagnostyczny Kotlin/JVM**, nie pełny projektowy JUnit ani `./gradlew test`. Minimalne API JUnit jest używane tylko przez ten skrypt; nie obejmuje wszystkich funkcji JUnit. Nie przeprowadzono kompilacji/CI Androida, emulatora, natywnego JNI ani nowego APK; nie scalono gałęzi do `main`.

## Punkt wznowienia

Wykonać pełny projektowy Gradle/JUnit i odbiór integracji na dokładnym SHA, bez dodatkowych przebiegów Android CI wbrew ustaleniom. Następnie kontynuować podłączanie rzeczywistego lokalnego silnika LLM do interfejsu rozmowy z aktywnym katalogiem zaufania i weryfikacją uprawnień użytkownika.
