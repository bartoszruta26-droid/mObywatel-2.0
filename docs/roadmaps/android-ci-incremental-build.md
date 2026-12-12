<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Android CI — kompilacja przyrostowa, etap 1

## Punkt odniesienia

PR #642: Android prototype build 5,9 min (48937850541), Native LLM API 26 6,8 min i Android GUI 13,2 min (48937850531); walidacja animacji 10,3 min (48937850530). Stara ścieżka GUI była sekwencyjna: 20 min bez kolejki.

Baza etapu: b511a93ae03dcf87b046e9fe81a3c3a4ac6a0c41. Jej Android prototype build 48940772017 nie przeszedł testów JVM. Nie przypisujemy tego wyniku optymalizacji cache. Nie zmieniamy treści dokumentów ani istniejących asercji.

## Etap wdrożony w gałęzi perf

- Gradle Build Cache, równoległość projektów, kompilacja przyrostowa Kotlin i demon w obrębie zadania.
- Maksymalnie dwa workery CI jako ostrożna konfiguracja początkowa; JVM nadal 2 GiB.
- Gradle setup-action przywraca cache, zapis poza PR i poza main jest wyłączony.
- Jedna wartość epoki kompilacji na zadanie (nie na cały workflow); kolejne wywołania Gradle nie zmieniają wersji.
- Testy JVM rzeczywiście wykonują się w CI; cache dotyczy wyników kompilacji, nie zaliczenia testów. Fixture DOCX jest nadal generowany.
- CMake ma jawny opt-in dla launchera ccache, bez zmian ABI, flag optymalizacji ani źródłowego hasha llama.cpp.
- Cache obiektów C/C++ maks. 600 MB; klucz zawiera OS/architekturę, NDK, CMake i hash źródeł/konfiguracji natywnej. ccache sam waliduje kompilator i dane wejściowe. Brak kopiowania .cxx, kluczy podpisu, danych aplikacji i gotowych APK do cache natywnego.
- Cache C/C++ zapisuje wyłącznie zielona kompilacja push main. PR odczytują cache. Raport ccache w podsumowaniu zadania.
- NDK i CMake instalowane tylko gdy brakuje binariów. Gradle profile dostępne jako artefakt z zadania build.
- GUI API 34 i smoke API 26 działają równolegle. Publikacja wymaga powodzenia obu, pobiera artefakt tego samego workflow, sprawdza checksumę i integralność ZIP; odrzuca nieaktualny main. Publiczny plik app-debug.apk pozostaje samodzielny.
- Podpisanie ze stabilnym kluczem nadal wykorzystuje dotychczasową ścieżkę, z wyłączonym Gradle Build Cache dla tego wywołania; nie pomijamy bramki podpisu.

## Kryteria akceptacji

1. Wszystkie istniejące testy i walidacje pozostają wymagane. W szczególności JVM, DOCX/LibreOffice, API 26, Compose UI, testy granic WebView i Bridge oraz motion.
2. Zimny i ciepły przebieg na porównywalnych runnerach: zapisać osobno czasy zadań, czasy kolejki, liczbę UP-TO-DATE/FROM-CACHE i statystyki ccache. Nie przedstawiać celów czasowych jako pomiarów.
3. Zmiana jednego pliku Kotlin: obiekty C/C++ bez zmian powinny trafiać w cache. Zmiana CMake, źródeł JNI, wersji toolchainu albo flag musi poprawnie unieważnić odpowiednie wyniki.
4. Weryfikacja dwóch ABI, minSdk 26, podpisu APK i wersji aktualizacji; publikacja tylko po zielonej walidacji.
5. Oddzielny przebieg z wyłączonym cache jako kontrola poprawności. Porównanie zawartości wyników przy identycznej epoce i konfiguracji podpisu, nie wymaganie identycznych hashów różnych wersji.
6. Zapis danych: mediana co najmniej trzech porównywalnych przebiegów przed/po. Brak pomiaru = niepotwierdzone przyspieszenie.

## Następny etap — nie wdrożony

- Kompilować APK i testowe APK raz na rewizję/konfigurację; przesyłać sprawdzone artefakty do emulatorów API 26/34 i testów tematycznych.
- Osobno sprawdzić bezpieczne ponowne podpisanie już przetestowanego APK albo usunięcie clean przy potwierdzonym zachowaniu AGP i weryfikacji certyfikatu. Nie cache'ować podpisanych APK.
- Test zgodności Configuration Cache (bez ignorowania problemów), cache czystych obrazów AVD, pomiary pamięci i liczby workerów, usunięcie powtórzonych kompilacji między niezależnymi workflow.
- Uzupełnić ścieżki triggerów o zewnętrzne wejścia zasobów graficznych w osobnym przeglądzie.
