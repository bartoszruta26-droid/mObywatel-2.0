<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: wskazanie i aktywacja przy eksploracji dotykiem

Otwórz lokalnie [samodzielne demo](fixtures/neutral-help-accordion.html)
w przeglądarce z już włączonym czytnikiem obsługującym eksplorację
dotykiem. To inna próba niż zwykłe stuknięcie poza literami. Nie zmieniaj
gestów czytnika ani nie używaj emulacji dotyku za dowód jego działania.

1. Na początku oba tematy mają być zwinięte. Przesuń palec na tytuł
   **Rozmiar czcionki (temat A)**, aby go wskazać bez aktywacji. Zanotuj
   zapowiedzianą nazwę i stan. Sprawdź, czy samo wskazanie nie rozwinęło
   tematu ani nie zmieniło adresu.
2. Użyj gestu aktywacji właściwego dla czytnika. Sprawdź, czy A zmienił
   stan raz. Wskaż B bez aktywacji i sprawdź, czy A nadal jest otwarty.
   Potem aktywuj B. Zanotuj oddzielnie stan A: automatyczne grupowanie
   nie jest tym samym co prawidłowe rozpoznanie gestu.
3. Wskaż **Wróć na początek strony** i zanotuj, czy adres zmienia się
   dopiero po aktywacji, a nie od samego wskazania. Po powrocie do
   nagłówka spróbuj ponownie wskazać **Przejdź do tematów**, bez
   przełączania na obsługę myszą albo Tabem.

Zapisz wersje przeglądarki i czytnika, użyty sposób aktywacji oraz osobno:
co odczytano, czy strona się przesunęła i co rzeczywiście zmieniło stan.
Jeśli czytnik nie potrafi wskazać kontrolki, odnotuj to oddzielnie od
błędu jej aktywacji. Nie wnioskuj o fokusie klawiatury z położenia
wskaźnika czytnika.

W kodzie potwierdzono nazwy czterech natywnych kontrolek i brak lokalnego
skryptu przechwytującego gesty. Próba dotykowa oraz próba z czytnikiem
pozostają niewykonane. To nie jest scenariusz aplikacji Android.
