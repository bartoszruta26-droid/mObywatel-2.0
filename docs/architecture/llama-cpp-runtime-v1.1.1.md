<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Lokalny adapter llama.cpp — pierwszy komponent wykonawczy

## Przypięte źródło

| Właściwość | Wartość |
| --- | --- |
| Upstream | `ggml-org/llama.cpp` |
| Wydanie | `v1.1.1` |
| Commit | `1579b02545274244eb159d204218d8dfab37baf0` |
| Archiwum | `https://github.com/ggml-org/llama.cpp/archive/1579b02545274244eb159d204218d8dfab37baf0.tar.gz` |
| SHA-256 archiwum | `4dbb399c78926173db017bf6305c2293193d6701def327ecb886790ec8016862` |
| NDK | `29.0.13113456` |
| CMake w Gradle | `3.31.6` |
| Minimalne API aplikacji | 26, bez zmiany |
| ABI silnika | `arm64-v8a`, `x86_64` |
| Backend | CPU, bazowy zestaw instrukcji docelowego ABI |

Archiwum pobrano z adresu konkretnego commitu i obliczono jego SHA-256. CMake ponownie wymaga tego skrótu przez `URL_HASH`. Nie używa ruchomego taga ani gałęzi. Kod upstream pozostaje zależnością kompilacji, a nie zestawem plików skopiowanym do repozytorium aplikacji. Budowanie nie pobiera wag.

`app/build.gradle.kts` ogranicza wyłącznie nową kompilację CMake przez `defaultConfig.externalNativeBuild.cmake.abiFilters`. Nie ustawia globalnego `ndk.abiFilters`; pozostałe biblioteki i funkcje aplikacji zachowują dotychczasowe ABI. Warstwa Kotlin musi zgłaszać brak silnika na urządzeniu bez odpowiedniej biblioteki.

## Zakres natywny

Biblioteka `libobywatel_llama.so` statycznie łączy rdzeń `llama` i backend `ggml` CPU. Wyłączone są `llama-common`, serwer, aplikacja upstream, narzędzia, przykłady, OpenSSL, subprocess, RPC, GPU, OpenMP, KleidiAI oraz dynamiczne ładowanie backendów. Linker ustawia wyrównanie segmentów do 16 KiB, RELRO i natychmiastowe wiązanie symboli. Nie dodano globalnego `-march` ani instrukcji AVX/SSE4 wymagających nowszego CPU niż bazowe ABI.

Wariant `Debug`, z którego powstaje obecnie udostępniane APK, używa `-O2` dla pięciu celów tego komponentu: `obywatel_llama`, `llama`, `ggml`, `ggml-base`, `ggml-cpu`. Zachowane są symbole `-g` i asercje upstream dla Debug. Rdzeń CPU przypiętego upstream sam nie włącza optymalizacji w Debug; pozostawienie domyślnych flag oznaczałoby wykonywanie kosztownych obliczeń bez optymalizacji. Użyto `target_compile_options` z warunkiem konfiguracji, bez zmiany globalnych flag C/C++, poziomu instrukcji ABI lub innych modułów Androida. Osobna konfiguracja hosta Debug potwierdziła 73 polecenia kompilacji runtime z końcowym `-O2`, zachowanym `-g` i bez `-march`.

To własny mały mostek JNI do publicznego C API. Gotowy moduł Android upstream na przypiętej rewizji wymaga `minSdk = 33`; nie obniżono jego deklaracji ani nie użyto `tools:overrideLibrary`. Zgodność własnego wariantu API 26 wymaga osobnego testu emulatora. Niniejszy etap zastępuje wcześniejsze odkładanie całej implementacji natywnej w audycie `llama-cpp-qwen-android-compatibility.md`; nie rozstrzyga jeszcze jakości, wydajności i gotowości konkretnego modelu na fizycznym urządzeniu.

## Kontrakt JNI

`pl.gov.obywatel.android.ai.assistant.data.LlamaJniBridge` udostępnia:

| Metoda | Zachowanie |
| --- | --- |
| `create(contextTokens, threads)` | Rejestruje uchwyt; kontekst 128–4096 tokenów, 1–8 wątków. |
| `load(handle, pathUtf8)` | Otwiera regularny plik przez `O_NOFOLLOW`, kontroluje rozmiar i ładuje model dekoderowy. |
| `prepare(handle, roles, contentsUtf8, maxOutputTokens, temperature, topP)` | Formatuje pełną rozmowę szablonem modelu, sprawdza tokeny i budżet kontekstu, wykonuje prefill; zwraca liczbę tokenów wejścia. |
| `next(handle)` | Wykonuje rzeczywiste próbkowanie i obliczenie kolejnego tokenu; zwraca jego bajty UTF-8 lub `null` po EOS/limicie. |
| `cancel(handle)` | Ustawia atomową flagę także podczas ładowania lub obliczania promptu; nie czeka na blokadę obliczeń. |
| `close(handle)` | Wyrejestrowuje uchwyt i anuluje pracę. Bieżące wywołanie zachowuje zasoby przez `shared_ptr` do zakończenia. |

Anulowanie uchwytu jest terminalne. Następna generacja po anulowaniu wymaga nowego uchwytu. `cancel` i `close` nie zgłaszają błędu dla nieznanego lub już zamkniętego uchwytu. Ostatnie zwolnione wystąpienie zwalnia również zasoby backendu. Funkcje ładowania i dekodowania otrzymują natywne callbacki anulowania.

Role są małymi literami: `system`, `user`, `assistant`. W tym etapie nie obsługujemy propozycji narzędzi ani typowanych cytatów. Wejściowa treść jest tokenizowana osobno, z odrzuceniem tokenów `CONTROL` i `USER_DEFINED`, przed użyciem szablonu. Treść użytkownika nie może wprowadzić tokenu zmieniającego rolę, np. znacznika ChatML. Brak lub nieobsługiwany szablon kończy żądanie błędem; nie ma zastępczego szablonu.

JNI zwraca token jako `ByteArray`, ponieważ granica tokenu może wypaść wewnątrz znaku UTF-8. Kotlin odpowiada za dekodowanie przyrostowe, sekwencje zatrzymania i brak zdarzeń po zakończeniu. Pusty fragment nadal jest tokenem i liczy się do limitu; nie powinien tworzyć pustego `TextDelta`.

## Granice zaufania i błędy

Mostek nie jest źródłem uprawnień do otwarcia modelu. Produkcyjny wywołujący musi wybrać aktualny wpis podpisanego katalogu, ponownie sprawdzić SHA-256/rozmiar, ABI/RAM oraz ścieżkę zarządzanego magazynu. Sam rejestr ani dowolna ścieżka użytkownika nie stanowią dowodu. Dołączenie biblioteki nie ustawia `runtimeReady` ani nie aktywuje katalogu, którego aplikacja nie skonfigurowała.

Diagnostyka upstream jest wyciszona. Wyjątki JNI zawierają wyłącznie stałe komunikaty, bez ścieżki, promptu i treści dokumentu. Nieprawidłowe wejście/szablon/limit daje `IllegalArgumentException`, niedostępny uchwyt lub błąd wykonania `IllegalStateException`, anulowanie `java.util.concurrent.CancellationException`, a faktyczne `std::bad_alloc` — `OutOfMemoryError`. Nie interpretujemy każdego błędu ładowania jako braku RAM.

## Licencja i walidacja

Pełna licencja MIT z przypiętego commitu, z atrybucją `Copyright (c) 2023-2026 The ggml authors`, znajduje się w `app/src/main/assets/licenses/llama-cpp-v1.1.1-LICENSE.txt` i jest dołączana do APK. Ten wpis dotyczy silnika; nie obejmuje licencji żadnych przyszłych wag, tokenizerów ani innych zasobów modelu.

Zbudowano lokalnie rdzeń CPU i bibliotekę JNI na hoście x86_64 z dokładnie wskazanego archiwum. Kompilacja hosta nie jest dowodem działania na Androidzie. Wymagane są osobne bramki budowania ARM64/x86_64, uruchomienia JNI na API 26 i dotychczasowych testów Androida. Odbiór `MASTER-01-01` pozostaje częściowy do uruchomienia podpisanego modelu na fizycznym ARM64, pomiarów pamięci/opóźnienia oraz potwierdzenia strumieniowania i anulowania bez sieci.

### Rzeczywista inferencja na hoście — 9 grudnia 2026

Wykonano `LlamaCppNativeIntegrationTest` z rzeczywistym plikiem Qwen, JNI i dostawcą `LlamaCppProvider`. Wszystkie trzy testy przeszły. Obejmowały strumień dwóch kolejnych żądań z ponownym ładowaniem i zwalnianiem modelu, anulowanie bez późniejszych zdarzeń i ponowne żądanie po anulowaniu oraz odrzucenie tokenu zmieniającego rolę. Sprawdzono także wielokrotne tworzenie/zamykanie backendu i idempotentne zamykanie uchwytu.

| Zasób testowy | Przypięta wartość |
| --- | --- |
| Repozytorium modelu | `Qwen/Qwen2.5-0.5B-Instruct-GGUF` |
| Rewizja | `9217f5db79a29953eb74d5343926648285ec7e67` |
| Plik | `qwen2.5-0.5b-instruct-q4_0.gguf` |
| Rozmiar | 428 730 208 bajtów |
| SHA-256 | `7671c0c304e6ce5a7fc577bcb12aba01e2c155cc2efd29b2213c95b18edaf6ed` |
| Kontekst i wątki | 512 tokenów, 2 wątki CPU |
| Parametry żądania | temperatura 0, maksymalnie 16 tokenów odpowiedzi |
| Środowisko pierwszego przebiegu | host x86_64, biblioteka CMake Release |
| Wyniki pierwszych dwóch żądań | 2801 ms i 2620 ms; każde 24 tokeny wejścia i 2 tokeny wyjścia |
| Środowisko drugiego przebiegu | host x86_64, biblioteka CMake Debug z `-O2`, `-g` i asercjami |
| Wyniki Debug | 917 ms i 750 ms; każde 24 tokeny wejścia i 2 tokeny wyjścia; 3/3 testy przeszły |

Czas mierzono dla całego wywołania dostawcy, obejmującego ładowanie i generowanie. Przebiegi wykonano osobno; ich czas może zależeć od pamięci podręcznej plików i obciążenia hosta, więc nie służą do porównania wydajności konfiguracji. Test korzystał wyłącznie z syntetycznego promptu. Wagi są zewnętrznym zasobem testowym; test nie pobiera ich automatycznie, a repozytorium i APK ich nie zawierają. Przed uruchomieniem test sprawdza dokładny rozmiar i SHA-256. Zmienna `OBYWATEL_LLAMA_HOST_MODEL` wskazuje świadomie przygotowany plik; bez niej test jest pomijany. Wyniki dotyczą funkcjonalności na hoście i nie określają opóźnienia, RAM ani temperatury fizycznego urządzenia Android.

## Źródła

- [Wydanie upstream v1.1.1](https://github.com/ggml-org/llama.cpp/releases/tag/v1.1.1)
- [Publiczne C API przypiętej wersji](https://github.com/ggml-org/llama.cpp/blob/1579b02545274244eb159d204218d8dfab37baf0/include/llama.h)
- [Przykład simple-chat przypiętej wersji](https://github.com/ggml-org/llama.cpp/blob/1579b02545274244eb159d204218d8dfab37baf0/examples/simple-chat/simple-chat.cpp)
- [Konfiguracja Android upstream](https://github.com/ggml-org/llama.cpp/blob/1579b02545274244eb159d204218d8dfab37baf0/examples/llama.android/lib/build.gradle.kts)
- [Android: oddzielne filtry budowania i pakowania ABI](https://developer.android.com/studio/projects/gradle-external-native-builds)
