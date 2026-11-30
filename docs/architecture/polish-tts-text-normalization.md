// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Polski normalizator tekstu TTS — etap TTS-01C

## Cel

Etap rozszerza deterministyczny normalizator o ograniczoną listę jednostek miar, rozwijanych wyłącznie wtedy, gdy bezpośrednio poprzedza je wartość liczbowa. Zachowane jest mapowanie UTF-16 tekstu wynikowego do dokładnego zakresu tekstu źródłowego.

## Zasady

- Reguły mają jawny wykaz; nie korzystają z sieci ani modelu językowego.
- Wartość liczbowa i występujące po niej odstępy pozostają niezmienione.
- Rozwinięta nazwa jednostki mapuje się wyłącznie do źródłowego tokenu jednostki, a nie do liczby.
- Dla liczb całkowitych stosowane są jawne reguły polskiej odmiany: 1, końcówki 2–4 z wyłączeniem 12–14 oraz pozostałe liczebniki.
- Wartości dziesiętne otrzymują formę dopełniacza liczby pojedynczej.
- Nieznane jednostki, samodzielne symbole, daty, adresy, nazwy leków i zapis chemiczny pozostają bez zmian.
- Token jednostki nie jest rozwijany, jeżeli bezpośrednio po skrócie występuje litera, cyfra lub podkreślenie; zapobiega to częściowemu dopasowaniu identyfikatorów alfanumerycznych.
- Rozwinięcie nie oznacza walidacji klinicznej ani interpretacji dawki.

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

Testy JVM obejmują liczebniki 1, 2–4, 5+, wyjątki 12–14, liczby złożone kończące się na 1–4 (np. 21, 22, 24, 101, 102 i 121), wartości dziesiętne, jednostki kliniczne i długości, nieznane jednostki, brak kontekstu liczbowego, mapowanie źródłowe oraz regresję reguł skrótów i UTF-16.

## Ograniczenia

Nie rozwijamy jeszcze liczb na słowa, dat, godzin, adresów, ułamków, zakresów dawek ani złożonych jednostek typu mg/kg/dobę. Zapis mg/dl jest częściowo rozwijany wyłącznie przez regułę mg, a pozostały sufiks pozostaje dosłowny. Przed zastosowaniem w dokumentacji klinicznej wymagane są dodatkowe testy językowe i przegląd ekspercki. Nie dodano runtime syntezy, wag głosu ani odtwarzania audio.
