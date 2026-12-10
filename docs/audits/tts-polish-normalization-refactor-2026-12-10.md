<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# REF-05e — modularizacja polskiej normalizacji TTS

Baza: `a60494120ca10723c2f9f6cbfba066c6d448f2b1`. Gałąź: `refactor/tts-polish-normalization-domains-20261210`.

Wydzielono publiczne modele mapowania tekstu UTF-16 i wynik normalizacji do TtsTextNormalizationModels.kt oraz zamknięty słownik rzeczowników liczebnikowych do TtsPolishCountNounLexicon.kt. Zachowano nazwy klas, pakiet, sygnatury i algorytm normalizacji. Słownik obejmuje 25 dotychczasowych deklaracji; 22 używane przez normalizator są dostępne w wewnętrznym obiekcie, trzy pozostają prywatne. Nie zmieniono zawartości słownika, zakresu odmiany, reguł zachowawczych, mapowania ani interpretacji tekstu medycznego.

Liczba linii (wliczając końcowy pusty wiersz): normalizator 1231 → 883, modele 72, słownik 310. To modularizacja, nie zmierzony zysk wydajności. Dodano test ponownej normalizacji tekstu zawierającego odmianę liczebników i znak spoza BMP, sprawdzający wynik oraz mapowania.

## Kolejka
- REF-05e-01: wydzielenie modeli i słownika — kod na gałęzi, oczekuje na CI.
- REF-05e-02: wydzielenie obsługi dat, godzin i jednostek po odbiorze aktualnego zakresu.
- REF-05e-03: oddzielenie silników ASR/TTS od konfiguracji i UI.
- REF-05e-04: porównanie wydajności i jakości wymowy na fizycznym urządzeniu; bez deklarowania zysku bez pomiarów.
- NAV i pozostałe REF: rozliczyć #412–415, potem połączyć statusy z nadrzędnym JSON i MD. Nie nadpisano plików roadmapy modyfikowanych równolegle.

Context7: dokumentacja Kotlin, organizacja plików i zakres widoczności. Superpowers: planowanie. Replit: brak pasującego projektu. Nie wykonano lokalnego Gradle ani pełnego cyklu RED/GREEN; nie zmieniono silnika, uprawnień, funkcji klinicznych ani głównego okna. Wymagany odbiór CI.
