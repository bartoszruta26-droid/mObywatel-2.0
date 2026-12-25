<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: widoczność fokusu po automatycznym przewinięciu Tabem

Otwórz lokalnie [samodzielne demo](fixtures/neutral-help-accordion.html).
Tym razem nie używaj klawiszy przewijania ani odsyłaczy do przeskakiwania
między nagłówkami. Sprawdź, co widzi użytkownik po samym przeniesieniu
fokusu do elementu, którego wcześniej nie było w kadrze.

1. Zmniejsz wysokość okna do rozmiaru, przy którym strona się przewija.
   Zapisz wysokość widoku i powiększenie, a potem nie zmieniaj ich do końca
   próby. Tabem dojdź do **Rozmiar czcionki (temat A)** i rozwiń go
   klawiszem **Enter**.
2. Przejdź pojedynczym Tabem do **Nawigacja klawiaturą (temat B)**, potem
   do **Wróć na początek strony**. Zapisz dla każdego kroku: czy kontrolka
   była wcześniej poza kadrem, czy widzisz jej nazwę i czy obrys fokusu
   jest widoczny. Nie aktywuj odsyłacza. Jeśli oba cele od początku były
   widoczne, zaznacz „nie sprawdzono automatycznego przewinięcia”.
3. Wróć przez **Shift+Tab** do tematu B, a potem A. Jeśli któryś cel wraca
   spoza kadru, zanotuj również ten przypadek. Sprawdź, czy temat A nadal
   jest otwarty, B pozostaje zwinięty, a fragment adresu się nie zmienił.

**Zapis wyniku:** kierunek, nazwa kontrolki, widoczność nazwy i obrysu,
stan tematów oraz przeglądarka z wersją. Nie oczekuj konkretnego położenia
kontrolki względem krawędzi okna. Przewinięcie może się różnić, ale fokus
powinien być widoczny bez ręcznego poprawiania położenia strony.

W źródle potwierdzono kolejność kontrolek, regułę `:focus-visible`
i margines przewijania. To nie jest wynik pomiaru w przeglądarce ani
test aplikacji Android.
