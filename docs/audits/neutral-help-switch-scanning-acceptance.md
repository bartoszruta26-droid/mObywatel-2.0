<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: nawigacja przełącznikiem

Otwórz [lokalne demo](fixtures/neutral-help-accordion.html) w przeglądarce
z już skonfigurowanym sterowaniem przełącznikiem. Wybierz, o ile narzędzie
to udostępnia, skanowanie elementów zamiast skanowania punktów ekranu.
Nie zmieniaj globalnych ustawień dostępności na cudzym urządzeniu.
Jeśli masz tylko klawiaturę, użyj [próby klawiaturowej](neutral-help-disclosure-keyboard-acceptance.md)
i oznacz skanowanie jako **niesprawdzone**.

1. Przeprowadź jeden pełny cykl skanowania bez aktywowania żadnego elementu.
   Zapisz, czy narzędzie umożliwia wskazanie obu odsyłaczy oraz obu tytułów
   tematów. Jeśli używa grup, wejdź do właściwej grupy, zanim zapiszesz
   brak kontrolki. Samo wskazywanie nie powinno rozwijać tematów.
2. Wskaż **Przejdź do tematów** i aktywuj go przełącznikiem. Osobno zapisz,
   czy strona trafiła do nagłówka **Tematy pomocy** oraz od czego narzędzie
   wznowiło skanowanie. Zaznaczenie skanera nie jest tym samym co fokus DOM.
3. Aktywuj **Rozmiar czcionki (temat A)**, potem **Nawigacja klawiaturą
   (temat B)**. Sprawdź, czy właściwy temat zareagował dokładnie raz na
   naciśnięcie. Jeżeli oba tematy zostają otwarte, odnotuj to oddzielnie
   jako [zachowanie grupowania](neutral-help-disclosure-compatibility.md),
   nie jako brak aktywacji.
4. Odnajdź i aktywuj **Wróć na początek strony**. Zapisz, czy można
   wrócić i ponownie dosięgnąć odsyłacza do tematów bez użycia myszy.

W raporcie podaj przeglądarkę, narzędzie skanujące, tryb (ręczny lub
automatyczny), pierwszy pominięty element i wynik jego aktywacji, jeśli
udało się go wskazać. Nie zaliczaj próby na podstawie samego podświetlenia
ani na podstawie naciśnięć Tab i Enter. To scenariusz do wykonania, a nie
potwierdzenie odbioru z przełącznikiem, czytnikiem ani w aplikacji.
