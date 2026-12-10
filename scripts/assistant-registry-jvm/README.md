<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Izolowane testy rejestru narzędzi asystenta

Z katalogu repozytorium uruchom `bash scripts/test-assistant-registry-jvm.sh`. Skrypt kompiluje **rzeczywiste** pliki `LlmProvider.kt`, `AssistantToolSessionLease.kt` i `AssistantToolRegistry.kt` wraz z pięcioma klasami testowymi. Nie wymaga SDK Androida, Gradle, emulatora ani połączenia z siecią. Wszystkie pliki wynikowe trafiają do katalogu tymczasowego usuwanego po wykonaniu.

Wymagania: dostępne `kotlinc`, `kotlin` i `kotlinx-coroutines-core-jvm.jar`. Domyślnie bibliotekę pobiera się z katalogu `../lib` względem polecenia `kotlinc`; gdy jest gdzie indziej, ustaw `KOTLINX_COROUTINES_JAR=/ścieżka/do/kotlinx-coroutines-core-jvm.jar`. Kod zakończenia jest niezerowy, jeśli źródła, biblioteka lub którykolwiek test zawiodą.

Ważne: skrypt używa **minimalnego, prywatnego zamiennika API JUnit** i osobnego uruchamiacza respektującego `@Test(timeout=...)`. To izolowane testy diagnostyczne Kotlin/JVM, **nie** pełny JUnit/Gradle, test Androida ani odbiór aplikacji. Zestaw podstawowy zawiera 42 testy; po dodaniu nowych testów aktualizuj listę klas w `RegistrySmokeRunner.kt`.
