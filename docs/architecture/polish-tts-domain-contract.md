// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Kontrakt domenowy polskiego TTS — etap TTS-01A

## Zakres tego etapu

Dodano neutralny względem silnika kontrakt TTS i segmenter tekstu z mapowaniem na zakresy źródłowe. Zmiany nie wprowadzają Sherpa-ONNX, Piper, eSpeak NG, JNI, AudioTrack, usługi odtwarzania w tle ani wag modelu. Nie ma też ekranu użytkownika ani automatycznego pobierania głosu.

To jest przygotowanie domenowe do prototypu TTS offline, a nie działający syntezator i nie spełnia jeszcze kryterium „dźwięk na urządzeniu bez sieci”.

## Kontrakt runtime

`TtsEngine` udostępnia:
- `load(TtsVoiceDescriptor)` — ładowanie wcześniej zainstalowanego głosu;
- `synthesize(text, options)` — strumień uporządkowanych bloków PCM;
- `release()` — zwalnianie zasobów runtime.

Kontrakt nie importuje Compose ani klas konkretnego silnika. `TtsVoiceDescriptor` opisuje identyfikator, wersję, znacznik języka, runtime, format, częstotliwość próbkowania i identyfikator licencji. Pole licencji jest metadanymi; samo jego wypełnienie nie oznacza zatwierdzenia praw do dystrybucji.

Opcje syntezy mają ograniczone, skończone zakresy tempa, wysokości i głośności. Adapter musi zgłosić brak obsługi żądanej opcji zamiast po cichu ją ignorować. Bloki audio mają jawny format PCM S16LE, częstotliwość, liczbę kanałów, numer sekwencji i kontrolę pełnych ramek.

Anulowanie kolektora Flow powinno szybko zatrzymać inferencję i zwolnić zasoby żądania. Implementacja runtime musi być odporna na wielokrotne `release()` i nie może wykonywać połączeń sieciowych podczas syntezy.

## Segmentacja tekstu

`TtsTextSegmenter`:
- nie zmienia pisowni, polskich znaków, liczb ani interpunkcji;
- dzieli tekst według granic białych znaków, a przy długim nieprzerwanym tokenie — na granicy punktu kodowego Unicode;
- liczy długość w punktach kodowych, a nie jednostkach UTF-16;
- zwraca półotwarte zakresy `sourceStartUtf16..sourceEndUtf16`, aby czytnik mógł powiązać wypowiadany fragment z oryginalnym tekstem strony lub akapitu;
- pomija białe znaki między segmentami w tekście przekazywanym do syntezy.

Segmenter nie rozwija skrótów, dat, liczb ani nazw własnych. Takie przekształcenia wymagają osobnego normalizatora polszczyzny z testami i mapowaniem pochodzenia, aby nie zmieniać znaczenia ani pozycji w dokumencie.

## Zgodność Android

Kod pozostaje w istniejącym module `:app`, Kotlin/JVM 17 i nie podnosi `minSdk 26`. Etap nie dodaje zależności natywnych, uprawnień mikrofonu ani usług Android. Korzysta z istniejącego stosu korutyn i Flow.

## Testy

Testy JVM sprawdzają:
- puste i białe źródła;
- segmentację polskich znaków i zachowanie zakresów źródłowych;
- długie tokeny;
- pary surogatów i indeksowanie UTF-16;
- twarde spacje;
- niepoprawny UTF-16 i nieprawidłowe limity;
- walidację deskryptora głosu, zakresów opcji, formatu PCM i układu kanałów.

## Blokady przed rzeczywistym silnikiem offline

Przed dołączeniem konkretnego AAR i modelu trzeba osobno:
1. przypiąć wersję Sherpa-ONNX i sprawdzić artefakt AAR, ABI ARM64/x86_64, zawartość bibliotek `.so`, SBOM i licencje zależności;
2. potwierdzić model i prawa do wag, danych głosowych oraz fonetyzatora niezależnie od licencji silnika;
3. rozstrzygnąć sposób fonemizacji polskiej dla konkretnego modelu;
4. uzyskać urządzenie referencyjne do pomiarów jakości, RAM, CPU, czasu pierwszego dźwięku i real-time factor;
5. wykonać test z wyłączoną siecią oraz testy cyklu życia i pamięci natywnej.

Do czasu przejścia tych bramek nie dołączać wag do APK, nie publikować pakietu głosu i nie deklarować jakości ani wydajności. Dalszy bezpieczny etap może rozwijać normalizator polskiego tekstu i adapter testowy bez modelu.


## Rozszerzenie o plan prozodii (TTS-01H)

`TtsTextNormalizationResult` zawiera teraz plan `TtsProsodyPlan`, wyliczany podczas normalizacji z wybranym profilem odczytu. Plan zawiera segmenty fraz, zakresy źródłowe i wynikowe UTF-16, tempo, zakres wysokości, styl, pauzę po frazie oraz wskazówki akcentowania.

`TtsProsodySegment.toTtsOptions()` przekształca tempo, styl i zakres wysokości w opcje kontraktu `TtsEngine`. Odtwarzacz jest odpowiedzialny za odczekanie `pauseAfterMs` pomiędzy kolejnymi segmentami; pauzy nie są dopisywane do treści tekstu. Kontrakt możliwości został rozszerzony o sterowanie stylem, zakresem wysokości i akcentem słownym.

Wiodącym kandydatem ONNX jest polski Matcha-TTS-PL z 18 tokenami stylu. Mapper tokenów jest jawnie specyficzny dla tego modelu i nie może być używany z innym checkpointem bez weryfikacji. Obecny etap nie implementuje jeszcze adaptera ONNX ani odtwarzacza, dlatego nie generuje audio.
