<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: skopiowanie adresu odsyłacza bez nawigacji

Użyj wyłącznie [lokalnej makiety Pomocy](fixtures/neutral-help-accordion.html).
Celem jest sprawdzenie adresu faktycznie skopiowanego przez przeglądarkę,
a nie wklejanie ręcznie zbudowanego fragmentu. Nie publikuj lokalnej ścieżki
ani nie używaj prawdziwych dokumentów.

1. W świeżej kopii makiety rozwiń temat **A**. Zapisz bieżący fragment
   adresu i stan obu tematów. Przejdź do odsyłacza **Przejdź do tematów**
   klawiaturą, bez aktywowania go.
2. Otwórz menu kontekstowe odsyłacza metodą dostępną w tej przeglądarce
   i wybierz **Kopiuj adres odsyłacza**, nie **Otwórz** ani kopiowanie
   zaznaczonego tekstu. Sprawdź, czy karta źródłowa nie zmieniła adresu
   ani stanu A. Zanotuj, gdzie po zamknięciu menu pojawia się widoczny
   fokus po pierwszym Tab; przeglądarka może trzymać go poza dokumentem.
3. Wklej skopiowany adres do tymczasowego lokalnego pola tekstowego
   i sprawdź, czy jego końcówka to `#tematy`, nie podpis odsyłacza ani
   fragment z bieżącego paska adresu. Jeżeli przeglądarka udostępnia tylko
   kopiowanie przez menu wskaźnikowe, zapisz to osobno.
4. Powtórz dla **Wróć na początek strony**. Skopiowany adres ma kończyć
   się na `#poczatek`, a temat A nadal pozostaje otwarty. Dopiero
   jako kontrolę użyj Enter na tym odsyłaczu: w tym przypadku zmiana
   bieżącego fragmentu jest oczekiwana.

Zanotuj przeglądarkę i metodę kopiowania. Gdy przeglądarka blokuje
kopiowanie lokalnego adresu, oznacz metodę jako niedostępną. To nie jest
[wejście z ręcznie podanym adresem](neutral-help-direct-link-acceptance.md)
ani [otwarcie odsyłacza w drugiej karcie](neutral-help-second-tab-state-acceptance.md).

**Status:** odsyłacze i cele sprawdzono w HTML. Nie wykonywano kopiowania
schowka, próby klawiaturą ani próby w aplikacji Android.
