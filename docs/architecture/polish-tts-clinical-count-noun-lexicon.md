<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Jawny słownik rzeczowników klinicznych dla polskiego TTS

## Cel

Etap rozszerza zachowawczą odmianę liczebników w polskim normalizatorze TTS o wybrane, często występujące nazwy struktur anatomicznych, materiału laboratoryjnego i zdarzeń klinicznych. Reguły są leksykalne: normalizator dopasowuje całą znaną formę rzeczownika, a nie wyprowadza rodzaju lub przypadku z samej końcówki.

Zmiana nie jest pełnym analizatorem morfosyntaktycznym i nie interpretuje znaczenia klinicznego liczby.

## Rodzaj żeński — przykładowe klasy

Dodano formy mianownika liczby pojedynczej i mnogiej oraz dopełniacza liczby mnogiej dla m.in.:

- nerka — nerki — nerek;
- wątroba — wątroby — wątrób;
- śledziona — śledziony — śledzion;
- tętnica — tętnice — tętnic;
- żyła — żyły — żył;
- komórka — komórki — komórek;
- tkanka — tkanki — tkanek;
- kość — kości — kości;
- kończyna — kończyny — kończyn;
- rana — rany — ran;
- blizna — blizny — blizn;
- próbka — próbki — próbek;
- komora — komory — komór;
- jama — jamy — jam;
- chrząstka — chrząstki — chrząstek;
- płytka — płytki — płytek;
- błona — błony — błon;
- siatkówka — siatkówki — siatkówek;
- macica — macice — macic;
- trzustka — trzustki — trzustek.

Jawne formy dopełniacza liczby pojedynczej pozwalają na przykład:
- „1 nerki” → „jednej nerki”;
- „1 tętnicy” → „jednej tętnicy”;
- „1 komórki” → „jednej komórki”.

Tam, gdzie forma powierzchniowa jest równocześnie zgodną formą mianownika liczby mnogiej, reguły liczebników 2–4 oraz 5+ pozostają rozdzielone:
- „2 nerki” → „dwie nerki”;
- „5 nerek” → „pięć nerek”;
- „2 kości” → „dwie kości”;
- „5 kości” → „pięć kości”.

## Rodzaj nijaki — wybrane terminy kliniczne

Dodano jawne formy dla m.in.:
- stężenie — stężenia — stężeń;
- ciśnienie — ciśnienia — ciśnień;
- złamanie — złamania — złamań;
- zakażenie — zakażenia — zakażeń;
- zapalenie — zapalenia — zapaleń;
- uszkodzenie — uszkodzenia — uszkodzeń;
- krwawienie — krwawienia — krwawień;
- znieczulenie — znieczulenia — znieczuleń;
- podanie — podania — podań;
- wkłucie — wkłucia — wkłuć;
- stłuczenie — stłuczenia — stłuczeń;
- przemieszczenie — przemieszczenia — przemieszczeń;
- powikłanie — powikłania — powikłań;
- zwężenie — zwężenia — zwężeń;
- wstrzyknięcie — wstrzyknięcia — wstrzyknięć;
- przetoczenie — przetoczenia — przetoczeń;
- przeszczepienie — przeszczepienia — przeszczepień.

Przykłady:
- „1 stężenia” → „jednego stężenia”;
- „2 stężenia” → „dwa stężenia”;
- „5 stężeń” → „pięć stężeń”;
- „1 wkłucia” → „jednego wkłucia”;
- „2 wkłucia” → „dwa wkłucia”;
- „5 wkłuć” → „pięć wkłuć”.

## Ochrona przypadków nieobsługiwanych

Dla dodanych klas zapisano również wybrane jawne formy celownika, narzędnika i miejscownika jako konteksty chronione. Przykładowo „2 nerce”, „2 nerkom”, „2 ciśnieniu”, „2 wkłuciem”, „2 tętnicą” i „2 wątrobie” pozostają numeryczne.

Słowniki ochronne nie są deklaracją kompletnej odmiany wszystkich rzeczowników. Forma, której nie rozpoznano jednoznacznie, nie otrzymuje zgadywanej odmiany. Zachowane zostają cyfry.

## Liczebniki złożone

W istniejącej regule liczebników złożonych końcówka żeńska jest stosowana tylko dla jawnej klasy rzeczowników i końcowej cyfry 2 poza zakresem 12–14. Nowe słowniki rozszerzają tę samą kontrolowaną regułę:
- „22 nerki” → „dwadzieścia dwie nerki”;
- „25 nerek” → „dwadzieścia pięć nerek”;
- „22 stężenia” → „dwadzieścia dwa stężenia”;
- „25 stężeń” → „dwadzieścia pięć stężeń”.

Nie zmienia się zapis cyfr w datach, godzinach, zakresach, wartościach dziesiętnych ani przy jednostkach objętych wcześniejszą ochroną.

## Mapowanie źródłowe

Rozwinięcie liczebnika nadal mapuje się na dokładny źródłowy zakres cyfry. Testy obejmują tekst z emoji przed liczbą, aby potwierdzić indeksowanie UTF-16 po znaku spoza BMP. Nie zmieniono kontraktu mapowania na indeksy punktów kodowych lub bajtów UTF-8.

## Testy

Dodano regresje dla:
- żeńskich nazw anatomicznych i form dopełniacza liczby pojedynczej;
- zgodnych form mianownika liczby mnogiej i dopełniacza liczby mnogiej;
- nijakich terminów laboratoryjnych i klinicznych;
- liczebników złożonych 22 i 25;
- zachowania cyfr w wybranych przypadkach zależnych;
- dokładnego mapowania UTF-16 po emoji.

## Ograniczenia kliniczne i wdrożeniowe

Normalizator zmienia wyłącznie tekst przeznaczony do odczytu. Nie waliduje dawki, jednostki, rozpoznania, wyniku badania ani zalecenia. W razie niejednoznaczności pozostawia zapis cyfrowy. Poprawność leksykalna i gramatyczna tej zamkniętej listy wymaga niezależnej recenzji językowej; jakość głosu i kompatybilność z silnikiem TTS wymagają osobnych testów odsłuchowych i urządzeniowych.
