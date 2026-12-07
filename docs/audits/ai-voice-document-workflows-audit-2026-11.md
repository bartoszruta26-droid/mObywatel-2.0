<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Audyt: asystent AI, obsługa głosowa, polski TTS oraz formularze ICF i WHODAS 2.0

- **Data:** 29 listopada 2026 r.
- **Gałąź bazowa:** `main`
- **Commit bazowy:** `4d6a0e04a01ed5f86e20046c695bfeadd5ba7eea`
- **Zakres:** statyczny przegląd drzewa repozytorium, konfiguracji Android, manifestu, modułu dokumentów, OCR, historii zdarzeń, dokumentacji medycznej i istniejącego zadania TTS.
- **Ograniczenie:** audyt nie obejmował kompilacji, testów na urządzeniu, pomiarów jakości głosu ani zewnętrznej analizy licencji modeli. Brak odnalezionego pliku lub symbolu oznacza brak potwierdzenia implementacji w przeglądanym kodzie, a nie dowód, że podobna funkcja nie istnieje w systemie urządzenia.

## 1. Wnioski wykonawcze

Repozytorium ma przydatne fundamenty do rozwoju czterech obszarów:
1. asystent LLM do rozmowy i pracy z dokumentami;
2. wyszukiwanie i sterowanie głosem oraz dyktowanie;
3. wysokiej jakości polski TTS z czytnikiem dokumentów i eksportem audio;
4. formularze WHO ICF i WHODAS 2.0 wspierane przez AI.

Najbardziej dojrzałą podstawą jest obecnie przetwarzanie dokumentów: import, podgląd, OCR, ekstrakcja tekstu z DOCX/ODT i przetwarzanie PDF. Istnieją również historia zdarzeń, dokumentacja medyczna i model wielojęzycznego zaświadczenia medycznego. Dla polskiego TTS istnieje szczegółowy plan zadania, ale nie odnaleziono implementacji silnika. W przeglądanym drzewie nie odnaleziono implementacji ASR, komend głosowych, LLM ani formularzy ICF/WHODAS 2.0.

**Rekomendacja:** nie rozpoczynać od włączenia zewnętrznego LLM ani od dużej zmiany nawigacji. Najpierw zbudować niezależne kontrakty usług i wspólną warstwę dokumentów, następnie wdrożyć offline TTS i podstawowe dyktowanie, a dopiero później połączyć rozpoznawanie intencji z narzędziami aplikacji i formularzami medycznymi.

## 2. Ustalenia dotyczące istniejącego projektu

### 2.1. Konfiguracja Android

- Aplikacja Android znajduje się w `obywatel-android`.
- Kotlin, Jetpack Compose i korutyny Kotlin.
- Android Gradle Plugin: 9.1.1.
- Kotlin Compose plugin: 2.2.10.
- `compileSdk = 37`, `minSdk = 26`, `targetSdk = 35`.
- Moduły Gradle: `:app`, `:pades-validator`, `:pades-android`, `:ppocr-sdk`.
- Główna aplikacja ma już zależności ML Kit Text Recognition, Barcode Scanning i on-device Translation.
- Manifest zawiera uprawnienie INTERNET. W przeglądanym manifeście nie znaleziono `RECORD_AUDIO` ani usługi odtwarzania mediów w tle.

### 2.2. Dokumenty i OCR — istniejący fundament

Potwierdzone pliki i komponenty:
- `ui/documents/DocumentsScreen.kt` — ekran importowanych dokumentów i podglądu.
- `ui/documents/DocxTextExtractor.kt` — bezpieczna ekstrakcja tekstu DOCX, z limitami rozmiaru i długości.
- `ui/documents/OdtTextExtractor.kt` — ekstrakcja tekstu ODT.
- `documentprocessing/DocumentProcessingContracts.kt` — kontrakty niezależne od Android/Compose, OCR, ekstrakcja pól, walidacja i tłumaczenie.
- `documentprocessing/DocumentProcessingEngine.kt`, `ImportedPdfDocumentProcessor.kt`, `PdfNativeLayerExtractor.kt`, `PaddleOcrTextRecognizerEngine.kt`, `MlKitDocumentProcessingAdapters.kt` — istniejący potok przetwarzania dokumentów.
- `EditableDocumentModel.kt` i `EditableDocxExporter.kt` — model edytowalnego dokumentu i eksport DOCX.
- W historii zmian znajdują się ostatnie prace nad potokiem PDF→DOCX, geometrią OCR, pochodzeniem danych OCR i historią operacji edytora PDF.

**Wniosek:** ekstrakcja tekstu powinna zostać udostępniona przez wspólny interfejs czytnika. TTS nie powinien implementować własnych parserów PDF/DOCX ani dublować OCR.

### 2.3. Historia zdarzeń i ochrona danych

`ActivityHistory.kt` zawiera lokalny rejestr historii i diagnostyki. Komentarz implementacji wskazuje, że dziennik diagnostyczny przechowuje metadane operacji, a nie treść dokumentów, ścieżki plików ani dane użytkownika. Magazyn historii używa Android Keystore i szyfrowanego pliku.

**Wniosek:** przyszłe moduły powinny rejestrować zdarzenia typu: rozpoczęcie/zakończenie dyktowania, otwarcie czytnika, eksport audio, utworzenie projektu dokumentu i zatwierdzenie formularza. Nie wolno zapisywać w historii treści nagrań, dyktowanych tekstów ani danych pacjenta.

### 2.4. Dokumentacja medyczna i tłumaczenia

Potwierdzono:
- `MedicalHistoryRecords.kt` — lokalne rekordy dokumentacji zdrowotnej.
- `FamilyHealthRecords.kt` — dane zdrowotne rodziny.
- `InternationalMedicalCertificate.kt` i `InternationalMedicalCertificateEditorScreen.kt` — model i edytor wielojęzycznego zaświadczenia medycznego.
- `MlKitMedicalTranslationProvider.kt` — tłumaczenie tekstu na urządzeniu za pomocą ML Kit, z pobieraniem modeli językowych, jeśli ich brakuje.
- Model zaświadczenia rozdziela tekst źródłowy od tłumaczeń i oznacza status tłumaczenia.

**Wniosek:** można wykorzystać wzorzec oddzielania treści źródłowej, tłumaczenia maszynowego i zatwierdzenia przez człowieka. Nie należy jednak traktować tłumaczenia ML Kit jako zatwierdzonego przekładu oficjalnego kwestionariusza WHO.

## 3. Audyt czterech obszarów

### A. Asystent LLM do rozmów i dokumentów

**Stan:** brak potwierdzonej implementacji LLM, czatu asystenta lub lokalnego katalogu narzędzi wywoływanych przez model.

**Co można wykorzystać:**
- istniejące modele dokumentów i ekstrakcji pól;
- `DocumentProcessingContracts` jako wzorzec niezależnych od dostawcy kontraktów;
- `ImportedDocumentStore` i ekstraktory tekstu;
- historię zdarzeń jako rejestr metadanych.

**Zalecana architektura:**
- `AssistantConversation` — kontekst i historia rozmowy, z odrębną polityką retencji;
- `LlmProvider` — adapter dostawcy, bez zależności UI od konkretnego modelu;
- `AssistantTool` — jawna lista dozwolonych działań aplikacji;
- `DocumentContextProvider` — przekazywanie wyłącznie dokumentów wybranych przez użytkownika;
- `StructuredDocumentDraft` — wynik AI w postaci pól i propozycji zmian;
- `ApprovalGate` — potwierdzenie przez użytkownika przed zapisem, eksportem, udostępnieniem lub innym skutkiem zewnętrznym.

LLM nie może otrzymać ogólnego dostępu do plików, historii, sieci i wszystkich funkcji aplikacji. Dostęp powinien być nadawany przez jawne, ograniczone narzędzia. Warto rozpocząć od trybu lokalnego i trybu zewnętrznego jako opcjonalnych dostawców, z wyraźnym wskazaniem, czy tekst opuszcza urządzenie.

### B. Wyszukiwanie głosowe, komendy i dyktowanie

**Stan:** w przeglądanym drzewie nie znaleziono kodu `SpeechRecognizer`, `RecognizerIntent`, `RECORD_AUDIO`, usługi ASR ani rejestru komend głosowych.

**Zalecane elementy:**
- `SpeechInputEngine` — kontrakt ASR;
- `SpeechRecognitionResult` — tekst, język, pewność i status;
- `VoiceCommandParser` — zamiana wypowiedzi na intencję;
- `AppCommandRegistry` — jawny katalog dozwolonych poleceń i argumentów;
- `VoiceSearchProvider` — wyszukiwanie dokumentów, ekranów i funkcji;
- `DictationController` — dyktowanie do aktywnego pola, z edycją i potwierdzeniem.

Komendy należy rozdzielić od dyktowanej treści. Wypowiedź „wpisz: otwórz dokumenty” nie może zostać przypadkowo wykonana jako polecenie, jeśli użytkownik dyktuje tekst do formularza. Operacje o skutkach prawnych, finansowych, medycznych lub powodujące wysłanie danych muszą wymagać potwierdzenia.

Wybór silnika ASR pozostaje do porównania pod kątem polskiego, pracy offline, obsługi szumów, licencji, ABI i zużycia pamięci. Nie zakładać, że systemowy rozpoznawacz Androida gwarantuje pełną pracę offline.

### C. Polski TTS, czytnik dokumentów i eksport WAV/MP3/AAC/FLAC

**Stan:** istnieje dokument `docs/tasks/polski-silnik-tts-offline-android.md`, opisujący szczegółowy plan offline TTS. W kodzie aplikacji nie znaleziono jeszcze potwierdzonego silnika TTS ani eksportera plików audio.

Plan TTS wskazuje Sherpa-ONNX jako proponowany runtime i modele Piper/VITS do weryfikacji. Wskazuje też konieczność oddzielnego audytu licencji kodu, modeli, danych głosowych i fonetyzatora. Jest to prawidłowa bramka przed dołączeniem głosu do dystrybucji.

**Uzupełnienia wymagane dla pełnego zakresu:**
- adapter tekstowy dla TXT, PDF, DOCX, ODT, HTML i tekstu OCR;
- normalizacja polszczyzny, skrótów, dat, liczb, jednostek, nazw leków i terminologii medycznej;
- strumieniowe odtwarzanie fragmentów;
- odtwarzanie w tle, pauza, wznowienie, zakładki i audio focus;
- eksport WAV jako bazowego PCM;
- enkodery MP3, AAC i FLAC jako oddzielne komponenty, z audytem licencji;
- eksport porcjowany i kontrola pamięci dla długich dokumentów;
- metadane nagrania bez ujawniania treści dokumentu.

**Ważne:** nie deklarować jakości porównywalnej z głosem ChatGPT bez odsłuchu porównawczego przez polskich użytkowników i pomiarów. Wymagane są testy prozodii, akcentu, odmiany liczebników, nazw własnych i słownictwa medycznego. WAV/FLAC nie poprawiają jakości syntezy — jedynie zachowują sygnał lub kompresują go bezstratnie.

### D. WHO ICF i WHODAS 2.0

**Stan:** w przeglądanym drzewie nie znaleziono dedykowanych formularzy, katalogu kodów ICF ani implementacji kwestionariusza i punktacji WHODAS 2.0. Istnieją ogólne elementy dokumentacji medycznej, tłumaczeń, PDF i edytora dokumentów, które mogą być wykorzystane jako infrastruktura.

**Zalecany model domenowy ICF:**
- wersjonowany katalog kategorii i kodów;
- rozróżnienie komponentów b/s/d/e;
- kwalifikatory i reguły ich stosowania;
- opis źródła oceny i osoby oceniającej;
- zapis obserwacji, samooceny i danych z wywiadu jako odrębnych źródeł;
- dwujęzyczne etykiety i formularze, bez nadpisywania oryginalnego brzmienia.

**Zalecany model WHODAS 2.0:**
- konkretna, jawnie wybrana wersja kwestionariusza;
- oryginalne pytania, odpowiedzi i okres odniesienia;
- wersjonowane reguły punktacji;
- osobne implementacje algorytmów punktacji, jeśli wersja przewiduje różne metody;
- walidacja kompletności odpowiedzi i jawne oznaczanie braków;
- raport wyników z opisem użytej wersji i metody.

AI może prowadzić wywiad, wyjaśniać przebieg wypełniania, proponować przypisanie kategorii ICF i przygotować podsumowanie. Nie może samodzielnie wymyślać odpowiedzi, zmieniać odpowiedzi pacjenta, przypisywać kwalifikatorów bez podstawy ani ukrywać niepewności. Ostateczne wyniki muszą być możliwe do odtworzenia z zapisanych odpowiedzi i wersji reguł.

**Warunek wdrożenia:** przed implementacją formularzy trzeba otrzymać od właściciela projektu konkretne pliki i wskazanie wersji, języków, wariantów kwestionariusza oraz oczekiwanego układu wydruku. Należy osobno sprawdzić prawa do reprodukcji i tłumaczenia materiałów WHO.

## 4. Proponowane zadania implementacyjne

| ID | Zadanie | Zależności | Kryterium ukończenia |
|---|---|---|---|
| AI-01 | Kontrakty asystenta, dostawcy LLM i narzędzi aplikacji | brak | Testy kontraktów, brak zależności UI od dostawcy |
| AI-02 | Prototyp rozmowy i kontekstu dokumentu | AI-01, ekstraktory | Użytkownik wybiera dokument, asystent analizuje tylko ten dokument |
| VOICE-01 | Kontrakt ASR i dyktowanie polskie | brak | Dyktowanie do pola z możliwością korekty |
| VOICE-02 | Rejestr komend i wyszukiwanie głosowe | VOICE-01 | Komendy mapują się wyłącznie na jawne akcje |
| TTS-01 | Weryfikacja licencji i prototyp polskiego głosu offline | istniejący plan TTS | Audio wygenerowane na urządzeniu bez sieci |
| TTS-02 | Czytnik dokumentów z kolejką i odtwarzaniem w tle | TTS-01, ekstraktory | PDF/DOCX/ODT/TXT odczytywane porcjami |
| TTS-03 | Eksport WAV, MP3, AAC i FLAC | TTS-01 | Testy kodeków, metadanych i dużych plików |
| ICF-01 | Import i walidacja oficjalnego słownika ICF | pliki źródłowe użytkownika | Wersjonowany katalog z testami kodów |
| ICF-02 | Formularze ICF PL i dwujęzyczne | ICF-01 | Wydruk i eksport zachowują źródłowe etykiety |
| WHODAS-01 | Model konkretnej wersji WHODAS 2.0 | pliki źródłowe użytkownika | Pytania i odpowiedzi zgodne z wersją źródłową |
| WHODAS-02 | Punktacja i raportowanie | WHODAS-01 | Wynik reprodukowalny, testy przypadków brzegowych |
| AI-03 | Asysta AI przy ICF/WHODAS | AI-01, ICF/WHODAS | AI proponuje, człowiek zatwierdza; ślad pochodzenia każdej propozycji |

## 5. Zasady bezpieczeństwa i jakości

1. **Prywatność domyślna:** dokumenty i dane medyczne pozostają na urządzeniu, o ile użytkownik nie wybierze świadomie zewnętrznego przetwarzania.
2. **Minimalizacja danych:** do modelu trafia wyłącznie niezbędny fragment dokumentu.
3. **Brak automatycznego skutku prawnego:** AI przygotowuje projekt; użytkownik zatwierdza treść, podpis, eksport i wysyłkę.
4. **Pochodzenie danych:** rozróżniać tekst wpisany, podyktowany, odczytany przez OCR, zaproponowany przez AI i zatwierdzony przez człowieka.
5. **Ochrona historii:** rejestrować metadane czynności, bez treści dokumentów, nagrań, transkrypcji i danych pacjentów.
6. **Wersjonowanie formularzy:** każda ankieta, tłumaczenie i reguła punktacji musi mieć identyfikator wersji i źródło.
7. **Testy urządzeniowe:** nie uznawać testów CI za dowód działania ASR/TTS na fizycznym telefonie.
8. **Licencje:** osobna kontrola bibliotek, modeli, głosów, kodeków i tekstów kwestionariuszy przed redystrybucją.

## 6. Zalecana kolejność

1. Zatwierdzić kontrakty wspólne: źródło tekstu, pochodzenie, zgoda, narzędzie asystenta i wynik przetwarzania.
2. Zrealizować prototyp polskiego TTS offline na urządzeniu — istniejący plan TTS jest punktem wyjścia.
3. Zbudować czytnik dokumentów, wykorzystując ekstraktory i OCR, które już istnieją.
4. Dodać dyktowanie i rejestr komend głosowych.
5. Zintegrować LLM z ograniczonymi narzędziami aplikacji.
6. Po otrzymaniu plików źródłowych wdrożyć ICF i WHODAS 2.0.
7. Na końcu połączyć asystenta AI z formularzami, zachowując zatwierdzanie przez człowieka.

## 7. Otwarte decyzje projektowe

- Czy asystent LLM ma działać wyłącznie offline, czy ma oferować także opcjonalny model zewnętrzny?
- Czy ASR ma być całkowicie offline, czy może korzystać z systemowego dostawcy po wyraźnej zgodzie?
- Czy TTS ma dostarczać jeden głos bazowy w APK, czy wszystkie głosy mają być importowane jako osobne pakiety?
- Które wersje i warianty ICF oraz WHODAS 2.0 będą używane? Oczekiwanie na pliki źródłowe użytkownika.
- Czy formularze mają obsługiwać samoocenę, wywiad z pacjentem, ocenę klinicysty, czy wszystkie te tryby jako osobne ścieżki?

## 8. Konkluzja

Największą dźwignią jest wspólny potok dokumentów i treści: ekstrakcja → normalizacja → analiza/rozpoznawanie → edycja → zatwierdzenie → eksport lub synteza mowy. Dzięki temu OCR, LLM, ASR, TTS, ICF i WHODAS nie będą tworzyć niezależnych, dublujących się mechanizmów.

Ten dokument jest audytem statycznym i planem prac. Nie oznacza, że wymienione funkcje zostały już zaimplementowane ani że przeprowadzono testy na urządzeniu.


## 9. Wymienny katalog modeli LLM i TTS — wymaganie nadrzędne

Użytkownik musi mieć możliwość wyboru modeli AI niezależnie dla asystenta LLM, rozpoznawania mowy ASR i syntezy mowy TTS. Nie wolno projektować aplikacji jako rozwiązania przywiązanego do jednego modelu, jednego formatu wag ani jednego dostawcy.

### 9.1. LLM — wiele modeli, priorytet Qwen

- Wprowadzić katalog modeli z wyszukiwaniem, filtrowaniem, opisem, językami, rozmiarem, wymaganiami RAM/VRAM, formatem, licencją i obsługiwanymi funkcjami.
- Qwen ma być priorytetową rodziną modeli do oceny i integracji, ale katalog powinien dopuszczać również inne otwarte rodziny modeli.
- Rozdzielić adaptery wykonawcze od interfejsu asystenta: model można zmienić bez przebudowy UI, logiki dokumentów i rejestru narzędzi.
- Obsłużyć modele lokalne/offline jako preferowany tryb prywatności oraz opcjonalne zewnętrzne punkty końcowe, jeżeli użytkownik sam je skonfiguruje.
- Uwzględnić różne formaty i środowiska wykonawcze, np. GGUF/llama.cpp oraz ONNX Runtime, a wybór konkretnego backendu uzależnić od kompatybilności modelu, Android ABI, licencji i wydajności.
- Nie zakładać, że każdy model Qwen ma identyczne wymagania, format, licencję, możliwości narzędziowe ani jakość języka polskiego. Każdy wariant musi przejść osobną weryfikację.
- Umożliwić pobieranie, wstrzymywanie, wznawianie, weryfikację sum kontrolnych, aktualizowanie i usuwanie modeli. Model pobrany przez użytkownika nie może być usuwany podczas aktualizacji aplikacji.
- Umożliwić ustawienie modelu domyślnego, modelu dla konkretnego zadania oraz szybką zmianę modelu w ustawieniach asystenta.
- Pokazywać, czy model działa lokalnie, czy dane są wysyłane do zewnętrznej usługi.

### 9.2. TTS — wymienne silniki i modele głosowe

- Katalog TTS ma być niezależny od katalogu LLM i umożliwiać wybór silnika oraz głosu/modelu.
- Uwzględnić kilka rodzin modeli i silników, w pierwszej kolejności sprawdzając rozwiązania otwarte i możliwe do uruchomienia offline na Androidzie.
- Zachować istniejący plan weryfikacji Sherpa-ONNX oraz modeli Piper/VITS, ale nie zamykać architektury na te technologie. Inne modele można dodać przez adaptery.
- Rozróżniać silnik wykonawczy, model akustyczny/głos, fonetyzator i pakiet językowy. Ich wersje i kompatybilność muszą być jawne.
- Umożliwić odsłuch próbki przed pobraniem lub wyborem, wybór głosu, tempa i parametrów syntezy oraz ustawienie osobnych głosów dla czytnika i komunikatów asystenta.
- Dodać zarządzanie pakietami głosowymi: pobieranie, wstrzymywanie, wznawianie, weryfikacja integralności, aktualizacja, usuwanie i wskazanie zajętej pamięci.
- Wspierać wiele głosów polskich, a docelowo także inne języki. Nie deklarować jakości na podstawie samej nazwy modelu — wymagana jest porównywalna próbka testowa i odsłuch.
- Model TTS powinien dać się wymienić bez modyfikowania parserów dokumentów, czytnika, odtwarzacza i eksportera WAV/MP3/AAC/FLAC.

### 9.3. Wspólny katalog i menedżer modeli

Zaprojektować wspólną warstwę zarządzania zasobami modeli z odrębnymi profilami LLM, ASR i TTS:

- `AiModelCatalog` — metadane i źródła modeli;
- `ModelRuntimeProvider` — adapter środowiska wykonawczego;
- `ModelDownloadManager` — pobieranie z obsługą przerwania i wznowienia;
- `ModelIntegrityVerifier` — kontrola sum i rozmiaru;
- `ModelCompatibilityChecker` — kontrola ABI, RAM, pamięci masowej, wersji runtime i formatu;
- `ModelLicenseRegistry` — licencja kodu, wag, głosu, danych i ograniczenia redystrybucji;
- `ModelSelectionStore` — preferencje użytkownika i przypisanie modeli do zadań;
- `ModelBenchmarkSuite` — lokalne testy szybkości, pamięci, jakości polskiego i stabilności.

Metadane katalogu powinny być oddzielone od plików wag. Aplikacja nie może pobierać ani wykonywać modelu z niezweryfikowanego źródła bez ostrzeżenia i kontroli integralności. Wagi i pakiety modeli powinny być przechowywane poza katalogiem aktualizowanym wraz z APK, z możliwością zarządzania miejscem.

### 9.4. Kryteria odbioru

1. Użytkownik widzi katalog modeli LLM, TTS i ASR oraz może wybrać model niezależnie w każdej kategorii.
2. Qwen jest widoczną, priorytetowo obsługiwaną rodziną modeli LLM.
3. Można pobrać co najmniej dwa kompatybilne modele LLM i przełączać je bez utraty rozmów i konfiguracji narzędzi.
4. Można zainstalować i przełączać co najmniej dwa modele/głosy TTS bez przebudowy APK.
5. Pobieranie modeli można wznowić po utracie łączności; plik jest weryfikowany przed aktywacją.
6. Niekompatybilny model nie jest uruchamiany; użytkownik otrzymuje czytelny powód.
7. Widoczne są rozmiar, wymagania urządzenia, licencja, języki, źródło i tryb przetwarzania.
8. Usunięcie modelu nie usuwa dokumentów, historii rozmów ani ustawień innych modeli.
9. Testy obejmują działanie offline po pobraniu, ograniczoną pamięć i przerwanie procesu.
10. Wersje i licencje modeli są rejestrowane tak, aby można było odtworzyć konfigurację używaną do wygenerowania treści lub audio.

### 9.5. Rozszerzenie zadań

- **AI-04:** katalog modeli LLM, priorytet Qwen, adaptery runtime i interfejs wyboru.
- **AI-05:** menedżer pobierania, integralności, zgodności i licencji modeli.
- **TTS-04:** katalog głosów i modeli TTS oraz przełączanie modeli bez przebudowy APK.
- **ASR-02:** katalog wymiennych modeli rozpoznawania mowy, niezależny od LLM i TTS.
- **QA-AI-01:** zestaw porównawczy jakości polskiego dla LLM, ASR i TTS na reprezentatywnych tekstach i poleceniach, z oceną jakości, szybkości, pamięci i stabilności.

**Zasada końcowa:** model jest wymiennym zasobem użytkownika, a nie stałym elementem kodu aplikacji. Aplikacja dostarcza stabilne interfejsy, kontrolę bezpieczeństwa, menedżer modeli i narzędzia pracy; użytkownik wybiera model odpowiedni dla swojego urządzenia i zadania.


## 10. Polityka licencji i integracji modeli — wymaganie dla wszystkich modułów AI

Repozytorium aplikacji używa oznaczenia SPDX EUPL-1.2. Nie należy wymagać, aby każdy model, runtime, biblioteka, głos i zestaw wag miał identyczną licencję. Różne licencje mogą współistnieć, jeśli konkretna forma użycia i dystrybucji pozwala spełnić wszystkie obowiązki. Jednocześnie samo określenie „open source” nie rozstrzyga praw do wag, danych treningowych ani komercyjnej redystrybucji.

### 10.1. Analiza warstwowa

Dla LLM, ASR, TTS, modeli obrazowych i animacji należy osobno rejestrować licencje:
- kodu źródłowego i runtime;
- wag/checkpointów;
- tokenizerów, fonetyzatorów, głosów, adapterów i dodatków;
- danych lub korpusów, jeżeli ich warunki są udostępnione;
- bibliotek i narzędzi pomocniczych.

Należy sprawdzać dokładną wersję licencji, wyjątki, dodatkowe warunki, ograniczenia komercyjne, prawa patentowe, obowiązki oznaczeń i redystrybucji. Licencja repozytorium kodu nie jest automatycznie licencją wszystkich pobieranych modeli.

### 10.2. EUPL-1.2

EUPL-1.2 przewiduje klauzulę zgodności i określony wykaz licencji kompatybilnych, obejmujący m.in. GPL 2/3, AGPL 3, LGPL 2.1/3, MPL 2, EPL 1.0, CeCILL 2.0/2.1, OSL 2.1/3.0 i EUPL 1.1/1.2. W konkretnym przypadku trzeba sprawdzić warunki klauzuli, dokładną wersję licencji i obowiązki przy dystrybucji. Nie jest to uniwersalna zgoda na dowolne łączenie licencji ani dowód, że licencje wag modeli są kompatybilne.

### 10.3. Zasada doboru modelu

Nie odrzucać modelu tylko dlatego, że jego licencja różni się od EUPL-1.2. Najpierw ustalić, czy można:
1. dołączyć go do APK z zachowaniem wszystkich obowiązków;
2. dystrybuować go jako odrębny pakiet;
3. pozwolić użytkownikowi pobrać go z oficjalnego źródła, jeśli warunki nie pozwalają projektowi redystrybuować wag;
4. uruchamiać go jako odrębny proces lub usługę, jeśli taka architektura jest dopuszczalna;
5. używać alternatywnego checkpointu lub komponentu, jeżeli konkretny wariant nie spełnia wymagań.

Separacja procesu lub pobieranie przez użytkownika nie może być traktowane jako automatyczne obejście warunków licencji.

### 10.4. Statusy w katalogu

- **Można dołączyć** — zweryfikowano planowaną dystrybucję.
- **Można dołączyć warunkowo** — spełnić wskazane obowiązki.
- **Tylko pobranie przez użytkownika** — aplikacja nie redystrybuuje zasobu.
- **Odrębny komponent** — dopuszczalna jest określona, sprawdzona forma separacji.
- **Wymaga wyjaśnienia** — licencja lub prawa do wag/danych są niejasne.
- **Niedopuszczony dla tego zastosowania** — planowane użycie jest sprzeczne z warunkami.

### 10.5. Wymagane pola rejestru

Dla każdej wersji modelu zapisać: repozytorium, commit/tag, źródło wag, identyfikator checkpointu, SHA-256, licencję kodu, licencję wag i dodatków, formę dystrybucji, ograniczenia, obowiązki, status oceny i datę weryfikacji. Dodać skanowanie SPDX/SBOM, ale traktować je jako kontrolę techniczną, nie opinię prawną.

**Wniosek:** celem jest możliwie szeroki, wymienny katalog otwartych modeli, a nie sztuczne ograniczenie go do jednej licencji. Decyzja dotyczy konkretnego modelu, jego konkretnej wersji i konkretnego sposobu użycia.


## 11. Rozszerzona specyfikacja wdrożeniowa

Aby przejść od audytu do jednoznacznego planu implementacji, dodano osobny dokument architektoniczny:

- `docs/architecture/ai-platform-implementation-blueprint.md`

Specyfikacja rozwija audyt o:
- warstwową architekturę i proponowany podział pakietów;
- kontrakty LLM, ASR, TTS, czytnika dokumentów, narzędzi asystenta i katalogu modeli;
- stany cyklu życia modeli oraz bezpieczne pobieranie, weryfikację i atomową aktywację;
- profil urządzenia, kontrolę ABI, pamięci i kompatybilności runtime;
- ochronę przed prompt injection pochodzącym z dokumentów, OCR i danych zewnętrznych;
- szczegółowe przepływy użytkownika dla instalacji modeli, pracy z dokumentem, dyktowania i czytania;
- wersjonowanie ocen ICF i WHODAS 2.0 oraz wymogi odtwarzalności punktacji;
- klasyfikację danych, prywatność, testy jednostkowe, integracyjne i urządzeniowe;
- plan etapów, backlog z priorytetami P0–P3 oraz definicję ukończenia platformy.

Dokument jest specyfikacją projektową. Nie stanowi potwierdzenia implementacji ani nie zastępuje walidacji prawnej licencji i źródeł formularzy WHO. Kolejne prace powinny być prowadzone małymi PR-ami, zaczynając od kontraktów, katalogu modeli, kontroli integralności i testów regresji.

