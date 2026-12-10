<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Eksport DOCX: jedna operacja i dopasowanie obrazu

**10 grudnia 2026, 08:46:52 Europe/Warsaw. Stan: `implemented_on_branch_pending_main`.**
[Commit `8deaee81e10c7a24e69cfd65935c7ee4c348828b`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/8deaee81e10c7a24e69cfd65935c7ee4c348828b)
kontynuuje `MASTER-03-02` na `fix/ai-model-repairs-20261210` po bazie
`387d39d1932152fee72685960aacaa5e3baee968`. Obejmuje dwie naprawy w rzeczywistym
przepływie edytora PDF do DOCX.

## Powiązanie eksportu z miejscem zapisu

Ustalenie `DOCX_EXPORT_PENDING_BYTES_OVERLAP` wynika z połączonego wywołania
`DocumentsScreen → PdfOcrReviewPanel → EditableDocumentEditorPanel → onExport
→ CreateDocument → zapis`. Oba przyciski eksportu pozostawały aktywne, a każde
kliknięcie uruchamiało niezależne generowanie. Wyniki trafiały do jednej
zmiennej `pendingDocxBytes`, odczytywanej dopiero w odpowiedzi wyboru pliku.
Późniejsze generowanie mogło zastąpić oczekujące bajty pierwszego eksportu;
końcowe sprzątanie starszego zapisu mogło też usunąć nowszy oczekujący wynik.
To ustalenie statyczne, bez twierdzenia, że odtworzono je w działającym SAF.

Host ustawia teraz blokadę synchronicznie, przed uruchomieniem korutyny.
Ochrona obejmuje generowanie, wybór miejsca i zapis. Guard callbacku działa
także przed następną rekompozycją. Oba przyciski eksportu są w tym czasie
nieaktywne, a edytor pokazuje stan trwającej operacji. Pozostałe działania
edytora pozostają dostępne; eksport dotyczy dokumentu przekazanego przy
rozpoczęciu operacji.

Oczekujący wynik zawiera URI źródła i bajty. Callback wyboru pliku przejmuje
go synchronicznie, dokładnie raz, przed uruchomieniem zapisu. Callback bez
oczekującego wyniku niczego nie zmienia, więc nie odblokowuje trwającego zapisu.
Blokada i oczekujący wynik mają czas życia launchera, bez klucza URI.
Zmiana źródła nie rozpoczyna drugiej niezależnej operacji pod tym samym
mechanizmem wyboru pliku.

| Zdarzenie | Zachowanie |
|---|---|
| Pomyślne generowanie i otwarcie wyboru pliku | Blokada pozostaje aktywna. |
| Wybranie miejsca | Zapis otrzymuje przejęte bajty i zwalnia blokadę w `finally`. |
| Anulowanie wyboru miejsca | Oczekujący wynik jest usuwany, blokada zwalniana. |
| Błąd generowania lub uruchomienia wyboru pliku | Sprzątanie usuwa wynik i zwalnia blokadę. |
| Zmiana URI przed otwarciem wyboru pliku | Nieaktualny wynik nie otwiera okna zapisu. |
| Zmiana URI przed przyjęciem miejsca | Wynik poprzedniego źródła nie rozpoczyna zapisu. |
| Zmiana URI po rozpoczęciu zapisu | Rozpoczęty zapis może dokończyć swoją kopię; nie ustawia statusu w nowym dokumencie. |

`CancellationException` jest propagowane w generowaniu i zapisie, a stan jest
porządkowany przez `finally`. Nie jest to obietnica natychmiastowego przerwania
już rozpoczętej operacji wejścia/wyjścia. Domyślna wartość nowego parametru
`exportBusy`, dopisanego po dotychczasowych argumentach, zachowuje zgodność
istniejących wywołań panelu.

## Dopasowanie zastąpionego obrazu

Ustalenie `DOCX_IMAGE_FIT_ASPECT_RATIO` dotyczy `EditableDocxExporter.imageParagraph`.
Dotychczasowy wzór skali odwracał stosunek ograniczeń szerokości i wysokości.
Akcja „Zastąp obraz” zachowuje źródłowe `bounds`, więc obraz o nowych proporcjach
mógł wyjść poza pole albo zostać niepotrzebnie pomniejszony.

Szerokość w trybie wiernego układu jest teraz mniejszą z szerokości pola
i szerokości wynikającej z jego wysokości oraz proporcji obrazu. Wysokość
zachowuje proporcję, a dotychczasowe obliczenie przesunięć środkuje obraz.
Tryb swobodnej edycji zachowuje dotychczasową szerokość obrazu, także przy
ułamkowej wysokości wynikowej.

Przed poprawką wykonano osiem testów rzeczywistego eksportera. Nowe przypadki
przechodzą przez `replaceImage`, generują DOCX, rozpakowują `word/document.xml`
i odczytują jego wymiary oraz położenie. Dla źródłowego pola 200 × 200 pt:

| Obraz | Wynik przed poprawką | Wynik po poprawce |
|---|---:|---:|
| Pionowy, proporcja 1:2 | 200 × 400 pt | 100 × 200 pt |
| Poziomy, proporcja 2:1 | 100 × 50 pt | 200 × 100 pt |
| Kwadratowy | 200 × 200 pt | 200 × 200 pt |

Bazowy przebieg miał **8 testów i 3 niepowodzenia**: dwa nowe przypadki
pionowego i poziomego obrazu oraz poprawione oczekiwanie centrowania istniejącej
próbki. Produkcyjny eksporter pozostawał wtedy bez zmian, blob
`ef5e66ebb535dc4ff5229e7e8dee203efe15f3e0`. Log i polecenia znajdują się
w tymczasowym `jvm-validation/runs/mobywatel-next-qn0d1uao`; JUnit 0,279 s.

Istniejąca asercja X nie została usunięta. Jej poprzednie `906780` odpowiadało
lewej krawędzi pola przy obrazie przekraczającym wysokość. Poprawne `2013839`
wynika z wyśrodkowania kwadratu o boku 3528821 EMU w polu szerokości 5742940 EMU,
zaczynającym się przy X=906780. Nowe przypadki używają strony 400 pt i dokładnych
binarnie granic 0,25–0,75 oraz literalnie policzonych wymiarów i przesunięć.

## Weryfikacja i jej granice

**Końcowo 8/8 JVM, 0 błędów, JUnit 0,237 s**, bez ostrzeżeń kompilatora.
Kotlin 2.2.21, JUnit 4.13.2, JVM target 17; 2 rzeczywiste pliki produkcyjne
(`EditableDocumentModel` i `EditableDocxExporter`) oraz 2 testowe.
Dotychczasowa klasa eksportera obejmuje 4 metody, z poprawioną jedną asercją;
nowy `EditableDocxImageFitTest` dodaje 4 metody. Oprócz geometrii sprawdzono
pakiet OPC, tabele, relacje do obrazów i dotychczasowy eksport swobodny.

Przebieg `jvm-validation/runs/mobywatel-next-ts7salxb` wykonano na zmianach
roboczych względem bazy `387d39d…`; sprawdzone bloby są przypięte w
`progress.docxExportContinuation`. Nie powtarzano wcześniejszych dużych zestawów.
Wynik dotyczy wygenerowanego XML i pakietu DOCX, bez renderowania w Wordzie
lub LibreOffice. Nie uruchomiono Android CI, kompilacji Android/Compose,
instrumentacji, emulatora ani budowy APK.

Cykl eksportu UI i zgodność wywołań sprawdzono w niezależnym przeglądzie
statycznym; nie znaleziono błędu blokującego w uzgodnionym zakresie. Nie
przypisuje się temu fragmentowi ośmiu testów JVM ani odbioru działającego SAF.
Trwałość oczekującego eksportu po odtworzeniu procesu lub Activity nie była
rozbudowywana w tej zmianie.

Context7 dostarczył oficjalne reguły [anulowania i sprzątania w coroutines 1.9.0](https://github.com/Kotlin/kotlinx.coroutines/blob/1.9.0/docs/topics/cancellation-and-timeouts.md)
oraz [aktualnych wartości w efektach Compose](https://developer.android.com/develop/ui/compose/side-effects).
Dokumentacja Compose była bieżąca; indeks nie udostępniał osobnej wersji
odpowiadającej BOM 2024.12.01.

## Pochodzenie i dalsza praca

Odczyt API o podanym czasie potwierdził commit kodu, rodzica `387d39d…`, drzewo
`36199be203ae6778a4a5f24eb83af2db47a4fe41` i zero przebiegów Actions tej gałęzi.
Drzewo odpowiada lokalnemu commitowi `ac8076b9ff1e061db095a9437afd72b9fbc2f8e4`.
Main pozostawał na `00248dddb06bc6b2809d6d18cc2a39027705c662`.

Zachowano wszystkie 36 statusów MASTER i wcześniejsze dowody: 35 zadań otwartych
i jedno ukończone. `MASTER-03-02` pozostaje częściowe. Nie przesuwano gałęzi
istniejących PR, nie tworzono nowego PR ani nie zmieniano harmonogramu.
Dalszy zakres obejmuje pełny przepływ wybranego dokumentu przez analizę,
szkic i osobny zapis oraz odbiór integracji do main i zmienionych ekranów.
Osobny niewdrożony kandydat rozwoju to cofnięcie potwierdzenia pojedynczego
pola szkicu bez zmiany jego wartości i pochodzenia.
