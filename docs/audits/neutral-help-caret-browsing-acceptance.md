<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: kursor tekstowy a fokus kontrolki

Zakres: [samodzielne demo Pomocy](fixtures/neutral-help-accordion.html). Ta
próba dotyczy wbudowanego trybu przeglądania z kursorem tekstowym, nie
trybu czytania czytnika ekranu. Nie wymaga konta ani aplikacji.

1. W lokalnym profilu testowym otwórz temat A klawiszem Enter przy fokusie
   na tytule. Zanotuj: temat otwarty i widoczny obrys tytułu.
2. Jeśli przeglądarka ma tryb przeglądania kursorem, włącz go zgodnie z jej
   ustawieniami. Umieść widoczny kursor wewnątrz fikcyjnego akapitu tematu A.
   Jeśli nie można umieścić kursora w tekście, wpisz „tryb niedostępny”
   zamiast przypisywać błąd makiecie.
3. Użyj strzałek w lewo i w prawo. Zanotuj oddzielnie położenie kursora,
   ewentualny obrys fokusu i stan obu tematów. Otwarty temat nie powinien się
   zwinąć tylko dlatego, że kursor porusza się w akapicie. Samo przewinięcie
   nie dowodzi zmiany fokusu. Nie wymagaj identycznej trasy kursora we
   wszystkich przeglądarkach.
4. Wyłącz tryb kursora i przywróć ustawienie użyte przed próbą.
   Tabem lub Shift+Tabem doprowadź fokus do tytułu A. Dopiero wtedy wykonaj
   kontrolne przełączenie tematu klawiszem Enter. Jeśli nie widać fokusu
   na tytule, zanotuj to osobno i nie traktuj Entera jako zweryfikowanej
   aktywacji.

Sprawdzenie statyczne potwierdziło osobne akapity poza natywnymi
kontrolkami `summary` oraz brak własnej obsługi klawiszy w pliku DEMO.
Próba kursora i klawiatury w przeglądarce: **NIEWYKONANA**.
