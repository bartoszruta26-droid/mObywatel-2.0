// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Polski normalizator tekstu TTS — etap TTS-01D

## Cel

Etap rozszerza deterministyczny normalizator o ograniczoną listę jednostek miar oraz odczyt wybranych liczb całkowitych w zwykłym tekście. Zachowane jest mapowanie UTF-16 tekstu wynikowego do dokładnego zakresu tekstu źródłowego.

## Zasady

- Reguły mają jawny wykaz; nie korzystają z sieci ani modelu językowego.
- Wartość liczbowa i występujące po niej odstępy pozostają niezmienione.
- Rozwinięta nazwa jednostki mapuje się wyłącznie do źródłowego tokenu jednostki, a nie do liczby.
- Dla liczb całkowitych stosowane są jawne reguły polskiej odmiany: 1, końcówki 2–4 z wyłączeniem 12–14 oraz pozostałe liczebniki.
- Wartości dziesiętne otrzymują formę dopełniacza liczby pojedynczej.
- Nieznane jednostki, samodzielne symbole, nazwy leków i zapis chemiczny pozostają bez zmian. Daty i godziny w rozpoznawalnych zapisach liczbowych są chronione przed częściową zamianą.
- Token jednostki nie jest rozwijany, jeżeli bezpośrednio po skrócie występuje litera, cyfra lub podkreślenie; zapobiega to częściowemu dopasowaniu identyfikatorów alfanumerycznych.
- Liczba przed rozpoznaną jednostką, adresem ulicznym lub nieobsługiwanym krótkim tokenem jednostkopodobnym pozostaje zapisana cyframi. Dla krótkich słów liczebnikowych używana jest jawna lista wyjątków (np. „dni”, „lat”); nie jest to pełna analiza składniowa.
- Samodzielne liczby całkowite od 0 do 9999 mogą być odczytywane słownie w podstawowej formie liczebnika głównego rodzaju męskiego. Liczba poprzedzająca rozpoznaną jednostkę miary pozostaje cyframi.
- Rozwinięcie nie oznacza walidacji klinicznej ani interpretacji dawki.

## Odczyt liczb całkowitych

Przykłady: 0 → zero, 7 → siedem, 19 → dziewiętnaście, 42 → czterdzieści dwa, 101 → sto jeden, 2000 → dwa tysiące, 9999 → dziewięć tysięcy dziewięćset dziewięćdziesiąt dziewięć. Rozwinięcie liczby mapuje się do dokładnego zakresu cyfr źródłowych.

Reguła jest celowo ograniczona do podstawowej formy liczebnika głównego rodzaju męskiego. Nie uwzględnia jeszcze rodzaju gramatycznego rzeczownika, przypadków, liczebników porządkowych ani odmiany liczebnika w zdaniu.

## Ograniczona odmiana rodzaju żeńskiego

Etap TTS-01E dodaje jawne formy „jedna” i „dwie” wyłącznie przed niewielką, kontrolowaną listą rzeczowników rodzaju żeńskiego (m.in. osoba, kobieta, godzina, minuta, sekunda, tabletka, kapsułka, dawka, kropla, łyżka, szklanka, strona, grupa i jednostka). Formy „trzy” i „cztery” pozostają niezmienione, ponieważ mają tę samą postać w rodzaju męskim i żeńskim.

Reguła jest leksykalna, a nie pełnoskładniowa: nie odmienia liczebników złożonych, nie rozpoznaje przypadków zależnych, rodzaju nijakiego ani rzeczowników spoza listy. Nieznane konteksty nie są automatycznie zgadywane. Przykłady: „1 osoba” → „jedna osoba”, „2 osoby” → „dwie osoby”, „3 godziny” → „trzy godziny”. Przed użyciem w odczycie klinicznym wymagane jest rozszerzenie słownika i przegląd językowy.

## Ograniczona odmiana rodzaju nijakiego

Etap TTS-01F dodaje jawne formy „jedno” i „dwa” przed kontrolowaną listą rzeczowników rodzaju nijakiego, których formy mianownika liczby pojedynczej i mnogiej pozwalają na jednoznaczne użycie tych liczebników (m.in. badanie/badania, miejsce/miejsca, okno/okna, zalecenie/zalecenia, ćwiczenie/ćwiczenia, pytanie/pytania, zadanie/zadania i urządzenie/urządzenia).

Reguła działa wyłącznie dla wartości 1 i 2 oraz rzeczowników z listy. Nie obejmuje konstrukcji zbiorowych (np. „dwoje dzieci”), przypadków zależnych, liczebników złożonych ani nieznanych rzeczowników. Nie jest pełną analizą morfosyntaktyczną. Przykłady: „1 badanie” → „jedno badanie”, „2 badania” → „dwa badania”. Wymagany jest przegląd językowy przed zastosowaniem w odczycie klinicznym.

## Obsługiwane jednostki

| Zapis | Odczyt podstawowy |
|---|---|
| mg | miligram |
| mcg, µg, μg | mikrogram |
| g | gram |
| kg | kilogram |
| ml | mililitr |
| l | litr |
| cm | centymetr |
| mm | milimetr |
| mmHg | milimetr słupa rtęci |
| °C | stopień Celsjusza |

Odmiana zależy od wartości liczbowej. Przykłady: 1 mg → 1 miligram, 2 mg → 2 miligramy, 5 mg → 5 miligramów, 21 mg → 21 miligramów, 22 mg → 22 miligramy, 1,5 mg → 1,5 miligramu.

## Integracja i mapowanie

Rozwinięcie jednostki mapuje się do zakresu tokenu jednostki; liczba i odstępy zachowują mapowania jeden do jednego. Synchronizacja podświetlania może wskazać jednostkę źródłową bez obejmowania liczby.

## Testy

Testy JVM obejmują liczebniki 1, 2–4, 5+, wyjątki 12–14, liczby złożone kończące się na 1–4 (np. 21, 22, 24, 101, 102 i 121), odczyt liczb całkowitych 0–9999, zachowanie dat, wartości dziesiętnych, proporcji i godzin, ochronę liczb przy jednostkach, jednostki kliniczne i długości, nieznane jednostki, mapowanie źródłowe oraz regresję reguł skrótów i UTF-16.

## Ograniczenia

Nie rozwijamy jeszcze dat, godzin, ułamków, zakresów dawek ani złożonych jednostek typu mg/kg/dobę. Adresy nie są rozpoznawane jako struktura; ich liczby mogą zostać odczytane jak zwykłe liczebniki, dlatego ten etap nie jest przeznaczony do bezpośredniego odczytu danych adresowych. Liczby poza zakresem 0–9999 pozostają cyframi. Daty, godziny, zapisy dziesiętne i proporcje pozostają bez zmian. Odczyt liczby w rodzaju żeńskim lub nijakim, w przypadkach zależnych oraz w liczebnikach porządkowych wymaga odrębnej, kontekstowej reguły. Zapis mg/dl jest częściowo rozwijany wyłącznie przez regułę mg, a pozostały sufiks pozostaje dosłowny. Przed zastosowaniem w dokumentacji klinicznej wymagane są dodatkowe testy językowe i przegląd ekspercki. Nie dodano runtime syntezy, wag głosu ani odtwarzania audio.
