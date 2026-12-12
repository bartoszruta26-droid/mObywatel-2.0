<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: wejście z adresem nagłówka

Użyj [samodzielnej makiety](fixtures/neutral-help-accordion.html). Dla każdego
wiersza otwórz świeżą kartę i wklej adres makiety z podaną końcówką zamiast
klikać widoczny odsyłacz. To nie jest test Wstecz/Dalej ani przeładowania.

| Końcówka adresu | Co sprawdzić |
| --- | --- |
| `#tematy` | Cel wskazuje nagłówek **Tematy pomocy**, nie otwiera tematu A ani B. Przy krótkiej stronie nagłówek może być widoczny bez przewijania. |
| `#poczatek` | Cel wskazuje główny nagłówek **DEMO: neutralna pomoc**. Tematy zaczynają zwinięte. |
| `#nieistniejacy` | Nie ma pasującego nagłówka, ale zawartość i oba odsyłacze pozostają dostępne. Użycie **Przejdź do tematów** powinno prowadzić do poprawnego fragmentu. |

Zanotuj oddzielnie adres, widoczność nagłówka i faktyczny fokus pierwszego
elementu po użyciu **Tab**. Nie wnioskuj o fokusie z samego przewinięcia.
Podaj nazwę i wersję przeglądarki. Makieta definiuje nagłówki i odsyłacze
w HTML; scenariusz nie został wykonany w przeglądarce.
