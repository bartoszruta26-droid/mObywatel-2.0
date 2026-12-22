<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: nawigacja po wyjściu z pełnego ekranu przeglądarki

Otwórz [samodzielną makietę](fixtures/neutral-help-accordion.html) lokalnie.
Próba dotyczy pełnego ekranu włączanego przez przeglądarkę, a nie funkcji
strony. Jeżeli przeglądarka nie oferuje tej funkcji lub zastrzega do niej
klawisz, zapisz użyte polecenie albo oznacz próbę jako niewykonaną.

1. W zwykłym oknie, klawiaturą użyj **Przejdź do tematów** i rozwiń
   **B**. Zapisz fragment `#tematy`, stan B oraz kontrolkę z fokusem.
2. Wejdź w pełny ekran poleceniem przeglądarki. Jeśli fokus chwilowo
   znajduje się w jej interfejsie, wróć klawiaturą do dokumentu.
   Nie oceniaj utraty fokusu na stronie, dopóki przeglądarka go nie oddała.
   Zapisz pierwszy widoczny fokus w dokumencie i upewnij się, że nie
   aktywowano tematu ani odsyłacza.
3. Wyjdź z pełnego ekranu poleceniem przeglądarki. Nie przeładowuj strony
   i nie przywracaj ręcznie fragmentu adresu. Sprawdź, czy B pozostał
   otwarty i czy adres wciąż kończy się na `#tematy`. Po powrocie do
   dokumentu użyj Tab lub Shift+Tab i sprawdź, czy fokus jest widoczny
   i można dotrzeć do odsyłacza **Wróć na początek strony**.
4. Dopiero teraz włącz odsyłacz. Sprawdź, czy fragment zmienił się na
   `#poczatek`, a B nie zwinął się od samej nawigacji do nagłówka.

Nie wymagaj identycznej pozycji przewinięcia: zmiana wysokości okna może
przesunąć widok bez zmiany fragmentu lub stanu otwarcia. Rozróżnij stan
tematu, widoczność fokusu i położenie przewinięcia. To odrębna próba od
[zmiany orientacji](neutral-help-rotation-acceptance.md) i
[zmiany szerokości przy dużym powiększeniu](neutral-help-reflow-acceptance.md).

**Status:** sprawdzono odsyłacze i oznaczenia w źródle makiety. Nie
wykonano jeszcze próby pełnego ekranu, nawigacji klawiaturą ani próby
czytnika w przeglądarce. Nie dotyczy aplikacji Android.
