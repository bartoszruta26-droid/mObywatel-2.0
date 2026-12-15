<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Medycyna i lokalne obserwacje

Stan: plan i rejestr częściowego wykonania. Zaznaczenie oznacza zakres potwierdzony poniższymi dowodami; nie potwierdza pełnego toru. Zależności i zakres odniesienia: #938, #942. Przed zmianą sprawdzić aktualny stan, nie dublować istniejących PR. Każdy z trzech ciągów może być prowadzony niezależnie po rozdzieleniu plików; kolejność zadań w ciągu jest szeregowa. Nie uruchomiono tym plikiem żadnego wykonawcy. Stosować wyłącznie lokalne dane syntetyczne i rzeczywiste dowody testów. Każde zadanie zamknąć dopiero po odnotowaniu SHA, wyników i ograniczeń.

## Ciąg A — Model ICF

- [x] 04-medical-A01: Odczyt modelu #938 — #938 — dbc86449; model odczytany
- [x] 04-medical-A02: Postacie kodów kategorii — #946 — cbe99376, CI 3/3; zakres syntaktyczny kategorii
- [x] 04-medical-A03: Limity opisów — #951 — e3000b9f, CI 3/3; granice 4000 i 120 jednostek UTF-16
- [ ] 04-medical-A04: Unicode
- [x] 04-medical-A05: Pusta notatka — #951 — pusta i biała notatka w macierzy
- [x] 04-medical-A06: Granice długości — #951 — granice długości w macierzy
- [x] 04-medical-A07: Zachowanie tekstu źródłowego — #951 — niezmienność formularza i zachowanie opisu
- [ ] 04-medical-A08: Rozróżnienie obserwacji i kwalifikatora
- [ ] 04-medical-A09: Brak automatycznej interpretacji klinicznej
- [x] 04-medical-A10: Regresja modelu — #946 — CI 3/3, testy syntaktyczne modelu

## Ciąg B — Formularz

- [x] 04-medical-B01: Kontrakt #942 — #942 — bf2dd1c1; kontrakt walidacji
- [x] 04-medical-B02: Brak źródła — #951 — brak źródła jako błąd pola
- [ ] 04-medical-B03: Komunikaty walidacji
- [ ] 04-medical-B04: Korekta pola
- [ ] 04-medical-B05: Szkic po rotacji
- [ ] 04-medical-B06: Usuwanie szkicu
- [ ] 04-medical-B07: Nawigacja klawiaturą
- [ ] 04-medical-B08: Opisy pól
- [ ] 04-medical-B09: Fikcyjna obserwacja
- [x] 04-medical-B10: Testy formularza — #951 — 980 kombinacji, CI 3/3; logika formularza, nie GUI

## Ciąg C — Prywatność

- [ ] 04-medical-C01: Mapa lokalnych danych
- [x] 04-medical-C02: Wyłącznie fixture syntetyczne — #946/#951 — dane syntetyczne
- [ ] 04-medical-C03: Wersjonowanie schematu
- [ ] 04-medical-C04: Nieznana wersja
- [ ] 04-medical-C05: Uszkodzony rekord
- [ ] 04-medical-C06: Brak logowania treści
- [ ] 04-medical-C07: Usunięcie rekordu
- [ ] 04-medical-C08: Zgoda przed eksportem fikcyjnej obserwacji
- [ ] 04-medical-C09: Jawne ograniczenia medyczne
- [ ] 04-medical-C10: Przegląd i regresja

## Odbiór

Oddzielna gałąź lub rozłączny zakres, przegląd zmian, aktualny wynik CI, raport testów. Nie deklarować działania na urządzeniu bez próby.

## Dowody i ograniczenia — 15 grudnia 2026

ICF to wyłącznie lokalny model obserwacji i walidacja syntaktyczna, bez potwierdzenia kategorii WHO, rozpoznania klinicznego ani wnioskowania o kwalifikatorach. #946 sprawdza brak treści w dwóch komunikatach błędów; nie jest to audyt wszystkich logów.
