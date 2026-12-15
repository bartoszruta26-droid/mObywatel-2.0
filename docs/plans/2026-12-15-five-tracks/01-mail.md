<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Poczta i kontakty

Stan: plan i rejestr częściowego wykonania. Zaznaczenie oznacza zakres potwierdzony poniższymi dowodami; nie potwierdza pełnego toru. Zależności i zakres odniesienia: #925, #931, #929, #937. Przed zmianą sprawdzić aktualny stan, nie dublować istniejących PR. Każdy z trzech ciągów może być prowadzony niezależnie po rozdzieleniu plików; kolejność zadań w ciągu jest szeregowa. Nie uruchomiono tym plikiem żadnego wykonawcy. Stosować wyłącznie lokalne dane syntetyczne i rzeczywiste dowody testów. Każde zadanie zamknąć dopiero po odnotowaniu SHA, wyników i ograniczeń.

## Ciąg A — POP3 i IMAP

- [ ] 01-mail-A01: Mapa ścieżek wyszukiwania
- [ ] 01-mail-A02: Fixture pustej skrzynki
- [ ] 01-mail-A03: Fixture powtórzonego UID
- [ ] 01-mail-A04: Stabilny porządek stron
- [ ] 01-mail-A05: Zmiana folderu podczas odczytu
- [ ] 01-mail-A06: Anulowanie pobierania
- [ ] 01-mail-A07: Granice rozmiaru partii
- [ ] 01-mail-A08: Odczyt offline
- [ ] 01-mail-A09: Test braku kasowania
- [ ] 01-mail-A10: Regresja JVM

## Ciąg B — vCard i CardDAV

- [x] 01-mail-B01: Przegląd #931 — #931 — scalony 43cfdc68; CI 3/3
- [ ] 01-mail-B02: Mapa obsługiwanych pól
- [ ] 01-mail-B03: Fixture Unicode
- [ ] 01-mail-B04: Grupowane telefony
- [ ] 01-mail-B05: Kodowanie i składanie wierszy
- [ ] 01-mail-B06: Nieznane pole
- [ ] 01-mail-B07: Konflikt synchronizacji lokalnej
- [ ] 01-mail-B08: Powtórny import
- [ ] 01-mail-B09: Usunięcie lokalne bez sieci
- [ ] 01-mail-B10: Regresja import–eksport

## Ciąg C — Interfejs i szkice

- [ ] 01-mail-C01: Zmiana konta podczas wyszukiwania
- [ ] 01-mail-C02: Zaznaczenie po odświeżeniu
- [ ] 01-mail-C03: Filtr i sortowanie
- [ ] 01-mail-C04: Odmowa zapisu szkicu
- [ ] 01-mail-C05: Ponowienie bez duplikatu
- [ ] 01-mail-C06: Pusty wynik
- [ ] 01-mail-C07: Opisy przycisków
- [ ] 01-mail-C08: Błąd offline
- [ ] 01-mail-C09: Odtworzenie po rotacji
- [ ] 01-mail-C10: Testy Compose

## Odbiór

Oddzielna gałąź lub rozłączny zakres, przegląd zmian, aktualny wynik CI, raport testów. Nie deklarować działania na urządzeniu bez próby.

## Dowody i ograniczenia — 15 grudnia 2026

#925 — stronicowanie POP3, scalony 9fcb9c42, CI 3/3; #931 — grupowane telefony, cytowane parametry, składanie wierszy UTF-8 i zachowanie wybranych pól. #956 — test przecięcia filtrów i resetu bez mutacji danych. Brak prób rzeczywistej skrzynki i CardDAV.
