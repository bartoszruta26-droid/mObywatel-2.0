<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Nawigacja i dostępność

Stan: plan i rejestr częściowego wykonania. Zaznaczenie oznacza zakres potwierdzony poniższymi dowodami; nie potwierdza pełnego toru. Zależności i zakres odniesienia: #926, #928, #935, #943, #944. Przed zmianą sprawdzić aktualny stan, nie dublować istniejących PR. Każdy z trzech ciągów może być prowadzony niezależnie po rozdzieleniu plików; kolejność zadań w ciągu jest szeregowa. Nie uruchomiono tym plikiem żadnego wykonawcy. Stosować wyłącznie lokalne dane syntetyczne i rzeczywiste dowody testów. Każde zadanie zamknąć dopiero po odnotowaniu SHA, wyników i ograniczeń.

## Ciąg A — Pomoc

- [x] 03-navigation-A01: Mapa odsyłaczy — #935 — 2d80a7d7; test dwóch odsyłaczy w main
- [x] 03-navigation-A02: Brakujący cel — #935 — oba cele odsyłaczy obecne w makiecie
- [x] 03-navigation-A03: Unikalność ID — #935 — unikalność identyfikatorów celów w makiecie
- [ ] 03-navigation-A04: Kolejność Tab
- [ ] 03-navigation-A05: Fokus odsyłacza
- [x] 03-navigation-A06: Nazwy obszarów — #935 — nazwane obszary main i section w makiecie
- [ ] 03-navigation-A07: Wstecz i Dalej
- [ ] 03-navigation-A08: Dwie niezależne karty
- [ ] 03-navigation-A09: Udokumentowanie prób
- [ ] 03-navigation-A10: Testy dostępności

## Ciąg B — Ustawienia

- [ ] 03-navigation-B01: Mapa stanu sekcji
- [ ] 03-navigation-B02: Odtwarzanie po restarcie
- [ ] 03-navigation-B03: Przerwany import
- [ ] 03-navigation-B04: Atomowość zapisu na fixture
- [ ] 03-navigation-B05: Anulowanie importu
- [ ] 03-navigation-B06: Nieprawidłowy format
- [ ] 03-navigation-B07: Kontrast błędów
- [ ] 03-navigation-B08: Duża czcionka
- [ ] 03-navigation-B09: Czytnik ekranu
- [ ] 03-navigation-B10: Regresja ustawień

## Ciąg C — Neutralne narzędzia

- [ ] 03-navigation-C01: Mapa ekranów
- [ ] 03-navigation-C02: Kolejność fokusu
- [ ] 03-navigation-C03: Pusty stan
- [ ] 03-navigation-C04: Długa etykieta
- [ ] 03-navigation-C05: Orientacja pozioma
- [ ] 03-navigation-C06: Skalowanie tekstu
- [ ] 03-navigation-C07: Powrót ze szczegółów
- [ ] 03-navigation-C08: Odtwarzanie przewijania
- [ ] 03-navigation-C09: Opis ikon
- [ ] 03-navigation-C10: Testy Compose

## Odbiór

Oddzielna gałąź lub rozłączny zakres, przegląd zmian, aktualny wynik CI, raport testów. Nie deklarować działania na urządzeniu bez próby.

## Dowody i ograniczenia — 15 grudnia 2026

#953 — 80c8f595, CI 2/2; odrębne nazwy tematów i początkowe zwinięcie akordeonu. #935 i #953 obejmują test statyczny makiety HTML, nie rzeczywisty fokus w przeglądarce ani Androidzie. #944 — karta odbioru prywatności kopii ustawień, nie wynik próby.
