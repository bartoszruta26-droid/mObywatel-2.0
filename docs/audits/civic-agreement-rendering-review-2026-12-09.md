<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# PR #379 — brak pełnej treści porozumienia w podglądzie i PDF

## Rozstrzygnięcie

**P1, otwarte; właściciel: MASTER-07-01.** Wspólny renderer dokumentów/PDF z MASTER-07-02 jest mechanizmem do ponownego użycia. Naprawa tego błędu nie wymaga ukończenia całego MASTER-07-02, AI, OCR ani PAdES. PR #379 w ocenionej postaci wymaga poprawki przed scaleniem pełnego formularza.

Przejrzano wszystkie dziewięć plików [PR #379](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/379), głowa `4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a`, wspólna baza `e44ec4300dbc4c54419b333b421b80a1b2e9a3d4`. Ustalenie wynika z odczytu kodu i przepływu danych; nie wykonano eksportu tego formularza na urządzeniu. Nie jest to ocena merytoryczna treści prawnej.

## Potwierdzony błąd

Zasób `civic_intervention_cost_agreement.json` zawiera 27 pól i pełny tekst porozumienia w `templateMarkdown`, obejmujący siedem paragrafów (§ 1–7). Aplikacja udostępnia nowy typ w katalogu, lecz nie przekazuje treści wzoru do żadnej z dwóch ścieżek podglądu ani do eksportera.

| Etap | Zachowanie w ocenionej rewizji | Skutek |
|---|---|---|
| Zasób JSON | Zawiera pola, defaults, suggestions, notę i templateMarkdown. Wzór ma miejsca z kropkami, bez powiązań f0–f26. | Sam zapis tekstu nie tworzy wypełnionego porozumienia. |
| JsonDocumentCatalog.synchronizeBuiltins | Buduje definicję z tytułu, pól, defaults i noty; dodatkowo kopiuje suggestions. | templateMarkdown nie jest materializowany. |
| OfficialDocumentsScreen | Odczytuje tytuł, etykiety, wartości i notę; do CredentialCardSides podaje listę pól. | Oba podglądy pokazują dane ewidencyjne, bez pełnego tekstu wzoru. |
| DocumentPdfExportButton → DocumentPdfRenderer | Eksport otrzymuje tytuł i mapę wartości z etykietami. Renderer drukuje niepuste wartości oraz ogólny obszar podpisu/pieczęci. | PDF nie zawiera siedmiu paragrafów, obu obszarów podpisu i zapisanych w szablonie objaśnień. |

Źródła na dokładnej głowie PR: [wzór JSON](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a/obywatel-android/app/src/main/assets/content/documents/official/civic_intervention_cost_agreement.json), [materializacja katalogu](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a/obywatel-android/app/src/main/java/pl/gov/obywatel/android/JsonDocumentCatalog.kt), [podgląd i wywołanie eksportu](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a/obywatel-android/app/src/main/java/pl/gov/obywatel/android/OfficialDocuments.kt), [renderer PDF](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a/obywatel-android/app/src/main/java/pl/gov/obywatel/android/DocumentBranding.kt).

Obecne testy badają między innymi obecność typu, tytuł, niepuste pola, ID menu i frazy opracowania. Nie sprawdzają przejścia całego wzoru do podglądu/PDF. Zielony wynik tych testów oraz poprawka wspólnego SplitOfficialAssetsTest nie są dowodem naprawy tego P1.

## Zadanie wykonawcze i kryteria odbioru

1. Zachować i odczytywać treść wzoru przez katalog/repozytorium lub wąski adapter tego typu dokumentu. Nie zmieniać historycznych danych w agregacie.
2. Nadać wszystkim 27 polom jednoznaczne powiązania z miejscami we wzorze. Nie podstawiać wartości w anonimowe ciągi kropek według ich kolejności. Utrzymać miejsca dla niewypełnionych danych i oba obszary podpisu.
3. Z jednego modelu pełnej treści zasilać podgląd oraz eksport. Zapewnić łamanie wierszy i podział na strony dla długiego opisu; zachować wszystkie siedem paragrafów, notę i objaśnienia również przy pustych polach.
4. Sprawdzić unikatowe syntetyczne wartości f0–f26, obie strony porozumienia, § 1–7, oba podpisy, puste pola i opis wymagający kilku stron. Test musi wykrywać dzisiejszy brak całej treści oraz kontrolować rzeczywistą ścieżkę podglądu i eksportu, a nie samą obecność klucza JSON.
5. Zintegrować aktualny main z pełną poprawką migracji #388. Nie przywracać starego częściowego wyjątku w SplitOfficialAssetsTest. Ponownie przejrzeć końcowy diff i uzyskać komplet CI dla przyjmowanej głowy.

Kryterium zamknięcia: użytkownik wprowadza odmienne dane obu stron, opis, podstawę i kwotę; podgląd oraz PDF zawierają te wartości w pełnym wzorze, bez utraty paragrafów i objaśnień. Wynik należy powiązać z konkretnym SHA. Odbiór techniczny i ocena treści prawnej pozostają oddzielne.

## Pozostałe ustalenia przeglądu

- Zachowano wszystkie 18 dotychczasowych rekordów informacji prawnych; razem jest 19. Piętnaście rekordów jest identycznych, trzy są rozszerzone dopiskiem z zachowaniem wcześniejszego tekstu.
- Menu ma 13 unikatowych ID, a nowy wpis odpowiada zasobowi. Mechanizm ładowania opracowania pozostaje istniejącą ścieżką tekstową.
- Indeks dokumentów w #379 ma 325 unikatowych ID; nowy typ występuje raz. Tytuł, wszystkie 27 etykiet i nota są zgodne między JSON a katalogiem Kotlin. Rejestracja i routing formularza są poprawne.
- Nie wykryto zmiany uprawnień, resetowania preferencji lub nadpisania innych formularzy. Nowy formularz zapisuje dane pod osobnym ID.
- Zachowano obecne w opracowaniu rozróżnienia między koncepcją autora a opisywanymi przesłankami statusu i kompetencji. Ten przegląd nie potwierdza prawdziwości tez prawnych.

## Możliwy podział PR

Część informacyjna może być wydzielona jako odrębna, jawnie ograniczona zmiana: `legal_reference_texts.json`, `LegalInformationScreen.kt`, `LegalDocumentContentTest.kt` i `LegalInformationEntriesTest.kt`. Opracowanie i jego odsyłacze nie obiecują dostępności interaktywnego 27-polowego formularza; zawierają samodzielny tekstowy wzór.

Nowy JSON formularza, jego wpis w indeksie, katalog Kotlin i przypisanie do grupy należy zachować razem w otwartym zadaniu. Takie wydzielenie nie zamknie całego #379 ani niniejszego P1. Usunięcie samego templateMarkdown również nie naprawi funkcji przygotowania porozumienia.
