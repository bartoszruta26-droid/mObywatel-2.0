<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Audyt zgodności llama.cpp i kandydatów Qwen/GGUF dla Androida

- Data przeglądu źródeł: 2026-11-30
- Platforma aplikacji: Android, minSdk 26, targetSdk 35, Java/Kotlin 17
- Status: audyt wstępny; bez zatwierdzenia dystrybucji lub aktywacji modelu

## 1. Wstępne ustalenia licencyjne

### llama.cpp

Oficjalne repozytorium `ggml-org/llama.cpp` publikuje plik LICENSE na warunkach MIT. Włączenie kodu wymaga zachowania informacji o prawach autorskich i treści licencji w dystrybucji. Licencję należy przypiąć do konkretnego commitu, a nie tylko do ruchomej gałęzi `master`.

### Qwen/GGUF

Oficjalny wpis Qwen dla Qwen2.5 stwierdza, że modele Qwen2.5 poza wariantami 3B i 72B są objęte Apache-2.0. Oficjalny model `Qwen/Qwen2.5-1.5B-Instruct-GGUF` deklaruje Apache-2.0. To czyni go kandydatem do audytu technicznego, ale nie oznacza zatwierdzenia konkretnego pliku kwantyzacji.

Ważne rozróżnienie: nie wolno przypisywać jednej licencji całej rodzinie Qwen. Qwen2.5-3B jest oznaczony licencją Qwen Research, a Qwen2.5-72B ma odrębne warunki. Każdy model, wariant instrukcyjny, kwantyzacja, tokenizer i ewentualny adapter muszą mieć osobny wpis rejestru licencji.

Qwen2.5 deklaruje obsługę ponad 29 języków. W opublikowanym opisie wymieniono m.in. chiński, angielski, francuski, hiszpański, portugalski, niemiecki, włoski, rosyjski, japoński, koreański, wietnamski, tajski i arabski, a następnie „inne”. Nie traktujemy tego jako dowodu jakości języka polskiego. Karta konkretnego repozytorium GGUF ma etykietę języka English, a opis Qwen2.5 wymienia tylko część obsługiwanych języków; polski musi przejść własny korpus testowy i odsłuch.

### Kandydat do prototypu

- Repozytorium: `Qwen/Qwen2.5-1.5B-Instruct-GGUF`
- Licencja zadeklarowana przez repozytorium: Apache-2.0
- Zadanie: wyłącznie prototyp inferencji tekstowej
- Status: kandydat, nie zatwierdzony model produkcyjny
- Wymagane przed wpisem do zaufanego katalogu: przypięta rewizja repozytorium, nazwa konkretnego pliku GGUF, rozmiar, SHA-256, metadane GGUF, hash chat template/tokenizera, źródło i testy jakości polskiej

Nie pobierano wag. Nie dodano ich do repozytorium ani APK.

## 2. Android NDK i kompatybilność

Aktualny `:app` używa minSdk 26, targetSdk 35 i Java/Kotlin 17. Obecny `app/build.gradle.kts` nie deklaruje `externalNativeBuild`, `CMakeLists.txt` ani filtrów ABI. Włączenie llama.cpp będzie zatem nową ścieżką natywnej kompilacji, a nie zwykłą zależnością Kotlin.

Oficjalna dokumentacja llama.cpp opisuje zarówno gotowy przykład Android Studio w `examples/llama.android`, jak i budowanie przez CMake/Android NDK. Przykład aplikacji udostępnia `GgufMetadataReader`, fasadę `AiChat`, ładowanie pliku z prywatnego katalogu aplikacji i strumień tokenów przez Kotlin Flow; upstream opisuje też wykrywanie obsługiwanych funkcji CPU. Należy najpierw ocenić możliwość użycia tego istniejącego bindingu zamiast pisania własnego JNI, sprawdzając jego zależności, minSdk i licencje komponentów. Ścieżka CMake w dokumentacji używa m.in. `arm64-v8a`, `GGML_NATIVE=OFF`, `GGML_OPENMP=OFF`, `GGML_LLAMAFILE=OFF` i `LLAMA_OPENSSL=OFF`. Nie należy kopiować globalnego `-march` z przykładów starszych instrukcji, ponieważ może podnieść minimalny zestaw instrukcji CPU dla całej biblioteki.

Dokumentacja upstream pokazuje przykład `ANDROID_PLATFORM=android-28`, podczas gdy aplikacja deklaruje minSdk 26. To jest otwarta bramka kompatybilności. Przed integracją trzeba:
1. sprawdzić, czy przypięty commit llama.cpp można skompilować dla API 26;
2. jeśli nie, zdecydować o jawnej degradacji funkcji LLM dla API 26–27 albo o zmianie minimalnej wersji aplikacji — bez cichego podnoszenia wymagań;
3. zbudować co najmniej `arm64-v8a` dla urządzeń ARM64 oraz `x86_64` dla emulatora CI;
4. nie używać `GGML_NATIVE=ON` podczas cross-compilacji;
5. zweryfikować wszystkie biblioteki współdzielone i ich pakowanie do APK;
6. sprawdzić zachowanie przy braku pamięci, anulowaniu, utracie procesu i równoległym zwalnianiu kontekstu.

Nie należy dodawać optymalizacji specyficznych dla CPU bez runtime feature detection i testu na urządzeniu docelowym.

## 3. Proponowana granica integracji

Warstwa Kotlin zależy od `LlmProvider`. Adapter llama.cpp powinien być jedynym elementem zależnym od JNI. Interfejs natywny powinien udostępniać ograniczone operacje:
- utworzenie kontekstu z wcześniej zweryfikowanego pliku GGUF;
- ustawienie limitu kontekstu, liczby wątków i budżetu generowania;
- strumieniowe przekazywanie tokenów;
- anulowanie generowania;
- zwolnienie kontekstu;
- zwrócenie kontrolowanego kodu błędu bez promptu i treści dokumentu w logach.

Nie przekazywać do JNI dowolnej ścieżki z modelu lub odpowiedzi serwera. Ścieżka musi pochodzić z magazynu zainstalowanych modeli po ponownej weryfikacji manifestu, skrótu i zgodności.

## 4. Bramka bezpieczeństwa modelu

Przed otwarciem pliku GGUF:
- sprawdzić, że katalog jest typowany jako zweryfikowany i jego dowód pochodzenia nadal jest aktualny;
- zweryfikować SHA-256 całego pliku i dokładny rozmiar;
- ograniczyć rozmiar, kontekst, liczbę tokenów i pamięć roboczą;
- odczytać metadane GGUF bez aktywowania modelu i odrzucić niezgodną architekturę;
- nie wykonywać kodu ani skryptów z pakietu modelu;
- nie pobierać chat template ani tokenizera z niezaufanego źródła;
- odrzucić nieoczekiwane pliki pomocnicze lub niezgodny hash;
- zachować rozdzielenie treści dokumentów od instrukcji systemowych;
- nie logować promptów, dokumentów, transkrypcji ani danych medycznych.

GGUF jest formatem danych modelu, ale jego parser pozostaje powierzchnią ataku. Wersja parsera musi być przypięta i aktualizowana po przeglądzie poprawek bezpieczeństwa.

## 5. Plan testów przed uznaniem runtime'u za zaimplementowany

### CI i emulator
- kompilacja CMake dla każdego deklarowanego ABI;
- test ładowania i zwalniania kontekstu z małym fixture testowym, bez pobierania wag;
- odrzucenie pliku o złym SHA, rozmiarze lub niezgodnych metadanych;
- streaming, anulowanie i brak zdarzeń po zakończeniu;
- brak wycieku pamięci i poprawne zamknięcie po wyjątku;
- testy kontraktu `LlmProvider` oraz rejestru narzędzi.

### Urządzenie fizyczne
- pierwsze uruchomienie i czas do pierwszego tokenu;
- tokeny/s, RAM szczytowy i pamięć natywna;
- temperatura i throttling podczas dłuższej sesji;
- przerwanie przez telefon, zmianę aplikacji i utratę audio focus;
- API 26 i współczesne API na urządzeniu ARM64;
- tryb samolotowy po instalacji modelu;
- test korpusu polskiego, w tym odmiana, liczby, jednostki, OCR i treść dokumentów;
- odporność na prompt injection w dokumentach i wynikach OCR.

Bez urządzenia fizycznego można zatwierdzić kompilację i testy kontraktowe, ale nie wydajność, termikę ani stabilność produkcyjną.

## 6. Otwarte blokady

- Brak przypiętego commitu llama.cpp i pełnego SBOM dla tej wersji.
- Brak decyzji o docelowych ABI oraz potwierdzenia API 26 dla natywnej biblioteki.
- Brak przypiętej rewizji i SHA-256 konkretnego pliku Qwen GGUF.
- Brak korpusu i wyników jakości języka polskiego dla konkretnej kwantyzacji.
- Brak urządzenia fizycznego do testów RAM, temperatury i przepustowości.
- Brak zgody na pobranie lub aktywację modelu; etap nie wykonuje tych działań.

## 7. Źródła pierwotne

- llama.cpp LICENSE (MIT): https://github.com/ggml-org/llama.cpp/blob/master/LICENSE
- llama.cpp Android build guide: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- Qwen2.5 — licencje wariantów i opis języków: https://qwenlm.github.io/blog/qwen2.5/
- Oficjalny Qwen2.5-1.5B-Instruct-GGUF (licencja i metadane języka): https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF
- Przykład wariantu Qwen2.5-3B z licencją Qwen Research: https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF

Wszystkie licencje i pliki należy ponownie sprawdzić przy przypinaniu konkretnych rewizji. Ten dokument nie jest zgodą na dystrybucję wag.
