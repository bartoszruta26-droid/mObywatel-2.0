<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Audyt zgodności llama.cpp i kandydatów Qwen/GGUF dla Androida

- Data przeglądu źródeł: 2026-11-30
- Platforma aplikacji: Android, minSdk 26, targetSdk 35, Java/Kotlin 17
- Aktualizacja implementacyjna: 2026-12-09 — ograniczony adapter CPU w `:app`; odbiór urządzenia i aktywacja zaufanego modelu pozostają osobne.
- Pierwotny audyt z 2026-11-30 dotyczył ruchomej gałęzi `master`. Bieżący etap przypina llama.cpp v1.1.1 do `1579b02545274244eb159d204218d8dfab37baf0`; dalsze odniesienia do pierwotnego audytu zachowują jego datę.

## 0. Zakres bieżącego adaptera i dowody do zebrania

| Element | Przyjęta konfiguracja |
|---|---|
| Źródła runtime | `ggml-org/llama.cpp`, commit `1579b02545274244eb159d204218d8dfab37baf0` (v1.1.1) |
| Archiwum źródeł | SHA-256 `4dbb399c78926173db017bf6305c2293193d6701def327ecb886790ec8016862`; CMake `FetchContent` weryfikuje `URL_HASH` |
| Narzędzia | NDK `29.0.13113456`, CMake `3.31.6`, AGP `9.1.1`, Gradle `9.3.1`, JDK 17 |
| Aplikacja | minSdk 26, targetSdk 35, compileSdk 37; bez podnoszenia minimalnej wersji systemu |
| ABI nowej biblioteki | `arm64-v8a` i `x86_64`; filtry dotyczą natywnego celu, nie usuwają ABI dotychczasowych zależności całej aplikacji |
| Biblioteka | Własny JNI `obywatel_llama`, rdzeń llama/ggml CPU; bez importu upstreamowego modułu Android wymagającego API 33 |
| Kontrole CI | Kompilacja obu ABI; pełny GUI na API 34 x86_64 oraz osobny `LlamaNativeSmokeTest` na API 26 x86_64 |
| Licencja w APK | Pełny MIT w `assets/licenses/llama-cpp-v1.1.1-LICENSE.txt` oraz dodatkowe noty w `llama-cpp-v1.1.1-NOTICE.txt`, oba z adnotacją REUSE |

Konfiguracja kompilacji i testy są częścią przygotowywanej zmiany; ich obecność nie stanowi jeszcze dowodu pomyślnego wykonania. Wyniki należy przypiąć do rzeczywiście testowanej głowy PR i późniejszego main. Test JNI używa wyłącznie małych, nieprawidłowych plików utworzonych podczas testu; nie pobiera ani nie aktywuje wag. Do pełnego odbioru generowania potrzebny jest odrębny test poprawnego modelu, strumienia, zaufania i urządzeń docelowych.

Granica wykonania to istniejący `LlmProvider`. Dostarczenie JNI nie konfiguruje zaufanego katalogu ani nie zastępuje walidacji modelu; ekran rozmowy pozostaje lokalną pomocą do czasu odebrania całego przepływu.

### 0.1. Ograniczony dowód wykonania na hoście — 2026-12-09

Własny JNI i rzeczywisty `LlamaCppProvider` przeszły trzy testy opt-in z Qwen2.5-0.5B Q4_0 na hoście Linux x86_64. Model: rewizja `9217f5db79a29953eb74d5343926648285ec7e67`, 428 730 208 bajtów, zweryfikowany SHA-256 `7671c0c304e6ce5a7fc577bcb12aba01e2c155cc2efd29b2213c95b18edaf6ed`.

- Dwie rzeczywiste generacje przy temperaturze 0 dały deterministyczny tekst: 24 tokeny wejściowe i 2 wyjściowe. Końcowy przebieg hostowy Debug potwierdził 3/3 testy; dwie generacje trwały odpowiednio 917 ms i 750 ms. To czasy scenariusza hostowego, nie pomiar Androida ani deklaracja wydajności telefonu.
- Sprawdzono rzeczywiste anulowanie po pierwszym fragmencie tekstu i ponowne użycie providera, odrzucenie znaczników sterujących ChatML w treści oraz pięć ponownych utworzeń backendu.
- Osobno wykonano 72 testy JVM (32 nowe i 40 istniejących). Trzy testy hostowe są domyślnie pomijane bez `OBYWATEL_LLAMA_HOST_MODEL` i zostały uruchomione oddzielnie z tym ustawieniem.

Źródło scenariuszy: [LlamaCppNativeIntegrationTest](../../obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/data/LlamaCppNativeIntegrationTest.kt). Wagi użyto lokalnie poza repozytorium; APK i standardowe CI ich nie pobierają. Test hostowy nie włącza produkcyjnego katalogu zaufania ani pełnej rozmowy w UI. Wyniki ABI/NDK, emulatorów API 26/34 i fizycznego ARM64 pozostają osobnymi bramkami.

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

W pierwotnym audycie nie pobierano wag. W późniejszym teście hostowym użyto osobnego Qwen2.5-0.5B Q4_0 opisanego w sekcji 0.1; nie dodano wag do repozytorium ani APK. Kandydat 1.5B nadal wymaga własnego odbioru.

## 2. Android NDK i kompatybilność

Przed bieżącym etapem `:app` nie deklarował `externalNativeBuild`, CMake ani filtrów ABI. Adapter wprowadza własną kompilację NDK w `app/src/main/cpp/llama/CMakeLists.txt`, zachowując minSdk 26, targetSdk 35 i Java/Kotlin 17. Oba workflow Androida instalują i buforują dokładnie wybrane wersje NDK/CMake; dotychczasowe filtry `obywatel-android/**` obejmują nowy C++, CMake, testy i pliki licencyjne.

Oficjalna dokumentacja llama.cpp opisuje zarówno gotowy przykład Android Studio w `examples/llama.android`, jak i budowanie przez CMake/Android NDK. Przykład aplikacji udostępnia `GgufMetadataReader`, fasadę `AiChat`, ładowanie pliku z prywatnego katalogu aplikacji i strumień tokenów przez Kotlin Flow; upstream opisuje też wykrywanie obsługiwanych funkcji CPU. Należy najpierw ocenić możliwość użycia tego istniejącego bindingu zamiast pisania własnego JNI, sprawdzając jego zależności, minSdk i licencje komponentów. Ścieżka CMake w dokumentacji używa m.in. `arm64-v8a`, `GGML_NATIVE=OFF`, `GGML_OPENMP=OFF`, `GGML_LLAMAFILE=OFF` i `LLAMA_OPENSSL=OFF`. Nie należy kopiować globalnego `-march` z przykładów starszych instrukcji, ponieważ może podnieść minimalny zestaw instrukcji CPU dla całej biblioteki.

**Rozbieżność wykryta 2026-11-30 i potwierdzona w przypiętym v1.1.1:** oficjalny moduł `examples/llama.android/lib` deklaruje `minSdk = 33`, `compileSdk = 36`, NDK `29.0.13113456`, CMake `3.31.6` oraz ABI `arm64-v8a` i `x86_64`. Używa m.in. `GGML_NATIVE=OFF`, `GGML_BACKEND_DL=ON`, `GGML_CPU_ALL_VARIANTS=ON`, `GGML_LLAMAFILE=OFF` i `LLAMA_OPENSSL=OFF`. Oficjalny workflow upstream buduje osobny wariant natywny z `ANDROID_PLATFORM=android-31` dla `arm64-v8a`; nie jest to dowód działania gotowego modułu Android na API 26. Wcześniejsza obserwacja `android-28` nie jest wystarczającą podstawą do uznania obecnego bindingu za zgodny z aplikacją.

Wniosek: **nie można bezpośrednio dołączyć aktualnego `examples/llama.android/lib` do aplikacji z minSdk 26 i twierdzić, że zachowano zgodność.** Potrzebna jest osobna decyzja architektoniczna: (a) przygotowanie i zweryfikowanie własnego adaptera/native build dla API 26, (b) jawne ograniczenie funkcji LLM do urządzeń/API obsługiwanych przez osobny moduł, jeżeli platforma i dystrybucja na to pozwolą, albo (c) zmiana minSdk całej aplikacji po decyzji produktowej. Nie używać `tools:overrideLibrary` ani nie obniżać deklarowanego minSdk bez testów na najniższym API.

Warunki odbioru integracji:
1. utrzymać przypięty commit i hash archiwum oraz rozliczyć rzeczywiście budowane komponenty, ich licencje i skrypty generujące kod; pełny SBOM pozostaje odrębnym dowodem;
2. sprawdzić możliwość kompilacji i uruchomienia na API 26; sama kompilacja z `ANDROID_PLATFORM=android-26` nie dowodzi zgodności runtime;
3. zdecydować, czy funkcja ma być dostępna tylko na wyższym API, czy wymagany jest własny wariant dla API 26 — bez cichego podnoszenia minSdk;
4. zbudować co najmniej `arm64-v8a` dla urządzeń ARM64 oraz `x86_64` dla emulatora CI;
5. nie używać `GGML_NATIVE=ON` podczas cross-kompilacji; zachować runtime feature detection i sprawdzić każdą zoptymalizowaną ścieżkę CPU;
6. zweryfikować wszystkie biblioteki współdzielone, ich ładowanie i pakowanie do APK;
7. sprawdzić zachowanie przy braku pamięci, anulowaniu, utracie procesu i równoległym zwalnianiu kontekstu.

Nie należy dodawać optymalizacji specyficznych dla CPU bez runtime feature detection i testu na urządzeniu docelowym.

### 2.1. Migawka aktualnego przykładu Android upstream

Oficjalny przykład `examples/llama.android` udostępnia `GgufMetadataReader`, fasadę `AiChat`/`InferenceEngine`, ładowanie modelu z prywatnego pliku aplikacji oraz strumień tokenów przez Kotlin Flow. W module bibliotecznym zadeklarowano `arm64-v8a` i `x86_64`, NDK 29, CMake 3.31.6, `minSdk 33` i Java 17. To jest najbardziej obiecujący punkt odniesienia dla adaptera, ale jego deklaracja minSdk blokuje bezpośrednie użycie w aplikacji minSdk 26 bez odrębnego wariantu i testów.

Upstreamowy workflow CMake dla Androida pokazuje kompilację `arm64-v8a` z `ANDROID_PLATFORM=android-31`, `GGML_NATIVE=OFF`, `GGML_OPENMP=OFF` i `LLAMA_OPENSSL=OFF`. Ten job nie buduje pełnego modułu bibliotecznego na API 26 ani nie weryfikuje `x86_64`. Własny CI musi zatem jawnie testować każdy deklarowany ABI i minimalny poziom API.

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

## 6. Pozostałe warunki odbioru

- Potwierdzić faktyczny wynik kompilacji nowej biblioteki dla `arm64-v8a` i `x86_64`, jej obecność w APK oraz ładowanie na API 26 i API 34. Sam wpis minSdk ani udana kompilacja nie potwierdzają wykonania.
- `LlamaNativeSmokeTest` sprawdza utworzenie/zamknięcie sesji, limity, nieprawidłowy i ucięty GGUF, nieznane uchwyty, powtórne zamknięcie oraz anulowanie przed ładowaniem. Nie zastępuje generowania na poprawnych wagach.
- Rozliczyć rzeczywiście dołączone komponenty i odrębne noty w rdzeniu; pełny upstream MIT oraz zielony REUSE nie są samodzielnym dowodem kompletnego SBOM.
- Przypiąć rewizję, rozmiar, SHA-256 i metadane konkretnego Qwen GGUF oraz chat template/tokenizera przed dopuszczeniem modelu do zaufanego katalogu.
- Odebrać korpus języka polskiego i rzeczywistą generację dla konkretnej kwantyzacji; hostowy test syntetyczny ma osobny, ograniczony zakres.
- Zebrać wyniki fizycznego ARM64 na API 26 i współczesnym API: RAM, temperatura, przepustowość, przerwanie i tryb offline.
- Integracja runtime nie ustanawia źródła zaufania katalogu ani nie aktywuje modelu produkcyjnego. Te warunki zachowują własne kryteria odbioru.

## 7. Źródła pierwotne

Źródła bieżącego pinu:

- [llama.cpp v1.1.1 — przypięty commit](https://github.com/ggml-org/llama.cpp/tree/1579b02545274244eb159d204218d8dfab37baf0).
- [Pełny MIT i copyright 2023–2026 The ggml authors](https://github.com/ggml-org/llama.cpp/blob/1579b02545274244eb159d204218d8dfab37baf0/LICENSE).
- [Upstream Android Gradle: minSdk 33, NDK 29 i CMake 3.31.6](https://github.com/ggml-org/llama.cpp/blob/1579b02545274244eb159d204218d8dfab37baf0/examples/llama.android/lib/build.gradle.kts).
- [Przypięte archiwum źródeł](https://github.com/ggml-org/llama.cpp/archive/1579b02545274244eb159d204218d8dfab37baf0.tar.gz).

Historyczne źródła pierwotnego audytu (ruchome gałęzie wymagają ponownego sprawdzenia przed użyciem innej wersji):

- llama.cpp LICENSE (MIT): https://github.com/ggml-org/llama.cpp/blob/master/LICENSE
- llama.cpp Android build guide: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- llama.cpp Android binding Gradle configuration (minSdk, NDK, CMake, ABI): https://github.com/ggml-org/llama.cpp/blob/master/examples/llama.android/lib/build.gradle.kts
- llama.cpp upstream Android CI: https://github.com/ggml-org/llama.cpp/blob/master/.github/workflows/build-android.yml
- Qwen2.5 — licencje wariantów i opis języków: https://qwenlm.github.io/blog/qwen2.5/
- Oficjalny Qwen2.5-1.5B-Instruct-GGUF (licencja i metadane języka): https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF
- Przykład wariantu Qwen2.5-3B z licencją Qwen Research: https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF

Wszystkie licencje i pliki należy ponownie sprawdzić przy przypinaniu konkretnych rewizji. Licencja llama.cpp upstream jest MIT i wymaga zachowania informacji o prawach autorskich oraz treści licencji. Licencja kodu runtime nie obejmuje automatycznie wag, tokenizerów, chat template ani danych treningowych. Ten dokument nie jest zgodą na dystrybucję wag.

## 8. Decyzja wdrożeniowa — 2026-12-09

Bieżący etap wprowadza ograniczony własny adapter CPU do `:app`, przypięty do wskazanego źródła i narzędzi. Zastępuje wcześniejsze odroczenie samych CMake/NDK/JNI z audytu 2026-11-30. Oficjalny moduł Android wymagający minSdk 33 nie jest importowany; aplikacja zachowuje minSdk 26.

Nowa biblioteka ma przenośną bazę CPU (`GGML_NATIVE=OFF`, bez globalnego `-march`), wyłączone dynamiczne backendy, OpenMP, GPU, serwer i zdalne wykonywanie. Sama inferencja działa lokalnie; pobranie przypiętych źródeł przez CMake jest operacją kompilacji. Warstwa providera pobiera plik przez granicę zaufanego magazynu przed wywołaniem JNI. Dowód aktualności jest ponownie sprawdzany po obliczeniu tokenu i przed publikacją końcowego fragmentu oraz zakończenia; nie oznacza to przerwania już trwającego wywołania natywnego w chwili zmiany katalogu. JNI ma ograniczony kontekst i liczbę wątków oraz kontrolowane błędy bez promptów i ścieżek w komunikatach.

Bramkę techniczną tworzą oba ABI, test JNI API 26, istniejące testy kontraktu i pełny GUI API 34. Job publikujący APK zależy od sukcesu osobnego joba API 26, więc publikacja nie może wyprzedzić tej kontroli. Wyniki zapisuje się po rzeczywistym wykonaniu. Odbiór fizycznego ARM64, jakości językowej, pamięci i temperatury pozostaje otwarty. Dostarczenie adaptera nie oznacza działającej pełnej rozmowy w UI ani aktywacji niepodpisanego katalogu lub produkcyjnych wag.

### Arkusz odbioru: przerwanie lokalnej inferencji na urządzeniu

Próba dotyczy tylko lokalnej rozmowy, nie instalowania ani usuwania modelu. Użyj autoryzowanej kompilacji testowej, zaufanego modelu uprzednio aktywowanego w środowisku testowym i neutralnego tekstu (np. „Wymień pory roku”). Żadnych dokumentów, danych kont ani usług urzędowych. Jeśli w kompilacji nie ma lokalnej rozmowy lub nie można potwierdzić aktywacji modelu, zapisz **nie wykonano**; nie zastępuj próby zrzutem ustawień AI.

| Przebieg | Kryterium odbioru |
| --- | --- |
| Zatrzymaj generowanie po pojawieniu się pierwszego fragmentu | Po potwierdzeniu zatrzymania strumień poprzedniej odpowiedzi nie dopisuje treści. Wynik nie wygląda na ukończony. |
| Wyślij nowy, inny neutralny tekst po zatrzymaniu, w trybie samolotowym | Nowa odpowiedź dotyczy nowego żądania; żaden fragment poprzedniego nie pojawia się w jej strumieniu. Zapisz osobno brak generowania i ewentualne przełączenie trybu. |
| Rozpocznij osobną próbę i przełącz aplikację w tło, następnie wróć | Zanotuj zachowanie faktyczne: kontynuacja, przerwanie lub błąd. Nie zakładaj, że tło oznacza anulowanie. Po powrocie nie może pojawić się zduplikowany stan ani fragment przypisany do innego żądania. |

Dla każdej próby zapisz osobny PASS/FAIL/NIE WYKONANO, pełny SHA APK, Android API, ABI i identyfikator testowego modelu. Nie zapisuj promptów użytkowników ani treści odpowiedzi w załącznikach; wystarczą znaczniki początku, zatrzymania i kolejnego żądania oraz wynik obserwacji. [Test hostowy JNI](../../obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/data/LlamaCppNativeIntegrationTest.kt) pozostaje odrębnym dowodem i nie zalicza odbioru urządzenia.
