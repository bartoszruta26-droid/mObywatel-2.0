<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Medycyna i lokalne obserwacje

Stan: plan, nie wykonane prace. Zależności i zakres odniesienia: #938, #942. Przed zmianą sprawdzić aktualny stan, nie dublować istniejących PR. Każdy z trzech ciągów może być prowadzony niezależnie po rozdzieleniu plików; kolejność zadań w ciągu jest szeregowa. Nie uruchomiono tym plikiem żadnego wykonawcy. Stosować wyłącznie lokalne dane syntetyczne i rzeczywiste dowody testów. Każde zadanie zamknąć dopiero po odnotowaniu SHA, wyników i ograniczeń.

## Ciąg A — Model ICF

- [ ] 04-medical-A01: Odczyt modelu #938
- [ ] 04-medical-A02: Postacie kodów kategorii
- [ ] 04-medical-A03: Limity opisów
- [ ] 04-medical-A04: Unicode
- [ ] 04-medical-A05: Pusta notatka
- [ ] 04-medical-A06: Granice długości
- [ ] 04-medical-A07: Zachowanie tekstu źródłowego
- [ ] 04-medical-A08: Rozróżnienie obserwacji i kwalifikatora
- [ ] 04-medical-A09: Brak automatycznej interpretacji klinicznej
- [ ] 04-medical-A10: Regresja modelu

## Ciąg B — Formularz

- [ ] 04-medical-B01: Kontrakt #942
- [ ] 04-medical-B02: Brak źródła
- [ ] 04-medical-B03: Komunikaty walidacji
- [ ] 04-medical-B04: Korekta pola
- [ ] 04-medical-B05: Szkic po rotacji
- [ ] 04-medical-B06: Usuwanie szkicu
- [ ] 04-medical-B07: Nawigacja klawiaturą
- [ ] 04-medical-B08: Opisy pól
- [ ] 04-medical-B09: Fikcyjna obserwacja
- [ ] 04-medical-B10: Testy formularza

## Ciąg C — Prywatność

- [ ] 04-medical-C01: Mapa lokalnych danych
- [ ] 04-medical-C02: Wyłącznie fixture syntetyczne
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
