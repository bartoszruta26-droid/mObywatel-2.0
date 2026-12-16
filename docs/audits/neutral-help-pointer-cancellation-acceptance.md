<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: anulowanie przypadkowego kliknięcia

**Stan: NOT RUN w przeglądarce.** W źródle lokalnej makiety potwierdzono oba
odsyłacze i oba natywne nagłówki tematów oraz brak własnych procedur
obsługi kliknięcia. To nie rozstrzyga zachowania przeglądarki.

Otwórz [samodzielną makietę](fixtures/neutral-help-accordion.html). Użyj
myszy albo urządzenia wskazującego, które pozwala przytrzymać i zwolnić
przycisk w wybranym miejscu. Dla każdej kontroli najpierw zapisz fragment
adresu i stan rozwinięcia obu tematów. Pomiędzy próbami przywróć stan wyjściowy.

1. Wciśnij główny przycisk na odsyłaczu **Przejdź do tematów** bez zwalniania.
   Adres nie powinien się zmienić. Przesuń wskaźnik na pusty obszar, poza
   kontrolki, i zwolnij przycisk. Sprawdź, że fragment nadal jest ten sam.
   Następnie kliknij zwyczajnie: adres powinien zmienić się na `#tematy`.
2. Powtórz z nagłówkiem **Rozmiar czcionki (temat A)**. Podczas przytrzymania
   i po zwolnieniu poza kontrolką temat ma pozostać w pierwotnym stanie.
   Zwykłe kliknięcie ma zmienić jego stan raz.
3. Powtórz odpowiednie kroki dla tematu B i odsyłacza
   **Wróć na początek strony**. Dla pełnej aktywacji odsyłacza sprawdź
   `#poczatek`. Dla anulowania żaden temat nie powinien zmienić stanu.

Zapisz przeglądarkę, rodzaj wskaźnika i moment ewentualnej aktywacji:
przy wciśnięciu, zwolnieniu poza kontrolką albo pełnym kliknięciu.
Nie myl anulowania aktywacji ze zmianą fokusu, zaznaczeniem tekstu ani
przewijaniem. Nie używaj menu kontekstowego jako próby; oba zwykłe kliknięcia
stanowią kontrolę, że funkcja działa. Nie traktuj tej procedury jako
potwierdzenia zgodności całego produktu.

Podstawa: [W3C, WCAG 2.2: Pointer Cancellation (2.5.2)](https://www.w3.org/WAI/WCAG22/Understanding/pointer-cancellation.html).
