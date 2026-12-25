<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: odbiór sterowania głosem na podstawie etykiet

**Stan: NOT RUN.** Sprawdzono w źródle cztery widoczne etykiety i oba cele
odsyłaczy. Nie wykonano rozpoznawania mowy ani próby w przeglądarce.

Otwórz lokalnie [samodzielną makietę](fixtures/neutral-help-accordion.html).
Użyj już dostępnego **lokalnego** sterowania głosem obsługującego polski i
znaczniki HTML przeglądarki. Nie włączaj wysyłania próbek głosu ani nie nagrywaj
dźwięku. Jeśli takiego trybu nie ma, oznacz próbę jako NOT RUN.

| Widoczna etykieta | Oczekiwany wynik aktywacji po nazwie |
| --- | --- |
| Przejdź do tematów | Adres wskazuje fragment `#tematy`, a nagłówek tematów jest widoczny. |
| Rozmiar czcionki (temat A) | Pierwsza sekcja zmienia stan raz, bez przejścia do innego fragmentu. |
| Nawigacja klawiaturą (temat B) | Druga sekcja zmienia stan raz. Zapisz osobno, czy przeglądarka zamyka poprzednią sekcję w tej samej grupie. |
| Wróć na początek strony | Adres wskazuje `#poczatek`, a główny nagłówek jest widoczny. |

Użyj składni aktywacji po nazwie właściwej dla lokalnego narzędzia. Nie używaj
siatki numerowanej, współrzędnych ani klawiatury jako dowodu zaliczenia tej
próby. Zapisz osobno przypadki: nazwa została rozpoznana, ale wybrano złą
kontrolkę; narzędzie nie rozpoznało polskiej nazwy; makieta zareagowała
nieprawidłowo po trafnej aktywacji. Nie wnioskuj z tej próby o fokusie
klawiatury ani o odczycie przez czytnik ekranu.

Podstawa: [W3C, WCAG 2.2: Label in Name (2.5.3)](https://www.w3.org/WAI/WCAG22/Understanding/label-in-name.html).
