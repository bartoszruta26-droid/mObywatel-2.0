<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Publiczne źródła ONZ — etap 4

Źródła: https://uhri.ohchr.org/assets/our-data-api ; https://refugeedata.unhcr.org/en/documentation/technical-reference/api/ .

Dodano bezpośredni odsyłacz do danych OHCHR oraz dokumentacji UNHCR i lokalne filtry kraju, okresu, typu populacji i brakujących wartości. Wyniki pozostają ograniczone do wybranej strony; brak sumowania, przeliczania jednostek lub pobierania kolejnych stron. Liczba widocznych rekordów nie stanowi wielkości populacji. OHCHR udostępnia pełny JSON/Excel, ale nie potwierdzono dokładnego schematu rekordów; import pełnego zbioru pozostaje otwarty. Do przyszłego importu ustalić wersję, rozmiar, warunki ponownego użycia i oficjalny schemat. Nie pobierać automatycznie całego zbioru.

W iteracji dodano dziesięć testów JVM i dwa testy Compose. Nie deklarować ich zaliczenia przed CI.
