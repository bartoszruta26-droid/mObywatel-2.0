<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Publiczne źródła ONZ — etap 2

- ODS: bezpieczne linki do oficjalnego hosta według symbolu, konserwatywny podzbiór składni, wybór jednego z sześciu języków.
- UNHCR: dekoder pojedynczej strony danych z lokalnego pliku zgodnego z udokumentowanym JSON PopStatsOfficial, zachowanie jednostki, mnożnika i brakujących wartości, bez sumowania.
- Panel Compose: filtrowanie kategorii, wejście symbolu ODS, lokalny podgląd strony statystyk; bez nawigacji głównej i bez wczytywania pliku z urządzenia na tym etapie.
- Dokumentacja: https://docs.un.org/ ; https://refugeedata.unhcr.org/en/documentation/technical-reference/api/ ; https://www.unhcr.org/terms-use-datasets .
- Warunki UNHCR nie przewidują używania publicznego API jako backendu produkcyjnego aplikacji dla osób trzecich bez kontaktu z UNHCR. Nie zaimplementowano automatycznych wywołań, pobierania w tle ani paginacji sieciowej.
- 18 nowych przypadków JUnit. Wszystkie dane w testach są syntetyczne. Plik importowany nie jest automatycznie uznawany za autentyczny.
