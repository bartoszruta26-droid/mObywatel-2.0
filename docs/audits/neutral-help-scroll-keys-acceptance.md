<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: klawisze przewijania nie zmieniają stanu tematu

Próba dotyczy [samodzielnej makiety Pomocy](fixtures/neutral-help-accordion.html)
otwartej jako dokument HTML, bez aplikacji i bez czytnika ekranu. Czytnik
może przejąć klawisze i wymaga osobnego wyniku.

1. Zmniejsz wysokość okna albo powiększ stronę, aż będzie się przewijać
   pionowo. Otwórz **Rozmiar czcionki (temat A)** klawiszem Enter. Zanim
   zaczniesz, zanotuj, który temat jest otwarty i gdzie widać fokus.
2. Przy fokusie na tytule tematu naciśnij pojedynczo **Page Down**, **Page Up**,
   **End** i **Home**. Po każdym klawiszu zapisz osobno: przewinięcie
   dokumentu, widoczne miejsce fokusu oraz stan obu tematów. Jeśli klawisz
   nie przewija w tej konfiguracji, nie traktuj tego samo w sobie jako
   błędu makiety.
3. Jeżeli tytuł wysunął się poza ekran, wróć przewijaniem do tej części
   strony bez klikania kontrolki. Nie wnioskuj o utracie fokusu z tego,
   że obrysu nie ma w bieżącym kadrze. Sprawdź, czy temat A nadal jest
   otwarty, a temat B nadal zwinięty. Dopiero potem użyj Enter na
   tytule, aby wykonać kontrolne zwinięcie.

**Oczekiwanie:** klawisze przewijania nie otwierają ani nie zamykają tematu;
jedynie kontrolny Enter przełącza stan. Makieta nie wymusza, dokąd dany
system lub przeglądarka przewinie stronę.

**Weryfikacja statyczna:** dwa natywne tytuły `summary` są wewnątrz
`details`. Źródło nie zawiera skryptów, procedur zdarzeń ani odrębnego
przewijanego pola wewnątrz tematów. Próba w przeglądarce: **NIEWYKONANA**.
