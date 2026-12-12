<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: nagłówek wskazany adresem a fokus

Otwórz [samodzielne DEMO](fixtures/neutral-help-accordion.html).
Rozróżnij dwa sygnały: podkreślenie celu odsyłacza i obrys klawiatury.

1. Przejdź do **Tematów pomocy**, tak aby adres kończył się `#tematy`.
   Zapisz, czy nagłówek ma podkreślenie. Samo podkreślenie nie oznacza
   jeszcze, że nagłówek ma fokus.
2. Przejdź klawiaturą do pierwszej kontrolki tematu. Sprawdź, czy obrys
   wskazuje kontrolkę, a podkreślenie nadal wskazuje nagłówek. Otwórz
   temat bez zmiany fragmentu adresu.
3. Powtórz w jasnym i ciemnym wyglądzie. Oddziel widoczność obu sygnałów
   od położenia fokusu; zapisz wersję przeglądarki i wynik.

CSS makiety rozdziela `:target` i `:focus-visible`. Oceniono źródło,
nie renderowanie. Próba nie dotyczy aplikacji Android.
