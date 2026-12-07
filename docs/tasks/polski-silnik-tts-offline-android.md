<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Zadanie: Polski silnik syntezy mowy offline dla Androida

> Status: **Do wykonania**  
> Typ: praca techniczna / nowy moduł  
> Platforma: Android  
> Tryb: całkowicie offline  
> Docelowa postać: samodzielna biblioteka Android `.aar` oraz aplikacja demonstracyjna

## Cel

Dodać do aplikacji Android niezależny, całkowicie lokalny polski silnik syntezy mowy (TTS), umożliwiający odczytywanie tekstu i dokumentów bez połączenia z Internetem. Najpierw przeprowadzić weryfikację techniczną i licencyjną, następnie zaimplementować moduł jako samodzielną bibliotekę Android `.aar`.

## Założenia i decyzje architektoniczne

- Praca **wyłącznie offline**: brak usług chmurowych, wysyłania tekstu i telemetrii modułu; brak zależności od sieci podczas syntezy.
- Android, Kotlin oraz natywna warstwa inferencji/JNI, jeżeli wymaga jej wybrana biblioteka.
- Kandydaci do porównania: **Piper VITS**, **RHVoice** oraz **Sherpa-ONNX 2.x** jako możliwy runtime. Nie przypinać automatycznie linii 1.x ani nie zakładać, że licencja repozytorium obejmuje wszystkie składniki binarne. Zweryfikować konkretny AAR, pliki modelu, fonetyzator, ABI i minimalne API.
- Proponowany pierwszy kandydat do prototypu: model Piper VITS zgodny z aktualną wersją Sherpa-ONNX, początkowo polski głos Gosia. Jest to kandydat do testów, a nie docelowe ograniczenie architektury do jednego modelu lub rodziny.
- Głosy do porównania: Gosia, Darkman, Justyna WG Głos oraz polskie głosy RHVoice, po potwierdzeniu dostępności, formatu i warunków licencyjnych każdego głosu. Żaden silnik ani głos nie jest zatwierdzony do redystrybucji przed audytem. Porównać jakość, API 26, ABI, opóźnienie, RAM, rozmiar i działanie offline.
- Dodatkowy kandydat ekspresyjny z audytu #245: Matcha-TTS-PL ONNX (`hvsr-robotics/tts-pl-matcha-v2`); zweryfikować faktyczne wejścia i tokeny stylu. Kandydat lżejszy: Piper VITS ONNX (`hvsr-robotics/tts-pl-piper-v2`); RHVoice przez Android TTS API jako alternatywa. ONNX Runtime lub Sherpa-ONNX wybrać na podstawie zgodności grafu, operatorów, ABI i API 26. Nie zakładać zgodności ani prawa do użycia wag bez weryfikacji; prototyp kontraktu i testy bez wag nie muszą czekać na licencje modeli.
- UI nie może zależeć bezpośrednio od klas Sherpa-ONNX. Całość ma korzystać z własnego kontraktu `TtsEngine`.
- Porównać model bazowy w pakiecie z importem dodatkowych pakietów modeli offline.
- Użytkownik musi móc wybierać, instalować, przełączać i usuwać zgodne modele/głosy TTS niezależnie od wersji aplikacji. Nie wiązać katalogu modeli z jednym silnikiem wykonawczym.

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
- Rozwijanie wyłącznie jawnych, jednoznacznych skrótów ogólnych i specjalistycznych.
- Konfigurowalne słowniki wymowy: polski ogólny, medyczny, łaciński i farmakologiczny.
- Nie budować pełnego analizatora polskiej gramatyki; niejednoznaczne liczby i przypadki pozostawiać w zapisie źródłowym.
- Obsługa tekstów wielojęzycznych i fragmentów łacińskich bez bezwarunkowego spolszczania.
- Testy homografów, odmiany liczebników i niejednoznaczności kontekstowej.
- Nie zmieniać merytorycznej treści dokumentu.
- Generować plan prozodii: granice fraz, pauzy, zmienne tempo, zakres wysokości głosu, styl neutralny/spokojny/wyraźny oraz ostrożne wskazówki akcentowania.
- Zwolnić przy dawkach, jednostkach, liczbach medycznych, ostrzeżeniach i instrukcjach; neutralne, długie fragmenty przyspieszać nieznacznie.
- Chronić przecinki dziesiętne, godziny, skróty i mapowanie UTF-16.
- Pytania zamknięte i otwarte rozróżniać zachowawczo; nie nadawać automatycznie rosnącej intonacji każdemu pytaniu.
- Nie udawać emocji, których checkpoint nie obsługuje. Pełna ekspresja emocjonalna wymaga odpowiednio wytrenowanego modelu.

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
- Obsługa wielu rodzin modeli i formatów przez adaptery; nie zakładać, że każdy model jest modelem Piper ani że każdy działa w Sherpa-ONNX.
- Katalog musi przechowywać informację o wymaganym runtime, fonetyzatorze, pakietach językowych i zależnościach modelu.
- Modele użytkownika przechowywać poza zasobami APK, tak aby aktualizacja aplikacji ich nie usuwała.
- Pobieranie lub import musi być wznawialny, a model nie może stać się aktywny przed pozytywną kontrolą integralności i zgodności.
- Udostępnić odsłuch próbki, wybór głosu domyślnego, tempa oraz — jeżeli model wspiera — pozostałych parametrów głosu.
- Umożliwić przypisanie odrębnego głosu do czytnika dokumentów i komunikatów asystenta.

### 9. Testy, bezpieczeństwo i wydajność

- Testy jednostkowe normalizacji, słowników i segmentacji.
- Testy instrumentacyjne silnika, `AudioTrack`, cyklu życia i usługi w tle.
- Testy długich dokumentów, anulowania, błędnych modeli, braku pamięci i przerwań audio.
- Testy na urządzeniach o różnych zasobach; raport RAM, CPU, temperatury i real-time factor.
- Weryfikacja wycieków pamięci natywnej i braku blokowania głównego wątku.
- Nie logować treści dokumentów, danych medycznych ani tekstów wejściowych.
- Test sieciowy potwierdzający brak ruchu sieciowego inicjowanego przez moduł TTS.
- Przygotować wspólny korpus polskich próbek porównawczych, w tym tekst ogólny, liczby, daty, nazwy własne, skróty i terminologię medyczną.
- Porównywać modele na tym samym urządzeniu, tym samym tekście i tych samych warunkach; raportować jakość odsłuchową, opóźnienie, real-time factor, RAM i stabilność.
- Nie deklarować przewagi ani równoważności z innym syntezatorem bez udokumentowanego porównania.

## Proponowany układ modułu

```text
polish-tts/
├── core/          # TtsEngine, konfiguracja, stany, błędy
├── engine/        # adaptery runtime, loader modelu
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
- [ ] Katalog obsługuje co najmniej dwa zgodne modele/głosy TTS, które można przełączać bez przebudowy APK.
- [ ] Zmiana modelu nie wymaga zmian w czytniku dokumentów, odtwarzaczu ani eksporterze audio.
- [ ] CI, testy instrumentacyjne i regresyjne przechodzą; APK/AAR są zbudowane i sprawdzone.
- [ ] Dokumentacja opisuje budowę, dodawanie modeli, ograniczenia, pomiary i licencje.

## Kolejność realizacji / bramki

1. Inwentaryzacja projektu i audyt licencji.
2. Minimalny prototyp offline na urządzeniu dla pierwszego kandydata modelowego.
3. Decyzja o runtime, modelach i sposobie dystrybucji.
4. Biblioteka AAR i aplikacja demonstracyjna z kontraktem niezależnym od runtime.
5. Polski normalizator i słowniki wymowy.
6. Katalog wielomodelowy, instalacja, walidacja i przełączanie głosów.
7. Odtwarzacz, usługa w tle i trwałe wznawianie.
8. Integracja źródeł dokumentów.
9. Testy wydajności, bezpieczeństwa, regresji i dokumentacja.

## Źródła do weryfikacji

- Kandydat Matcha-TTS-PL: https://huggingface.co/hvsr-robotics/tts-pl-matcha-v2
- Kandydat Piper VITS: https://huggingface.co/hvsr-robotics/tts-pl-piper-v2
- ONNX Runtime: https://onnxruntime.ai/

- Audyt i plan porównania silników: ../audits/polish-tts-engine-benchmark.md
- Piper (utrzymywany upstream): https://github.com/OHF-Voice/piper1-gpl
- RHVoice: https://github.com/RHVoice/RHVoice
- Android Piper app (projekt referencyjny, nie zależność aplikacji): https://github.com/piper-tts-apps/piper-app-android

- Sherpa-ONNX: https://github.com/k2-fsa/sherpa-onnx
- Dokumentacja polskich modeli Sherpa-ONNX: https://k2-fsa.github.io/sherpa/onnx/tts/all/Polish/
- Piper: https://github.com/rhasspy/piper
- eSpeak NG: https://github.com/espeak-ng/espeak-ng
- Android AudioTrack: https://developer.android.com/reference/android/media/AudioTrack
- Android Foreground Services: https://developer.android.com/develop/background-work/services/foreground-services

## Aktualizacja audytu licencji i runtime — 2026-11-30

Ta aktualizacja rozdziela licencje silnika, fonetyzatora, modelu i danych głosowych. Żadna z nich nie może być wyprowadzana z licencji pozostałych składników.

### Sherpa-ONNX

- Repozytorium Sherpa-ONNX deklaruje Apache-2.0 i obsługuje Androida, w tym ABI ARM64 oraz x86_64.
- Zgłoszenie upstream `k2-fsa/sherpa-onnx#3731` opisuje usunięcie zależności `espeak-ng` i `piper-phonemize` w linii 2.0, ponieważ GPL-licencjonowany eSpeak NG wprowadzał ograniczenia niezgodne z celem utrzymania czystej dystrybucji Apache-2.0.
- Dla modeli Piper w linii 2.x upstream wskazuje dwa warianty: dostarczenie leksykonu albo zewnętrznej fonemizacji i przekazanie tokenów do runtime. Dla języka polskiego trzeba sprawdzić zgodność fonemów z konkretnym modelem; sama kompilacja biblioteki nie potwierdza poprawności wymowy.
- Nie uznawać całej linii 2.x za zweryfikowaną na podstawie samej deklaracji repozytorium. Przed wyborem przypiąć konkretną wersję AAR, pobrać jej SBOM/listę zależności, sprawdzić zawartość każdego `.so` i zachować sumy SHA-256. Dla artefaktów 1.x osobno sprawdzić obecność eSpeak NG i piper-phonemize.

### Piper i głos polski

- Aktualny projekt silnika Piper w repozytorium `OHF-Voice/piper1-gpl` deklaruje GPL-3.0-or-later. Nie utożsamiać tej licencji z licencją starszego repozytorium głosów ani z licencją poszczególnych wag.
- Repozytorium głosów `rhasspy/piper-voices` deklaruje MIT, a karta `pl_PL-gosia-medium` wskazuje zbiór treningowy Nabu Casa Voice Datasets na CC0. Są to osobne informacje: przed redystrybucją trzeba przypiąć konkretny commit, zachować kartę modelu, ustalić prawa do wag i sprawdzić zależności od modelu bazowego.
- Kandydat Gosia ma format ONNX, jednego mówcę i częstotliwość próbkowania 22 050 Hz. Te parametry nie stanowią jeszcze potwierdzenia jakości ani wydajności na urządzeniu.

### Bramka decyzyjna

1. Preferować wariant Sherpa-ONNX 2.x bez wbudowanego GPL-licencjonowanego fonetyzatora, jeżeli uda się zapewnić i przetestować polski potok fonemizacji lub legalny leksykon.
2. Nie dołączać eSpeak NG, piper-phonemize ani silnika Piper GPL do dystrybucji, dopóki nie zostanie przeprowadzona odrębna analiza obowiązków licencyjnych i zatwierdzony sposób udostępniania źródeł.
3. Nie pobierać ani nie pakować wag w tym etapie. Najpierw zatwierdzić konkretny model, wersję, licencję wag, licencję danych głosowych, pochodzenie i sposób redystrybucji.
4. Po wyborze modelu wykonać test fonemizacji polskiej, próbki jakościowe oraz pomiary RAM, czasu pierwszego dźwięku i real-time factor na fizycznym urządzeniu referencyjnym.
5. Jeżeli nie ma urządzenia referencyjnego lub rozstrzygnięcia licencyjnego, zatrzymać wyłącznie dystrybucję i testy wydajnościowe; można nadal rozwijać kontrakt `TtsEngine`, normalizator i testy jednostkowe bez wag.

Źródła pierwotne:
- Sherpa-ONNX: https://github.com/k2-fsa/sherpa-onnx
- Zmiana usuwająca zależności GPL: https://github.com/k2-fsa/sherpa-onnx/issues/3731
- Piper GPL-3.0-or-later: https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/LICENSING.md
- Repozytorium głosów: https://huggingface.co/rhasspy/piper-voices
- Karta modelu Gosia: https://huggingface.co/rhasspy/piper-voices/tree/main/pl/pl_PL/gosia/medium
- Wariant Sherpa-ONNX Gosia: https://k2-fsa.github.io/sherpa/onnx/tts/all/Polish/vits-piper-pl_PL-gosia-medium.html

## Ważne

To zadanie opisuje prace do wykonania; nie stanowi potwierdzenia, że implementacja, testy lub audyt licencji zostały już przeprowadzone. Każdy etap ma kończyć się sprawdzalnym wynikiem. Wdrożenie modelu do dystrybucji jest zablokowane do czasu pozytywnej weryfikacji licencji.
