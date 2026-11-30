// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Polski normalizator tekstu TTS — etap TTS-01B

## Cel

Etap dodaje deterministyczne rozwijanie niewielkiej listy polskich skrótów o stabilnym, kontekstowo niezależnym odczycie. Wynik zawiera mapowanie zakresów UTF-16 tekstu wynikowego do dokładnych zakresów tekstu źródłowego.

## Zasady

- Zachowujemy nieznane skróty, nazwy własne, liczby, daty, jednostki i interpunkcję.
- Nie próbujemy odgadywać odmiany nazwisk, tytułów naukowych, jednostek ani terminologii medycznej.
- Reguły mają jawny wykaz i stałą kolejność; nie korzystają z sieci ani modelu językowego.
- Rozwinięcie skrótu mapuje całą frazę wynikową na cały zakres skrótu w źródle.
- Niezmienione fragmenty zachowują dokładne mapowanie UTF-16, także przy znakach spoza BMP.
- Niepoprawne pary surogatów są odrzucane.

## Aktualna lista reguł

| Skrót | Odczyt |
|---|---|
| m.in. | między innymi |
| np. | na przykład |
| tj. | to jest |
| tzn. | to znaczy |
| itd. | i tak dalej |
| itp. | i tym podobne |

Proste zachowanie wielkości liter obejmuje zapis małymi literami, zapis rozpoczynający się wielką literą oraz zapis wersalikami. Nie jest to pełna analiza fleksyjna ani gramatyczna.

## Integracja

Normalizator jest osobną warstwą domenową. Można przekazać jego wynik do `TtsTextSegmenter`, ale przy synchronizacji podświetlania należy zachować mapowania źródłowe z `TtsTextNormalizationResult`. Segmentacja tekstu wynikowego nie może być traktowana jako zakresy oryginalnego dokumentu bez złożenia mapowań.

## Testy

Testy JVM obejmują listę reguł, zachowanie nieznanych skrótów i danych liczbowych, polskie znaki, proste warianty wielkości liter, mapowanie fraz, UTF-16, granice tokenów i niepoprawne surogaty.

## Ograniczenia

To nie jest pełny normalizator języka polskiego. Odczyt liczb, dat, adresów, jednostek, symboli chemicznych, skrótów medycznych, nazw leków i odmiany zależnej od kontekstu wymaga osobnych modułów z regułami dziedzinowymi i niezależnymi testami. Nie dodano runtime syntezy, wag głosu ani funkcji odtwarzania audio.
