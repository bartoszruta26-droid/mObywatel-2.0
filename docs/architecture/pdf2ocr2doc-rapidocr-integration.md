<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Analiza i plan usprawnienia pdf2ocr2doc z wykorzystaniem RapidOCR

> **Aktualizacja implementacyjna — 2026-11-28**
>
> Po przygotowaniu pierwotnej analizy znaleziono oficjalny projekt PaddleOCR Android PP-OCRv6:
> https://github.com/PaddlePaddle/PaddleOCR/tree/main/deploy/ppocr-android
> Dokumentacja opisuje osobny moduł SDK Android, ONNX Runtime 1.21.1, OpenCV 4.5.3, minSdk 26 oraz API zwracające tekst, pewność i czworokąty lokalizacji.
>
> W gałęzi `research/pdf2ocr2doc-rapidocr-spike` (PR #200) rozpoczęto integrację tego SDK z aplikacją:
> - moduł `:ppocr-sdk` z kodem źródłowym na licencji Apache-2.0;
> - obsługa lokalnych plików modelu ONNX i konfiguracji rozpoznawania;
> - instalator PP-OCRv6 small z weryfikacją SHA-256 modeli wskazanych w rejestrze RapidOCR v3.10.0;
> - adapter do kontraktów aplikacji i mechanizm jakościowego powrotu do ML Kit;
> - panel pozwala jawnie pobrać model i włączyć silnik rozszerzony.
>
> Jest to implementacja weryfikacyjna, nie zatwierdzona jeszcze wersja produkcyjna. CI kompilacji i testy urządzeniowe muszą potwierdzić zgodność modeli RapidOCR z Androidowym pipeline PaddleOCR, inicjalizację OpenCV/ONNX Runtime, jakość języka polskiego i zachowanie pamięci. Plik konfiguracji rozpoznawania jest pobierany z przypiętej rewizji modelu PaddlePaddle i walidowany strukturalnie; w odróżnieniu od wag ONNX nie ma w tym etapie osobnej przypiętej sumy SHA-256.
>
> **Walidacja CI — korekty:** w pierwszym przebiegu kompilacja aplikacji zatrzymała się na HTTP 429 z Maven Central; dodano zapasowy mirror Google-hosted Maven Central. Następny przebieg ujawnił błąd inferencji typu w teście jednostkowym adaptera fallback (samoodwołująca się właściwość `source`); poprawiono jawny typ i nazwę deskryptora. Należy ponownie uruchomić pełny zestaw na najnowszym SHA przed uznaniem kompilacji za zieloną.
>
> **Zakres nadal nieukończony:** model pośredni całego dokumentu, wykrywanie i odtwarzanie tabel, wyodrębnianie oryginalnych grafik PDF oraz generator DOCX z osadzonymi obrazami. Nie należy utożsamiać dodania lepszego OCR z ukończeniem konwertera PDF→DOCX.

---

Data analizy: 2026-11-28  
Repozytorium: `bartoszruta26-droid/mObywatel-2.0`  
Punkt odniesienia: `main` — `9748bd4173609bda70a4c3679aaed59f17dc6602`

## 1. Wniosek wykonawczy

RapidOCR jest wartościowym kandydatem na drugi, lokalny silnik OCR dla funkcji `pdf2ocr2doc`. Nie należy jednak bezrefleksyjnie dodawać do APK całego przykładowego projektu RapidOcrAndroidOnnxCompose ani zależności RapidDoc Java SDK.

Rekomendowana architektura:

1. pozostawić obecny ML Kit jako szybki silnik bazowy i mechanizm awaryjny;
2. dodać niezależny adapter RapidOCR oparty na ONNX Runtime Android, z modelami wielojęzycznymi PP-OCRv6;
3. ujednolicić wyniki obu silników w istniejących kontraktach `TextRecognizerEngine` / `OcrText`;
4. rozszerzyć pipeline o analizę układu strony, wykrywanie tabel i obiektów graficznych;
5. zbudować osobną warstwę eksportu DOCX, która zapisuje tekst jako edytowalny tekst, a obrazy jako osadzone zasoby, zamiast spłaszczać całą stronę do jednego obrazu.

Niniejszy etap jest analizą techniczną i decyzją architektoniczną. Nie dodaje jeszcze niezweryfikowanych bibliotek natywnych ani nie deklaruje gotowej integracji RapidOCR.

## 2. Stan istniejącego rozwiązania

Na `main` istnieją:

- `ImportedPdfDocumentProcessor`: renderuje strony przez Android `PdfRenderer`, przetwarza je sekwencyjnie i ogranicza bitmapę do 1800 px na dłuższym boku;
- `DocumentImageRecognition`: adapter ML Kit Text Recognition i Barcode Scanning;
- `MlKitTextRecognizerEngine` oraz `DocumentProcessingEngine`: wspólny przepływ OCR, kodów i ekstrakcji pól;
- `PdfOcrReviewPanel`: pokazuje tekst, ale nie daje jeszcze pełnego edytora układu strony;
- `DocxTextExtractor`: odczytuje tekst z istniejącego DOCX, ale nie generuje nowego DOCX.

W obecnym PDF pipeline bitmapa jest renderowana, rozpoznawana i zwalniana. Wynik przekazywany do interfejsu nie zawiera kompletnego modelu strony, który pozwalałby odtworzyć położenie akapitów, grafik i tabel w DOCX. Samo zwiększenie dokładności OCR nie rozwiąże zatem problemu konwersji.

## 3. Co daje RapidOCR

Dokumentacja RapidOCR opisuje potok detekcji tekstu, klasyfikacji orientacji i rozpoznawania. Wynik zawiera teksty, współrzędne czworokątów tekstowych, oceny pewności i czasy poszczególnych etapów.

Oficjalne źródła:

- Dokumentacja: https://rapidai.github.io/RapidOCRDocs/main/en/
- Lista modeli: https://rapidai.github.io/RapidOCRDocs/main/en/model_list/
- Użycie i format wyników: https://rapidai.github.io/RapidOCRDocs/main/en/install_usage/rapidocr/usage/
- Parametry: https://rapidai.github.io/RapidOCRDocs/main/en/install_usage/rapidocr/parameters/
- Projekty Android i Java wskazane przez RapidOCR: https://rapidai.github.io/RapidOCRDocs/main/en/related_projects/

### 3.1. Modele językowe — wymaganie języka polskiego

**Polski (pl) jest obsługiwany przez wielojęzyczne modele PP-OCRv6 tiny, small i medium.** Oficjalny rejestr RapidOCR 3.10.0 wymienia `pl` w zestawie języków modeli PP-OCRv6, a dokumentacja PaddleOCR przypisuje `pl` do rodziny PP-OCRv6. Wariant small używany w tym PR jest właściwym modelem bazowym dla polskich tekstów — nie należy zastępować go modelem oznaczonym wyłącznie jako English/Chinese ani używać konfiguracji słownika z innej rodziny modelu.

Źródła rozstrzygające wybór:
- RapidOCR — oficjalna lista modeli i języków PP-OCRv6: https://rapidai.github.io/RapidOCRDocs/main/en/model_list/
- RapidOCR — rejestr modeli: https://github.com/RapidAI/RapidOCR/blob/main/python/rapidocr/default_models.yaml
- PaddleOCR — lista języków i mapowanie pl na PP-OCRv6: https://github.com/PaddlePaddle/PaddleOCR/blob/main/docs/version3.x/pipeline_usage/OCR.en.md

**Samo zadeklarowane wsparcie pl nie jest jeszcze wynikiem jakościowym.** Przed oznaczeniem funkcji jako produkcyjnej należy wykonać benchmark polskich dokumentów. Zestaw musi zawierać wszystkie znaki: `ą ć ę ł ń ó ś ź ż` oraz ich wielkie odpowiedniki, polskie nazwy i odmianę, daty, kwoty, numery PESEL/NIP/REGON (jako tekst testowy, bez prawdziwych danych osobowych), tabele, formularze, drobny druk i skany o różnej jakości. Raport ma podawać co najmniej CER (Character Error Rate), WER (Word Error Rate), odsetek poprawnie rozpoznanych znaków diakrytycznych, czas strony i szczytowe zużycie pamięci.

Dla polskich dokumentów aplikacja ma zachować UTF-8/Unicode bez transliteracji. Wynik OCR nie może usuwać ani zastępować polskich znaków; błędne lub niepewne fragmenty mają być oznaczone do korekty, a nie automatycznie naprawiane przez słownik bez zachowania oryginalnego odczytu.

Zalecana kolejność prób:

- PP-OCRv6 tiny: wariant minimalizujący rozmiar i koszt pamięci;
- PP-OCRv6 small: domyślny kandydat do jakości i szybkości na telefonie;
- PP-OCRv6 medium: wariant opcjonalny do urządzeń o większych zasobach i trudniejszych dokumentów.

Wersję i trasę modelu należy przypiąć jawnie w konfiguracji. Nie wolno polegać na niejawnych wartościach domyślnych, które mogą zmienić się wraz z wersją biblioteki.

### 3.2. Ważne ograniczenie Androidowego przykładu

RapidOCR wskazuje projekty Android:

- https://github.com/RapidAI/RapidOcrAndroidOnnx
- https://github.com/RapidAI/RapidOcrAndroidOnnxCompose

Drugi projekt zawiera Kotlinowy silnik ONNX Runtime i OpenCV, ale jego README opisuje stos z 2022 r. (ONNX Runtime 1.13.1, OpenCV 4.6.0, modele PP-OCRv3). Przykładowe nazwy modeli detekcji i rozpoznawania wskazują wariant chiński. Nie należy kopiować tych zależności i modeli wprost do aplikacji produkcyjnej, ponieważ nie zapewniają one aktualnego wielojęzycznego OCR dla polskich dokumentów.

Można wykorzystać ten projekt jako materiał referencyjny do implementacji Android/Kotlin/ONNX, ale należy dobrać aktualne modele PP-OCRv6 i samodzielnie sprawdzić ich wejścia, wyjścia, normalizację obrazu, słowniki znaków oraz licencje.

## 4. RapidDoc — przydatny, ale nie jako bezpośrednia zależność APK

RapidDoc jest projektem powiązanym z RapidAI, który obejmuje więcej niż OCR:

- analizę układu dokumentu i kolejności czytania;
- rozpoznawanie tabel;
- rozpoznawanie wzorów matematycznych;
- ekstrakcję tekstu i grafik;
- eksport wyników do Markdown, JSON, HTML i Word.

RapidDoc Java SDK 0.1.1 używa wspólnego silnika Rust i deklaruje obsługę PDF oraz formatów Office. Dokumentacja platformowych pakietów natywnych wymienia jednak Windows, Linux i macOS, nie Android. Sam fakt, że SDK ma API Java i bytecode Java 8, nie dowodzi zgodności jego bibliotek JNI, PDFium, GEOS i ONNX Runtime z Androidem.

Źródła:

- https://github.com/RapidAI/RapidDoc
- https://github.com/RapidAI/RapidDoc/blob/main/bindings/java/README.md

Decyzja: nie dodawać `io.github.rapidai:rapid-doc` bez potwierdzenia dostępności i działania wszystkich wymaganych bibliotek natywnych dla ABI Androida (arm64-v8a, ewentualnie armeabi-v7a i x86_64). Nie włączać też niezweryfikowanego pobierania modeli z sieci podczas przetwarzania dokumentu.

RapidDoc pozostaje dobrym źródłem wymagań funkcjonalnych i wzorcem dla modelu danych dokumentu.

## 5. Docelowy potok pdf2ocr2doc

### 5.1. Wejście i analiza PDF

1. Zachować import SAF i oryginalny plik PDF bez modyfikacji.
2. Rozpoznać, czy PDF zawiera warstwę tekstową. Jeśli tak, najpierw wyodrębnić tekst i jego pozycje, a OCR uruchomić dla stron lub obszarów bez tekstu albo z niską jakością.
3. Wyodrębnić oryginalne obrazy osadzone w PDF, jeżeli parser pozwala zachować ich oryginalną jakość.
4. Dla stron skanowanych renderować bitmapy na żądanie, pojedynczo, z rozdzielczością dobieraną do jakości i ograniczeń pamięci.
5. Przetwarzać strony w kontrolowanej kolejce z możliwością anulowania i wznowienia od strony.

### 5.2. OCR i układ strony

Wynik strony powinien zawierać:

- rozpoznane bloki i linie tekstu;
- tekst, pewność rozpoznania i współrzędne polygonów;
- kierunek/orientację tekstu;
- kolejność czytania;
- obszary: tytuł, akapit, lista, tabela, obraz, podpis, nagłówek, stopka, przypis;
- powiązania między podpisem a grafiką;
- informacje o tabelach, komórkach i ich granicach;
- źródło wyniku (warstwa tekstowa PDF, ML Kit, RapidOCR lub ręczna korekta).

Współrzędne należy normalizować do układu strony (0..1), a nie przechowywać wyłącznie w pikselach bitmapy. Dzięki temu zmiana DPI renderowania nie zmieni położenia elementów w edytorze.

### 5.3. Silniki i wybór jakości

Wprowadzić politykę silników:

- `ML_KIT`: szybki wariant bazowy;
- `RAPID_OCR`: model PP-OCRv6 wielojęzyczny;
- `AUTO`: wybór według jakości tekstu, języka, złożoności strony i dostępności modeli.

Nie uruchamiać dwóch silników na każdej stronie domyślnie. Tryb porównawczy powinien być opcjonalny, używany w testach i na żądanie. Automatyczna ponowna próba może uruchomić RapidOCR, gdy ML Kit zwróci zbyt mało tekstu, niską pewność lub podejrzanie małą liczbę wykrytych obszarów.

Dodać kontrolę pamięci: limit rozmiaru bitmapy, pojedynczą lub ograniczoną liczbę równoległych stron, zwalnianie tensorów i sesji, kontrolę anulowania oraz cache modeli. Model nie powinien być ładowany od nowa dla każdej strony.

### 5.4. Edytowalny model pośredni

Nie generować DOCX bezpośrednio z surowego ciągu OCR. Najpierw zbudować niezależny od silnika model dokumentu:

- `Document`: metadane, rozmiar strony, język, kolejność stron;
- `Page`: wymiary, marginesy, orientacja i elementy;
- `TextBlock`: tekst, styl, polygon, confidence i kolejność;
- `ImageBlock`: oryginalny obraz, format, rozmiar, polygon i podpis;
- `TableBlock`: wiersze, kolumny, komórki, scalanie i tekst;
- `FormulaBlock`: tekst LaTeX lub obraz wzoru, jeżeli rozpoznanie jest dostępne;
- `HeaderFooterBlock`: nagłówek, stopka i numer strony;
- `ReviewState`: niezweryfikowane, poprawione, zatwierdzone.

Każdy element zachowuje pochodzenie i odwołanie do strony źródłowej. Ręczna korekta nie może być nadpisywana przez ponowne OCR.

### 5.5. Eksport DOCX

Eksporter DOCX powinien:

- tworzyć edytowalne akapity i nagłówki;
- tworzyć rzeczywiste tabele Word, a nie obrazy tabel;
- osadzać grafiki jako odrębne obrazy z zachowaniem proporcji i możliwie wysokiej jakości;
- odtwarzać kolejność czytania, podpisy i relacje z grafikami;
- ustawiać orientację, format strony, marginesy i podziały stron;
- zachowywać listy, numerację, pogrubienia i podstawowe style;
- opcjonalnie oferować tryb „wierny układ” (pozycjonowanie) i „łatwa edycja” (płynny tekst z tabelami).

DOCX powinien być walidowany przez ponowne otwarcie wygenerowanego pakietu ZIP/OOXML, sprawdzenie relacji obrazów, liczby grafik, liczby stron/sekcji w miarę możliwości i braku uszkodzonych wpisów. Nie obiecywać idealnego odtworzenia każdego PDF: dokumenty złożone graficznie wymagają korekty użytkownika.

## 6. Plan wdrożenia

### Etap A — benchmark i adapter RapidOCR

- przygotować zestaw testowy polskich PDF: tekst drukowany, skany, formularze, tabele, pieczątki, drobny druk, zdjęcia i dokumenty wielokolumnowe;
- zapisać wynik ML Kit jako punkt odniesienia;
- sprawdzić aktualne modele PP-OCRv6 tiny/small dla polskiego;
- przygotować adapter ONNX Runtime Android bez dołączania modeli do podstawowego APK;
- modele pobierać na żądanie do prywatnego katalogu aplikacji, z weryfikacją SHA-256, rozmiarem, wersją i możliwością usunięcia;
- przetestować tryb offline po pobraniu modelu;
- zmierzyć czas pierwszego uruchomienia, czas strony, pamięć szczytową, rozmiar APK i jakość OCR.

Kryterium przejścia: działający test na emulatorze i rzeczywistym urządzeniu arm64, polski model rozpoznaje poprawnie przykładowy korpus, nie ma wycieków pamięci ani niekontrolowanego pobierania.

### Etap B — analiza układu i ekstrakcja zasobów

- wykrywanie tekstu, tabel i obszarów graficznych;
- ekstrakcja oryginalnych obrazów PDF;
- normalizacja geometrii;
- odtwarzanie kolejności czytania;
- testy na stronach mieszanych (tekst + skan + grafiki).

Kryterium przejścia: wynik pośredni odtwarza wszystkie strony i nie gubi elementów graficznych.

### Etap C — edytor korekty

- edycja tekstu OCR;
- podgląd nakładki współrzędnych na stronie;
- wybór silnika i ponowienie OCR dla strony lub zaznaczonego obszaru;
- akceptacja/odrzucenie elementów;
- zachowanie ręcznych poprawek.

### Etap D — eksport DOCX

- generator DOCX;
- osadzanie grafik i tabel;
- tryby „wierny układ” i „łatwa edycja”;
- testy otwierania w LibreOffice i Microsoft Word;
- testy regresji układu i zawartości.

## 7. Warunki jakości i bezpieczeństwa

- Cały OCR i konwersja mają działać lokalnie.
- Brak połączenia internetowego nie może blokować OCR, jeżeli wybrany model został już pobrany.
- Pobieranie modelu musi być jawne, kontrolowane, weryfikowane sumą kontrolną i możliwe do anulowania.
- Nie umieszczać kluczy ani danych użytkownika w logach.
- Oryginał PDF pozostaje niezmieniony.
- Wyniki OCR są propozycjami; aplikacja nie może przedstawiać ich jako urzędowo potwierdzonych danych.
- Dokumenty wrażliwe nie są przesyłane do usług zewnętrznych.
- Licencje RapidOCR, modeli PaddleOCR, ONNX Runtime i OpenCV należy odnotować w inwentarzu zależności oraz w materiałach atrybucyjnych APK przed dystrybucją.

## 8. Kryteria akceptacji końcowej

1. OCR polskiego tekstu drukowanego działa na urządzeniu bez sieci.
2. Aplikacja zachowuje kolejność stron i tekstu.
3. Użytkownik może poprawić OCR przed eksportem.
4. Grafiki PDF są osadzane w DOCX jako grafiki, nie jako utracone odwołania.
5. Tabele są edytowalnymi tabelami Word.
6. Oryginalny PDF pozostaje dostępny i niezmieniony.
7. DOCX przechodzi test integralności OOXML i otwiera się w LibreOffice oraz Word.
8. Testy obejmują dokument tekstowy, skan, formularz, tabelę, grafikę, stronę mieszaną, PDF wielostronicowy, dokument z błędnym wejściem i anulowanie.
9. CI buduje APK i uruchamia testy JVM oraz instrumentacyjne.
10. Raport benchmarku porównuje ML Kit i RapidOCR na tym samym korpusie, a wybór domyślnego silnika opiera się na wynikach, nie na deklaracji projektu.

## 9. Decyzja

**Przyjąć RapidOCR jako kandydata na opcjonalny, lokalny silnik OCR PP-OCRv6 dla Androida.** Nie dodawać jeszcze RapidDoc Java SDK ani starego demo RapidOcrAndroidOnnxCompose jako gotowych zależności produkcyjnych.

Pierwszym zadaniem implementacyjnym powinien być mały, izolowany prototyp adaptera RapidOCR/ONNX Runtime dla Androida i benchmark polskiego korpusu. Dopiero po jego przejściu należy podłączyć silnik do `DocumentProcessingEngine`. Równolegle należy rozwijać niezależny model pośredni dokumentu i eksport DOCX, bo sama zamiana ML Kit na RapidOCR nie zapewni zachowania grafik i układu strony.


## 10. Wymaganie językowe: polski

Język polski jest wymaganiem podstawowym dla tej funkcji. PP-OCRv6 small z rejestru RapidOCR ma obsługę pl; aplikacja nie może jednak przedstawiać tej informacji jako gwarancji bezbłędnego odczytu. W interfejsie model należy opisać jako wielojęzyczny „PP-OCRv6 (w tym język polski)”. Test akceptacyjny musi wykazać poprawne rozpoznawanie polskich znaków diakrytycznych i polskich dokumentów na urządzeniu Android arm64. ML Kit pozostaje silnikiem awaryjnym, lecz jego wynik nie może po cichu zastępować wyniku PP-OCRv6 bez informacji o użytym silniku.
