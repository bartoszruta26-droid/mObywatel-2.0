<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: powrót fokusu do istniejącej karty

Użyj [samodzielnej makiety](fixtures/neutral-help-accordion.html) w jednej
karcie oraz innej, już otwartej karty z pustą lokalną stroną. Nie otwieraj
drugiej kopii makiety. To próba przełączania kart, nie cofania, odświeżania
ani przywracania zamkniętej karty.

1. W makiecie przejdź odsyłaczem do **Tematów pomocy**. Rozwiń
   **Rozmiar czcionki (temat A)** klawiszem Enter. Następnie ustaw fokus
   na **Nawigacja klawiaturą (temat B)** przez Tab; nie aktywuj B.
   Zanotuj fragment adresu, obrys fokusu i stany obu tematów.
2. Przełącz się skrótem przeglądarki do pustej karty, potem wróć bez
   klikania makiety. Przed kolejnym Tabem zanotuj, czy fokus widać
   na B, w interfejsie przeglądarki, czy też jego miejsca nie da się
   ustalić. Podkreślony nagłówek `#tematy` sam nie potwierdza fokusu.
3. Naciśnij Tab raz i zapisz, gdzie pojawił się obrys. Jeżeli B nadal
   miało fokus, następną kontrolką dokumentu jest **Wróć na początek strony**.
   Jeżeli klawiatura porusza się po pasku przeglądarki, zapisz to
   osobno i wróć do dokumentu zgodnie z jej zwykłą obsługą. Nie traktuj
   wyników z dwóch różnych punktów startowych jako jednej kolejności.
4. Sprawdź, że samo przełączenie nie zmieniło adresu ani stanu A i B,
   a odsyłacz powrotny można nadal świadomie aktywować Enterem. Osobno
   zapisz, jeśli przeglądarka przeładowała kartę: taki przebieg nie
   jest dowodem zachowania fokusu w nadal otwartym dokumencie.

Zapisz nazwę i wersję przeglądarki, skrót przełączenia i położenie fokusu
przed przełączeniem, po powrocie i po pierwszym Tabie. W kodzie sprawdzono
cele odsyłaczy, kolejność i domyślne stany tematów oraz brak skryptu.
Próby w przeglądarce ani w aplikacji Android nie wykonywano.
