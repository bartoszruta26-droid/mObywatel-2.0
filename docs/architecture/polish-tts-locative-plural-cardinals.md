<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Zachowawcza odmiana liczebników w miejscowniku liczby mnogiej

## Cel i granice

Ten etap dodaje deterministyczny odczyt wybranych konstrukcji z rzeczownikiem w miejscowniku liczby mnogiej. Reguła korzysta z trzech zamkniętych słowników: rodzaju żeńskiego, nijakiego oraz nazw męskoosobowych. Nie rozpoznaje przypadka wyłącznie na podstawie końcówki i nie analizuje całego zdania.

## Zakres liczebnika

Obsługiwane są wartości 2–999, z wyłączeniem liczb kończących się na 1 poza zakresem 11–19. Wartości 1, 21, 101, 121 oraz powyżej 999 pozostają numeryczne, ponieważ etap nie implementuje jeszcze odmiany liczebnika z końcowym członem „jeden”, miejscownika liczby pojedynczej ani członu „tysiąc”.

Wybrane formy miejscownika:

- 2: **dwóch**;
- 3: **trzech**;
- 4: **czterech**;
- 5–9: **pięciu**, **sześciu**, **siedmiu**, **ośmiu**, **dziewięciu**;
- 10–19: **dziesięciu**, **jedenastu**, **dwunastu** itd.;
- dziesiątki: **dwudziestu**, **trzydziestu**, **czterdziestu** itd.;
- setki: **stu**, **dwustu**, **trzystu**, **czterystu**, **pięciuset** ... **dziewięciuset**.

Dla obsługiwanego zakresu używana jest ta sama postać liczebnika co w istniejącej, jawnej regule dopełniacza liczby mnogiej. Wybieramy jeden wariant zapisu; nie emitujemy alternatyw regionalnych ani rzadziej używanych form.

## Przykłady

- **2 osobach** → **dwóch osobach**;
- **3 kobietach** → **trzech kobietach**;
- **4 godzinach** → **czterech godzinach**;
- **5 tabletkach** → **pięciu tabletkach**;
- **11 badaniach** → **jedenastu badaniach**;
- **12 stężeniach** → **dwunastu stężeniach**;
- **15 wkłuciach** → **piętnastu wkłuciach**;
- **20 zaleceniach** → **dwudziestu zaleceniach**;
- **22 pacjentach** → **dwudziestu dwóch pacjentach**;
- **32 nerkach** → **trzydziestu dwóch nerkach**;
- **104 badaniach** → **stu czterech badaniach**;
- **222 pacjentach** → **dwustu dwudziestu dwóch pacjentach**;
- **999 powikłaniach** → **dziewięciuset dziewięćdziesięciu dziewięciu powikłaniach**.

## Zamknięte słowniki rzeczowników

### Rodzaj żeński

osobach, kobietach, godzinach, minutach, sekundach, tabletkach, kapsułkach, dawkach, kroplach, łyżkach, szklankach, stronach, grupach, jednostkach, pacjentkach, lekarkach, pielęgniarkach, diagnostkach, terapeutkach, fizjoterapeutkach, nerkach, wątrobach, śledzionach, tętnicach, żyłach, komórkach, tkankach, kościach, kończynach, ranach, bliznach, próbkach, komorach, jamach, chrząstkach, płytkach, błonach, siatkówkach, macicach, trzustkach, rękach, nogach, stopach.

### Rodzaj nijaki

badaniach, miejscach, oknach, zaleceniach, ćwiczeniach, zdarzeniach, rozpoznaniach, świadczeniach, pytaniach, zadaniach, urządzeniach, stężeniach, ciśnieniach, złamaniach, zakażeniach, zapaleniach, uszkodzeniach, krwawieniach, znieczuleniach, podaniach, wkłuciach, stłuczeniach, przemieszczeniach, powikłaniach, zwężeniach, wstrzyknięciach, przetoczeniach, przeszczepieniach.

### Nazwy męskoosobowe

pacjentach, lekarzach, terapeutach, fizjoterapeutach, ratownikach, pielęgniarzach, uczestnikach, pracownikach, opiekunach, chirurgach, diagnostach, farmaceutach, specjalistach, konsultantach, studentach, wolontariuszach, asystentach, rehabilitantach.

Każde nowe hasło wymaga jawnego wpisu i testu. Nieznane formy pozostają cyframi.

## Konstrukcje wyłączone

- **1 osobach**, **21 osobach**, **101 badaniach** i wartości kończące się na 1 poza 11–19 pozostają numeryczne;
- **1000 pacjentach** i większe wartości pozostają numeryczne;
- **2 dzieciach** pozostaje numeryczne; konstrukcje zbiorowe wymagają odrębnej obsługi;
- **2 położnych** nie należy do nowego słownika miejscownika, ale wcześniejsza reguła dopełniacza nadal daje **dwóch położnych**;
- formy innych przypadków, np. **osobami**, **osobom**, **nerce**, **wkłuciem**, pozostają poza regułą miejscownika;
- daty, godziny, identyfikatory, wartości dziesiętne i zakresy zachowują dotychczasowe, wcześniejsze reguły ochronne;
- normalizator nie interpretuje dawkowania, wyników badań, rozpoznań ani zaleceń.

## Mapowanie źródłowe UTF-16

Cała rozwinięta forma liczebnika mapuje się na dokładny zakres źródłowych cyfr. Nie zmienia się kontrakt indeksowania UTF-16. Testy po znaku spoza BMP sprawdzają mapowanie dla liczebników złożonych 122 i 222.

## Testy regresyjne

Dodano testy dla:

- rodzaju żeńskiego, nijakiego i męskoosobowego;
- liczebników 2–9, 10–19, dziesiątek i setek;
- liczebników złożonych, w tym 122, 222 i 999;
- wartości kończących się na 1, liczb spoza zakresu, form zbiorowych i niejednoznacznych;
- dokładnego mapowania źródłowego UTF-16 po emoji;
- zachowania dotychczasowych reguł dat, godzin, zakresów, jednostek oraz innych przypadków.

## Podstawa językowa

- Zintegrowana Platforma Edukacyjna, **„Odmiana liczebnika i zaimka”**: https://zpe.gov.pl/a/odmiana-liczebnika-i-zaimka/DlpSOS6eM — tabele miejscownika liczebników 2, 3 i 5, np. „dwóch uczniach”, „trzech paniach”, „pięciu oknach”; materiał pokazuje także wariant „dwu”.
- Zintegrowana Platforma Edukacyjna, **„Związki składniowe liczebnika z rzeczownikiem. Zasady poprawnościowe”**: https://zpe.gov.pl/a/przeczytaj/DVvjiEYAM — reguły związku liczebnika z rzeczownikiem oraz konstrukcji z liczebnikami złożonymi.
- Rada Języka Polskiego PAN, **„Składnia liczebników”**: https://rjp.pan.pl/skladnia-liczebnikow/ — zasady łączenia liczebników z rzeczownikami.

Implementacja jest celowo węższa niż pełna fleksja opisana w źródłach. To jawny słownik i ograniczony zakres liczebników, a nie analizator morfosyntaktyczny. Wymagana pozostaje recenzja językowa oraz odsłuch na docelowych silnikach TTS.

Formy „wynikach”, „pomiarach”, „narządach”, „stawach” i „mięśniach” uzupełniają miejscownik rzeczowników męskich nieosobowych. W zapisie „w 22 wynikach” oba słowa „dwudziestu dwóch” wskazują wyłącznie cyfry 22 w źródle. Wartość 21 pozostaje zapisana cyframi.

Słownik obejmuje również formy „kręgach”, „nerwach”, „więzadłach” i „ścięgnach”. W wyrażeniu „w 122 kręgach” cały liczebnik wskazuje trzy cyfry w tekście źródłowym. Po przyimkach „w”, „we”, „na”, „przy”, „o” i „po” nieznana forma zakończona na „-ach” pozostawia liczbę w zapisie cyfrowym, np. „przy 22 splotach”.
