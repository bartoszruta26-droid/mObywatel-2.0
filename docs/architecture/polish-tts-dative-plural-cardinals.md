<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Zachowawcza odmiana liczebników w celowniku liczby mnogiej

## Cel i granice

Ten etap dodaje deterministyczny odczyt wybranych konstrukcji z rzeczownikiem w celowniku liczby mnogiej. Reguła opiera się na zamkniętym słowniku całych form rzeczownikowych oraz odmianie liczebnika w celowniku. Nie próbuje ustalać przypadka z całego zdania i nie stosuje heurystyk opartych wyłącznie na końcówce wyrazu.

## Zakres liczebnika

Obsługiwane są wartości od 2 do 999. Odczyt jest dozwolony, gdy ostatni składnik liczebnika ma rozpoznaną formę celownika:
- 2–9: **dwóm**, **trzem**, **czterem**, **pięciu**, **sześciu**, **siedmiu**, **ośmiu**, **dziewięciu**;
- 10–19: **dziesięciu**, **jedenastu**, **dwunastu**, **trzynastu**, **czternastu**, **piętnastu**, **szesnastu**, **siedemnastu**, **osiemnastu**, **dziewiętnastu**;
- dziesiątki: **dwudziestu**, **trzydziestu**, **czterdziestu**, **pięćdziesięciu**, **sześćdziesięciu**, **siedemdziesięciu**, **osiemdziesięciu**, **dziewięćdziesięciu**;
- setki: **stu**, **dwustu**, **trzystu**, **czterystu**, **pięciuset**, **sześciuset**, **siedmiuset**, **ośmiuset**, **dziewięciuset**.

W liczebnikach wielowyrazowych odmiana obejmuje rozpoznane składniki, np.:
- **22 pacjentom** → **dwudziestu dwóm pacjentom**;
- **25 lekarzom** → **dwudziestu pięciu lekarzom**;
- **104 badaniom** → **stu czterem badaniom**;
- **122 badaniom** → **stu dwudziestu dwóm badaniom**;
- **222 pacjentom** → **dwustu dwudziestu dwóm pacjentom**.

Wartości kończące się na 1 poza zakresem 11–19 pozostają zapisane cyframi, np. **21 osobom** i **101 badaniom**. Liczebniki przekraczające 999 również pozostają numeryczne, ponieważ odmiana członu „tysiąc” wymaga odrębnej analizy składniowej i przypadkowej.

## Zamknięty słownik rzeczowników

Słownik obejmuje jawne formy celownika liczby mnogiej, m.in.:

- formy żeńskie i nazwy jednostek: **osobom, kobietom, godzinom, minutom, sekundom, tabletkom, kapsułkom, dawkom, kroplom, łyżkom, szklankom, stronom, grupom, jednostkom, pacjentkom, lekarkom, pielęgniarkom, położnym, diagnostkom, terapeutkom, fizjoterapeutkom**;
- anatomię i materiał biologiczny: **nerkom, wątrobom, śledzionom, tętnicom, żyłom, komórkom, tkankom, kościom, kończynom, ranom, bliznom, próbkom, komorom, jamom, chrząstkom, płytkom, błonom, siatkówkom, macicom, trzustkom**;
- rzeczowniki nijakie i terminy kliniczne: **badaniom, miejscom, oknom, zaleceniom, ćwiczeniom, zdarzeniom, rozpoznaniom, świadczeniom, pytaniom, zadaniom, urządzeniom, stężeniom, ciśnieniom, złamaniom, zakażeniom, zapaleniom, uszkodzeniom, krwawieniom, znieczuleniom, podaniom, wkłuciom, stłuczeniom, przemieszczeniom, powikłaniom, zwężeniom, wstrzyknięciom, przetoczeniom, przeszczepieniom**;
- męskie nazwy osobowe: **pacjentom, lekarzom, terapeutom, fizjoterapeutom, ratownikom, pielęgniarzom, uczestnikom, pracownikom, opiekunom, chirurgom, diagnostom, farmaceutom, specjalistom, konsultantom, studentom, wolontariuszom, asystentom, rehabilitantom**.

Każde nowe hasło wymaga jawnego wpisu i testu. Formy nieujęte w słowniku pozostają cyframi.

## Konstrukcje wyłączone

- **dzieciom** pozostaje numeryczne: wymaga rozważenia liczebników zbiorowych, np. „dwojgu dzieciom”, których ten etap nie implementuje;
- formy przypadków innych niż celownik, np. narzędnik i miejscownik, pozostają numeryczne;
- liczby kończące się na 1 poza 11–19 pozostają numeryczne;
- liczby powyżej 999 pozostają numeryczne;
- daty, godziny, zakresy, identyfikatory, wartości dziesiętne i jednostki zachowują wcześniejsze reguły ochronne;
- normalizator nie interpretuje dawkowania, wyniku badania, rozpoznania ani zalecenia.

## Mapowanie źródłowe UTF-16

Cała rozwinięta forma liczebnika mapuje się na dokładny zakres źródłowych cyfr. Nie zmienia się kontrakt indeksowania UTF-16. Testy po znaku spoza BMP sprawdzają, że mapowanie wskazuje wyłącznie cyfry źródłowe, a nie przesunięcie wynikające z liczenia punktów kodowych.

## Testy regresyjne

Dodano testy dla:
- liczebników 2–9, 11–20 oraz wybranych liczb złożonych do 999;
- rodzaju żeńskiego, nijakiego i męskoosobowego;
- zachowania wartości kończących się na 1, liczb spoza zakresu i konstrukcji zbiorowych;
- zachowania innych przypadków zależnych;
- dokładnego mapowania źródłowego UTF-16 po emoji.

## Podstawa językowa

- Zintegrowana Platforma Edukacyjna, „Odmiana liczebnika i zaimka”: https://zpe.gov.pl/a/odmiana-liczebnika-i-zaimka/DoluLQfXb
- Instytut Języka Polskiego PAN, „Fleksja”: https://gramsem.ijppan.pl/hasla/fleksja/

Źródła opisują odmianę liczebników głównych i liczebników wielowyrazowych. Implementacja jest celowo węższa: obsługuje wyłącznie formy rzeczowników jawnie wymienione w słowniku i wartości do 999. Wymagana pozostaje recenzja językowa oraz odsłuch na docelowych silnikach TTS.

Słownik obejmuje również wyniki, pomiary, narządy, stawy i mięśnie w tym przypadku. Przykład odczytu: „przyjrzano się dwudziestu dwóm wynikom”. Zakres odmiany liczb pozostaje ograniczony do obsługiwanych wartości.
