<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Kontakty pocztowe: wyszukiwanie tekstowe a wybór grupy

Użyj pustego profilu testowego i nie łącz go z książką Androida, CardDAV, Nextcloud ani prawdziwą skrzynką. Dodaj trzy fikcyjne kontakty: **Próba A** w grupie **Praca**, **Próba B** w grupie **Pracami testowe**, **Próba C** bez grupy. Jeśli potrzebny jest e-mail, użyj różnych adresów w domenie `example.invalid`. Niczego nie wysyłaj.

| Czynność | Oczekiwany wynik |
| --- | --- |
| Wpisz `praca` w **Szukaj kontaktu lub grupy**, bez wybranej grupy. | Widoczne A i B, bo wyszukiwanie obejmuje fragment nazwy grupy. |
| Zostaw zapytanie, wybierz dokładną grupę **Pracami testowe**. | Widoczne tylko B, bo kryteria działają łącznie. |
| Zostaw zapytanie, wybierz dokładną grupę **Praca**. | Widoczne tylko A. |
| Naciśnij **Wyczyść filtry**. | Znika zapytanie, wraca wybór wszystkich grup i widać trzy pozycje. Zapisane członkostwa pozostają bez zmian. |

Zanotuj etykietę aktywnej grupy, licznik oraz widoczne pozycje osobno. Sam licznik „1 z 3” nie odróżnia A od B. [Kod filtra](../../obywatel-android/app/src/main/java/pl/gov/obywatel/android/MailContactFilters.kt) i [testy jednostkowe](../../obywatel-android/app/src/test/java/pl/gov/obywatel/android/MailContactFiltersTest.kt) są punktem odniesienia; sama karta nie jest wynikiem próby na Androidzie.
