<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# PDF → OCR → DOCX: edytowalny model dokumentu

## Zakres implementacji

Ta warstwa rozszerza PP-OCRv6/ML Kit z PR #200 o model pośredni i eksport OOXML. Oryginalny PDF jest wejściem tylko do odczytu; wszystkie korekty dotyczą kopii roboczej.

### Model pośredni

`EditableDocument` zawiera strony, a każda strona przechowuje bloki uporządkowane według `readingOrder`:

- `TextDocumentBlock`: tekst, rola semantyczna, formatowanie, geometria;
- `TableDocumentBlock`: wiersze i komórki z nagłówkami oraz scaleniami kolumn;
- `ImageDocumentBlock`: osadzony zasób obrazu, tekst alternatywny i geometria;
- `BlockProvenance`: źródło (warstwa PDF, grafika PDF, OCR, ręczna korekta), dostawca i pewność OCR.

Geometria tekstu jest normalizowana do zakresu 0..1 względem strony. Pozwala to zachować położenie bez zależności od rozdzielczości renderowania.

### Ekstrakcja PDF

`PdfNativeLayerExtractor` korzysta z PDFBox-Android 2.0.27.0:
- wyodrębnia fragmenty tekstu z warstwy PDF wraz z przybliżonymi granicami i kolejnością;
- przetwarza strumień zawartości strony przez `PDFStreamEngine` i przechwytuje wywołania operatora `Do`;
- odczytuje obrazy `PDImageXObject` w miejscu ich użycia, a nie tylko z listy zasobów strony;
- wyznacza prostokąt obrazu z aktywnej macierzy transformacji CTM, przekształcając cztery narożniki jednostkowego pola obrazu i normalizując je do geometrii strony;
- przechodzi przez Form XObject standardowym procesorem PDFBox, dzięki czemu uwzględnia obrazy zagnieżdżone w formularzach;
- uwzględnia obrót strony 90°/180°/270° przy określaniu wymiarów strony w modelu;
- dekoduje zasoby do PNG bezstratnego na poziomie pikseli; dla stron bez warstwy tekstowej wykorzystuje wyniki OCR przygotowane w dalszym etapie.

Zakres nadal nie jest pełną rekonstrukcją PDF: obrazy inline (`BI`/`ID`/`EI`), osobne maski obrazu, clipping paths, blend modes i pełna semantyka przezroczystości nie są odtwarzane. Prostokąt wyznaczony z CTM jest obwiednią osiową, więc obrót lub pochylenie grafiki nie jest zachowywane jako transformacja obiektu w DOCX. Należy też zweryfikować położenie na korpusie plików z nietypowym CropBox, obrotem i zagnieżdżonymi formularzami.

### Rozpoznawanie tabel

`OcrTableReconstructor` stosuje konserwatywną analizę geometrii OCR:
- grupuje linie według położenia pionowego;
- szuka co najmniej dwóch wierszy z wieloma fragmentami tekstu;
- sprawdza zgodność lewych krawędzi komórek między wierszami;
- nie promuje niejednoznacznych akapitów do tabel.

Wynik jest kandydatem tabeli, a nie gwarancją poprawności semantycznej. Użytkownik może poprawić tekst komórek w edytorze. W kolejnych etapach należy dodać analizę linii siatki, obramowań i komórek scalonych oraz zachować identyfikatory źródłowych fragmentów OCR.

### Edytor

`EditableDocumentEditorPanel` udostępnia:
- korektę tekstu;
- korektę komórek tabeli;
- zmianę kolejności bloków;
- zastąpienie obrazu przez SAF;
- dwa polecenia eksportu.

Edytor operuje na kopii modelu. Zmiany nie nadpisują oryginalnego PDF.

### Eksport DOCX

`EditableDocxExporter` tworzy pakiet OPC/OOXML bezpośrednio przez `ZipOutputStream`:
- `[Content_Types].xml`;
- relację pakietu do `word/document.xml`;
- relacje obrazów w `word/_rels/document.xml.rels`;
- obrazy w `word/media/`;
- style w `word/styles.xml`;
- akapity i rzeczywiste elementy `w:tbl`;
- obrazy osadzone przez DrawingML `a:blip r:embed`.

Tryby:
1. `FAITHFUL_LAYOUT` – akapity zachowują przybliżone położenie, a grafiki z dostępnym `bounds` są osadzane jako zakotwiczone obiekty DrawingML względem strony (pozycja X/Y i rozmiar pola, z zachowaniem proporcji obrazu). Jest to mechanizm eksportu, nie pełna rekonstrukcja źródła: obecny ekstraktor PDF nadal nie wyznacza `bounds` obrazów na podstawie macierzy transformacji operatorów `Do`, więc obrazy wydobyte bezpośrednio z PDF wymagają jeszcze uzupełnienia geometrii.
2. `FREE_EDITING` – naturalny przepływ akapitów, edytowalne tabele Worda i obrazy jako niezależne obiekty.

### Walidacja

Testy jednostkowe sprawdzają:
- poprawność ZIP/OPC i obecność wymaganych części;
- poprawność składni XML bez deklaracji DTD i zewnętrznych encji;
- zgodność relacji obrazów z faktycznymi plikami w `word/media`;
- zachowanie polskich znaków Unicode;
- obecność prawdziwych tabel `w:tbl` i obiektów DrawingML;
- operacje edytora i rekonstrukcję tabel z OCR.

CI otwiera wygenerowany dokument w LibreOffice Writer w trybie bezinterfejsowym i konwertuje go do PDF. Test Word desktop nie może być uruchomiony na standardowym runnerze Linux; zgodność z Wordem jest sprawdzana przez zgodność pakietu OOXML, relacji OPC i XML. Przed wydaniem należy wykonać próbę otwarcia i zapisania dokumentów w Microsoft Word na Windows.

## Dalsze wymagane prace

1. Testy integracyjne ekstrakcji na plikach PDF z przesuniętymi, skalowanymi, obróconymi i zagnieżdżonymi obrazami oraz nietypowym CropBox i obrotem strony.
2. Zachowanie pełnej transformacji obrazu w DOCX (obrót/pochylenie), a nie tylko osiowej obwiedni CTM.
3. Obsługa obrazów inline, masek, clipping paths i przezroczystości.
3. Pełne wykrywanie tabel z obramowań i siatek, komórek scalonych, nagłówków wielopoziomowych i tabel bez obramowań.
4. Normalizacja stylów, list, nagłówków, stopek, przypisów i numeracji stron.
5. Benchmark polskiego OCR CER/WER oraz korpus dokumentów testowych.
6. Testy na rzeczywistych plikach PDF: Word desktop, LibreOffice, WPS Office i mobilny Word.

## Źródła techniczne

- PDFBox-Android: https://github.com/TomRoush/PdfBox-Android
- Dokumentacja OOXML / Open Packaging Conventions: https://learn.microsoft.com/en-us/openspecs/office_standards/ms-docx/
- DrawingML: https://learn.microsoft.com/en-us/office/open-xml/word/working-with-wordprocessingml-documents
