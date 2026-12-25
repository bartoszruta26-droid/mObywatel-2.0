<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: język podczas czytania

Dotyczy wyłącznie [lokalnego prototypu](fixtures/neutral-help-accordion.html). Kontrola pliku potwierdziła deklarację `lang="pl"` dla dokumentu, brak lokalnych nadpisań języka oraz dwa tytuły tematów i dwa przykładowe akapity. Jej wynik nie potwierdza wymowy ani zachowania czytnika.

## Próba ręczna: jeszcze niewykonana

1. W samodzielnym czytniku ekranu ustaw język podstawowy inny niż polski. Włącz automatyczne rozpoznawanie języka, jeśli funkcja jest dostępna, i upewnij się, że syntezator oferuje polski głos. Zapisz te warunki przed próbą.
2. Otwórz lokalny plik w przeglądarce. Odczytaj nagłówek „Tematy pomocy”, a potem tytuł „Rozmiar czcionki (temat A)”. Rozwiń temat i przejdź w trybie czytania do zdania „Przykładowy tekst o ustawieniu rozmiaru czcionki.”.
3. Przejdź do tematu B. Odczytaj „Nawigacja klawiaturą (temat B)” i po rozwinięciu zdanie „Przykładowy tekst o przechodzeniu między elementami.”. Sprawdź, czy samo przejście między tytułem a akapitem nie zmienia języka.
4. Odnotuj osobno język tekstu dokumentu oraz ewentualnie inne brzmienie komunikatów samego czytnika, np. „rozwinięty”. Słowa interfejsu czytnika nie są treścią strony.
5. Powtórz z wyłączonym automatycznym przełączaniem jako próbę kontrolną, jeśli to możliwe. Brak polskiego głosu albo brak przełączania w tym trybie oznacz jako ograniczenie środowiska, nie błąd pliku. Zapisz wersje przeglądarki, czytnika i syntezatora oraz faktycznie usłyszany wynik.

Nie uruchamiano przeglądarki ani czytnika. Nie oceniano aplikacji Android ani nie budowano APK.
