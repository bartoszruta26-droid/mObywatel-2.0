<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->
# Neutralna Pomoc: nawigacja bez JavaScriptu

Dotyczy wyłącznie [lokalnego prototypu HTML](fixtures/neutral-help-accordion.html). Kontrola źródła potwierdza, że prototyp ma dwa natywne elementy `details` i dwa lokalne odsyłacze oraz nie zawiera skryptów ani procedur obsługi zdarzeń w znacznikach. To nie jest wynik próby klawiaturą w przeglądarce.

## Próba ręczna, jeszcze niewykonana

1. Użyj osobnego profilu testowego i wyłącz JavaScript tylko na czas próby. Nie otwieraj stron zewnętrznych. Otwórz prototyp zgodnie z [instrukcją przygotowania](neutral-help-local-browser-setup.md), a potem przeładuj go na świeżo.
2. Przejdź do „Przejdź do tematów” klawiszem Tab. Enter powinien przejść do nagłówka „Tematy pomocy”. Odnotuj osobno zmianę adresu i położenie fokusu; podkreślony nagłówek nie jest sam w sobie dowodem fokusu.
3. Na tytule tematu A naciśnij Spację, a potem użyj Tab i Enter na tytule tematu B. Obie kontrolki powinny dać się obsłużyć. To, czy A sam się zamknie, zanotuj oddzielnie: zależy od obsługi grupy przez przeglądarkę. Jeśli pozostaje otwarty, powinien dać się zamknąć ręcznie.
4. Przejdź do „Wróć na początek strony” i naciśnij Enter. Sprawdź zmianę celu bez przeładowywania dokumentu. Jeśli nie widać fokusu, sprawdź najpierw, czy nadal jest w obrębie dokumentu.
5. Zapisz przeglądarkę, wersję, klawisze, adres, kolejność i faktyczne zachowanie. Porównaj z tym samym przebiegiem po przywróceniu JavaScriptu. Nie zaliczaj próby, jeśli któryś temat lub odsyłacz staje się nieosiągalny bez skryptów.

Nie jest to próba czytnika ekranu ani odbiór aplikacji. Jeśli nie sprawdzono któregoś kroku, zapisz „nie uruchomiono”, nie „zaliczone”.
