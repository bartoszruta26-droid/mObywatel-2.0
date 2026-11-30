<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Zadanie: Polski silnik syntezy mowy offline dla Androida

> Status: **Do wykonania**  
> Typ: praca techniczna / nowy moduł  
> Platforma: Android  
> Tryb: całkowicie offline  
> Docelowa postać: samodzielna biblioteka Android `.aar` oraz aplikacja demonstracyjna

## Cel

Dodać do aplikacji Android niezależny, całkowicie lokalny polski silnik syntezy mowy (TTS), umożliwiający odczytywanie tekstu i dokumentów bez połączenia z Internetem. Najpierw przeprowadzić weryfikację techniczną i prototyp ONNX, następnie zaimplementować moduł jako samodzielną bibliotekę Android `.aar`. Na potrzeby prototypu przyjmujemy, że właściciel projektu pozyska wymagane licencje ręcznie; przed publiczną redystrybucją nadal trzeba dołączyć właściwe dokumenty i atrybucje.

## Założenia i decyzje architektoniczne

- Praca **wyłącznie offline**: brak usług chmurowych, wysyłania tekstu i telemetrii modułu; brak zależności od sieci podczas syntezy.
- Android, Kotlin oraz natywna warstwa inferencji/JNI, jeżeli wymaga jej wybrana biblioteka.
- Preferowany format wykonawczy: **ONNX**; runtime do oceny: ONNX Runtime lub Sherpa-ONNX, zależnie od zgodności dokładnego grafu i operatorów.
- Wiodący kandydat ekspresyjny: **polski Matcha-TTS-PL ONNX** (`hvsr-robotics/tts-pl-matcha-v2`), ponieważ udostępnia style tokeny tempa, zakresu wysokości i intonacji pytań.
- Kandydat lżejszy: **Piper VITS ONNX**; wariant awaryjny: RHVoice przez Android TTS API.
- Nie zakładać, że każdy model ONNX jest kompatybilny z Sherpa-ONNX; wykonać test na dokładnym grafie, wejściach, fonetyzatorze, ABI i API 26.
- Na etapie prototypu nie blokować prac oczekiwaniem na dokumenty licencyjne; właściciel projektu pozyska licencje ręcznie. Zachować identyfikatory źródeł, wersje i atrybucje, a redystrybucję uruchomić dopiero po przekazaniu dokumentów.
- UI nie może zależeć bezpośrednio od klas Sherpa-ONNX. Całość ma korzystać z własnego kontraktu `TtsEngine`.
- Porównać model bazowy w pakiecie z importem dodatkowych pakietów modeli offline.

## Zakres prac

### 1. Audyt repozytorium i środowiska

- Zinwentaryzować strukturę projektu Android, języki, wersje Gradle/AGP/Kotlin, `minSdk`/`targetSdk`, architekturę modułów i istniejące komponenty audio.
- Ustalić obsługiwane ABI urządzeń (co najmniej `arm64-v8a`; `armeabi-v7a` tylko, jeśli uzasadnione i wspierane).
- Sprawdzić zgodność Sherpa-ONNX z toolchainem oraz sposób dystrybucji bibliotek natywnych.
- Nie aktualizować globalnie zależności bez uzasadnienia i testów regresyjnych.

### 2. Audyt licencyjny i pochodzenia modeli — bramka przed dystrybucją

- Oddzielnie ustalić licencję biblioteki Sherpa-ONNX, kodu i wersji Piper, każdego modelu głosowego, danych głosowych, eSpeak NG i pozostałych zależności.
- Zapisać odnośniki do licencji, wersje, sumy kontrolne, autorów oraz wymagane oznaczenia.
- Przeanalizować konsekwencje GPL-3.0 dla dystrybucji komponentów Piper oraz kompatybilność z licencją aplikacji.
- Nie umieszczać modelu w wydaniu produkcyjnym do czasu potwierdzenia licencji i prawa do redystrybucji.
- Przygotować `THIRD_PARTY_NOTICES` oraz zestawienie SBOM/licencji.

### 3. Prototyp inferencji offline

- Dodać minimalny moduł demonstracyjny, bez naruszania istniejących funkcji aplikacji.
- Zintegrować Sherpa-ONNX i właściwy zestaw plików modelu polskiego.
- Załadować model, wygenerować krótki tekst po polsku do PCM/WAV i odtworzyć go przez `AudioTrack`.
- Przeprowadzić test przy wyłączonym Wi-Fi i transmisji komórkowej; potwierdzić brak żądań sieciowych modułu.
- Zmierzyć czas inicjalizacji, opóźnienie pierwszego dźwięku, szybkość syntezy i RAM na fizycznych urządzeniach.

### 4. Kontrakt i biblioteka

Zdefiniować stabilny interfejs obejmujący:

- inicjalizację i zwalnianie modelu;
- syntezę tekstu do danych audio;
- odtwarzanie strumieniowe lub porcjowane;
- pauzę, wznowienie, zatrzymanie i anulowanie;
- stan silnika i raportowanie błędów;
- wybór głosu, szybkości, głośności oraz wysokości głosu, o ile obsługuje ją model/implementacja;
- możliwość zmiany backendu bez zmian w czytniku i UI.

Zabezpieczyć wywołania JNI, cykl życia obiektów natywnych, anulowanie coroutine i brak wycieków pamięci.

### 5. Polski moduł normalizacji tekstu i prozodii

- Normalizacja interpunkcji, białych znaków i podziału na zdania.
- Kontekstowy odczyt liczb, dat, godzin, ułamków, jednostek i symboli.
- Rozwijanie skrótów ogólnych i specjalistycznych.
- Konfigurowalne słowniki wymowy: polski ogólny, medyczny, łaciński i farmakologiczny.
- Obsługa tekstów wielojęzycznych i fragmentów łacińskich bez bezwarunkowego spolszczania.
- Testy homografów, odmiany liczebników i niejednoznaczności kontekstowej.
- Nie zmieniać merytorycznej treści dokumentu.
- Generować plan prozodii: granice fraz, pauzy, zmienne tempo, zakres wysokości głosu, styl neutralny/spokojny/wyraźny oraz ostrożne wskazówki akcentowania.
- Zwolnić przy dawkach, jednostkach, liczbach medycznych, ostrzeżeniach i instrukcjach; neutralne, długie fragmenty przyspieszać nieznacznie.
- Chronić przecinki dziesiętne, godziny, skróty i mapowanie UTF-16.
- Pytania zamknięte i otwarte rozróżniać zachowawczo; nie nadawać automatycznie rosnącej intonacji każdemu pytaniu.
- Nie udawać emocji, których checkpoint nie obsługuje. Pełna ekspresja emocjonalna wymaga modelu wytrenowanego na odpowiednich etykietach.

### 6. Odtwarzacz i praca w tle

- Kolejka wypowiedzi, odtwarzanie porcjowane i ograniczony bufor RAM.
- Pauza/wznowienie, przewijanie po zdaniach lub akapitach, zmiana szybkości.
- Android Foreground Service i notyfikacja sterująca zgodna z docelową wersją Androida.
- Audio focus, przerwania, słuchawki, Bluetooth i wyjście audio.
- Wznawianie od ostatniego stabilnego punktu (identyfikator dokumentu i pozycja/offset).
- Nie generować całego dokumentu do pamięci przed rozpoczęciem odtwarzania.

### 7. Integracja źródeł tekstu

Kolejność wdrażania:

1. Wklejony tekst i TXT.
2. PDF z warstwą tekstową.
3. DOCX.
4. HTML.
5. EPUB.
6. Tekst dostarczony przez istniejący moduł OCR.

Ekstrakcja tekstu ma być oddzielona od TTS. OCR skanów PDF pozostaje odpowiedzialnością modułu OCR; silnik TTS otrzymuje tekst i strukturę akapitów.

### 8. Zarządzanie modelami offline

- Katalog głosów i metadane: identyfikator, język, autor, wersja, format, częstotliwość próbkowania, licencja, źródło i SHA-256.
- Import pakietu modeli z pamięci urządzenia.
- Walidacja kompletności, formatu, sum kontrolnych i zgodności wersji.
- Instalacja atomowa, bezpieczne usuwanie i wybór aktywnego głosu.
- Dokumentacja pakowania modelu bazowego oraz pakietów dodatkowych bez pobierania ich przez aplikację.

### 9. Testy, bezpieczeństwo i wydajność

- Testy jednostkowe normalizacji, słowników i segmentacji.
- Testy instrumentacyjne silnika, `AudioTrack`, cyklu życia i usługi w tle.
- Testy długich dokumentów, anulowania, błędnych modeli, braku pamięci i przerwań audio.
- Testy na urządzeniach o różnych zasobach; raport RAM, CPU, temperatury i real-time factor.
- Weryfikacja wycieków pamięci natywnej i braku blokowania głównego wątku.
- Nie logować treści dokumentów, danych medycznych ani tekstów wejściowych.
- Test sieciowy potwierdzający brak ruchu sieciowego inicjowanego przez moduł TTS.

## Proponowany układ modułu

```text
polish-tts/
├── core/          # TtsEngine, konfiguracja, stany, błędy
├── engine/        # SherpaOnnxEngine, loader, adapter modelu
├── text/          # normalizacja, segmentacja, słowniki
├── models/        # katalog, import, walidacja, metadane
├── player/        # AudioTrack, kolejka, sterowanie
├── reader/        # adaptery TXT/PDF/DOCX/HTML/EPUB/OCR
├── service/       # odtwarzanie w tle
├── storage/       # ustawienia, historia, zakładki
├── demo/          # demonstrator samodzielnego AAR
└── test/          # testy jednostkowe i instrumentacyjne
```

Ostateczny układ Gradle należy dostosować do faktycznej struktury repozytorium. Nie tworzyć równoległego, nieużywanego szkieletu, jeśli istnieją już odpowiedniki.

## Kryteria odbioru

- [ ] Repozytorium i środowisko Android zinwentaryzowane, zgodność wybranych zależności potwierdzona.
- [ ] Udokumentowano licencje kodu, modeli, danych głosowych i fonetyzatora; zatwierdzono możliwość dystrybucji głosu.
- [ ] Co najmniej jeden polski głos generuje audio na fizycznym urządzeniu Android bez Internetu.
- [ ] Moduł działa z wyłączoną łącznością i nie wysyła tekstu ani telemetrii.
- [ ] Biblioteka ma własny kontrakt API i działa w aplikacji demo bez zależności UI od backendu.
- [ ] Długi tekst jest odtwarzany porcjami bez nadmiernego RAM i blokowania UI.
- [ ] Pauza, wznowienie, zatrzymanie, przerwanie i praca w tle przechodzą testy.
- [ ] Normalizator przechodzi przygotowany korpus polszczyzny ogólnej i medycznej.
- [ ] Import modelu weryfikuje SHA-256 i odrzuca pakiety niekompletne lub niezgodne.
- [ ] CI, testy instrumentacyjne i regresyjne przechodzą; APK/AAR są zbudowane i sprawdzone.
- [ ] Dokumentacja opisuje budowę, dodawanie modeli, ograniczenia, pomiary i licencje.

## Kolejność realizacji / bramki

1. Inwentaryzacja projektu i audyt licencji.
2. Minimalny prototyp offline na urządzeniu.
3. Decyzja o modelu i sposobie dystrybucji.
4. Biblioteka AAR i aplikacja demonstracyjna.
5. Polski normalizator i słowniki wymowy.
6. Odtwarzacz, usługa w tle i trwałe wznawianie.
7. Integracja źródeł dokumentów.
8. Testy wydajności, bezpieczeństwa, regresji i dokumentacja.

## Źródła do weryfikacji

- Polski Matcha-TTS-PL ONNX: https://huggingface.co/hvsr-robotics/tts-pl-matcha-v2
- Polski Piper VITS ONNX: https://huggingface.co/hvsr-robotics/tts-pl-piper-v2
- ONNX Runtime: https://onnxruntime.ai/
- Sherpa-ONNX: https://github.com/k2-fsa/sherpa-onnx
- Dokumentacja polskich modeli Sherpa-ONNX: https://k2-fsa.github.io/sherpa/onnx/tts/all/Polish/
- Piper: https://github.com/rhasspy/piper
- eSpeak NG: https://github.com/espeak-ng/espeak-ng
- Android AudioTrack: https://developer.android.com/reference/android/media/AudioTrack
- Android Foreground Services: https://developer.android.com/develop/background-work/services/foreground-services

## Ważne

To zadanie opisuje prace do wykonania; nie stanowi potwierdzenia, że implementacja, testy lub audyt licencji zostały już przeprowadzone. Każdy etap ma kończyć się sprawdzalnym wynikiem. Wdrożenie modelu do dystrybucji jest zablokowane do czasu pozytywnej weryfikacji licencji.
