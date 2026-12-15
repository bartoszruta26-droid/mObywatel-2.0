<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# ONZ, WHO i Digital UN ID — bramki integracji

Data przeglądu: 2026-12-15. Dokument zawiera kontrolę jakości i rozdzielenie odpowiedzialności, nie oficjalne formularze ani dokumenty tożsamości.

## Tor A — katalog formularzy (10 kroków)
1. Zidentyfikuj wyłącznie oficjalne źródła i datę weryfikacji.
2. Odróżnij formularz organizacji od własnego pisma użytkownika.
3. Powiąż źródło z odpowiednią procedurą, bez przechowywania wrażliwych danych.
4. Zapisz nazwę instytucji i adres oficjalnej strony.
5. Zaznacz język i datę ostatniej kontroli.
6. Sprawdź dostępność i opis linku.
7. Sprawdź wyszukiwanie i filtrowanie katalogu.
8. Sprawdź pracę bez połączenia i obsługę niedostępnego źródła.
9. Uruchom testy katalogu i sprawdź regresje.
10. Przekaż zmiany do przeglądu i wymaganych kontroli CI.

## Tor B — WHO i przygotowanie dokumentacji (10 kroków)
1. Rozdziel WHO od innych organizacji systemu ONZ.
2. Ustal rzeczywiste przeznaczenie każdego formularza.
3. Sprawdź aktualność i prawa do udostępniania materiałów.
4. Pokaż wyraźnie, czy dokument jest oficjalny, czy własny.
5. Nie sugeruj uprawnienia do świadczeń ani statusu na podstawie formularza.
6. Zapewnij pracę na fikcyjnych danych testowych.
7. Ogranicz pola i czas przechowywania danych osobowych.
8. Zabezpiecz eksport i usuwanie lokalnych szkiców.
9. Przeprowadź testy walidacji, dostępności i prywatności.
10. Wymagaj aktualnego CI i przeglądu przed scaleniem.

## Tor C — Digital UN ID i interoperacyjność (10 kroków)
1. Zweryfikuj istnienie i warunki każdego programu tożsamości w źródłach pierwotnych.
2. Rozdziel nazwy projektów od mechanizmów oficjalnego wydawania poświadczeń.
3. Nie wytwarzaj poświadczeń sugerujących oficjalne wydanie przez ONZ.
4. Oznacz każde niezweryfikowane poświadczenie jako lokalny szkic.
5. Nie używaj znaków i pieczęci organizacji w sposób sugerujący autoryzację.
6. Modeluj jawnie wystawcę, podmiot, ważność i sposób weryfikacji.
7. Nie deklaruj zgodności z eIDAS, EUDI ani W3C bez testów i dokumentacji.
8. Nie wysyłaj danych, tokenów ani dokumentów do zewnętrznych usług bez zgody.
9. Przetestuj nieprawidłowy podpis, wygasłe poświadczenie i brak sieci.
10. Sprawdź zgodność z AGENTS.md, CI i przeglądem kodu przed integracją.

## Obowiązujące prace i wyłączenia
- PR #922: katalog oficjalnych formularzy ONZ — nie modyfikuj tych plików w tym zadaniu.
- PR #923: listy przygotowawcze — nie duplikuj istniejących list aplikacji.
- PR #924: metadane pism — nie powielaj ich schematów.
- Digital UN ID jest tu nazwą roboczego zakresu badań; dokument nie potwierdza, że istnieje ogólnodostępny oficjalny system wydający taki identyfikator.
- Przy faktycznym wdrożeniu wymagane są oddzielne gałęzie i przypisane zakresy plików. Ta lista nie stanowi dowodu wykonania 30 zadań ani uruchomienia trzech wykonawców.

## Bramka wydania
Brak aktualnego potwierdzenia wymaganego CI, recenzji, zgodności drzew i testów Android oznacza brak scalenia i brak publikacji. Plugin Creator nie zastępuje testów kodu Android ani nie nadaje uprawnień organizacji ONZ/WHO.
