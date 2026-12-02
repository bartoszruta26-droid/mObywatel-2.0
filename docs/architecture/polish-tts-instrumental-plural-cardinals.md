<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Zachowawcza odmiana liczebników w narzędniku liczby mnogiej

## Cel i granice

Ten etap dodaje deterministyczny odczyt wybranych konstrukcji z rzeczownikiem w narzędniku liczby mnogiej. Reguła opiera się na zamkniętym słowniku całych form rzeczownikowych i jawnych form narzędnika liczebników. Nie rozpoznaje przypadka na podstawie samej końcówki i nie próbuje analizować całego zdania.

## Zakres liczebnika

Obsługiwane są wartości 2–999, jeżeli końcowy człon nie jest jednością 1 poza zakresem 11–19. Przykładowo 21, 101 i 121 pozostają cyframi, ponieważ w takich konstrukcjach rzeczownik może wymagać liczby pojedynczej, której ten etap nie obsługuje. Wartości powyżej 999 pozostają numeryczne ze względu na odrębną odmianę rzeczownikową członu „tysiąc”.

Wybrane formy:

- 2: **dwiema** przed jawnie rozpoznanymi rzeczownikami żeńskimi; **dwoma** przed rzeczownikami nijakimi i męskoosobowymi;
- 3–4: **trzema**, **czterema**;
- 5–9: **pięcioma**, **sześcioma**, **siedmioma**, **ośmioma**, **dziewięcioma**;
- 10–19: **dziesięcioma**, **jedenastoma**, **dwunastoma** itd.;
- dziesiątki: **dwudziestoma**, **trzydziestoma**, **czterdziestoma** itd.;
- setki: deterministycznie **stu**, **dwustu**, **trzystu**, **czterystu**, **pięciuset** ... **dziewięciuset**.

Przykłady:

- **2 osobami** → **dwiema osobami**;
- **2 badaniami** → **dwoma badaniami**;
- **2 pacjentami** → **dwoma pacjentami**;
- **22 nerkami** → **dwudziestoma dwiema nerkami**;
- **22 pacjentami** → **dwudziestoma dwoma pacjentami**;
- **104 badaniami** → **stu czterema badaniami**;
- **122 nerkami** → **stu dwudziestoma dwiema nerkami**;
- **222 badaniami** → **dwustu dwudziestoma dwoma badaniami**;
- **999 powikłaniami** → **dziewięciuset dziewięćdziesięcioma dziewięcioma powikłaniami**.

W liczebnikach wielowyrazowych odmianie podlegają wszystkie rozpoznane składniki, dla których istnieje jawna forma narzędnika. W implementacji wybrano jeden wariant dla setek, aby wynik był deterministyczny. Nie są emitowane alternatywne warianty **stoma**, **dwustoma**, **trzystoma** ani **czterystoma**, mimo że część z nich jest dopuszczana w opisach gramatycznych.

## Zamknięty słownik rzeczowników

Słownik obejmuje jawne formy narzędnika liczby mnogiej, m.in.:

- formy żeńskie i jednostki: **osobami, kobietami, godzinami, minutami, sekundami, tabletkami, kapsułkami, dawkami, kroplami, łyżkami, szklankami, stronami, grupami, jednostkami, pacjentkami, lekarkami, pielęgniarkami, diagnostkami, terapeutkami, fizjoterapeutkami**;
- anatomię i materiał biologiczny: **nerkami, wątrobami, śledzionami, tętnicami, żyłami, komórkami, tkankami, kośćmi, kończynami, ranami, bliznami, próbkami, komorami, jamami, chrząstkami, płytkami, błonami, siatkówkami, macicami, trzustkami, rękami, nogami, stopami**;
- rzeczowniki nijakie i terminy kliniczne: **badaniami, miejscami, oknami, zaleceniami, ćwiczeniami, zdarzeniami, rozpoznaniami, świadczeniami, pytaniami, zadaniami, urządzeniami, stężeniami, ciśnieniami, złamaniami, zakażeniami, zapaleniami, uszkodzeniami, krwawieniami, znieczuleniami, podaniami, wkłuciami, stłuczeniami, przemieszczeniami, powikłaniami, zwężeniami, wstrzyknięciami, przetoczeniami, przeszczepieniami**;
- męskie nazwy osobowe: **pacjentami, lekarzami, terapeutami, fizjoterapeutami, ratownikami, pielęgniarzami, uczestnikami, pracownikami, opiekunami, chirurgami, diagnostami, farmaceutami, specjalistami, konsultantami, studentami, wolontariuszami, asystentami, rehabilitantami**.

Każde nowe hasło wymaga jawnego wpisu i testu. Formy nieujęte w słowniku pozostają cyframi.

## Konstrukcje wyłączone

- **dziećmi** pozostaje numeryczne; ta nieregularna forma narzędnika oraz konstrukcje zbiorowe, np. **dwojgiem dzieci**, wymagają odrębnej reguły;
- **położnymi** pozostaje numeryczne, ponieważ bez kontekstu nie można bezpiecznie wybrać między formą żeńską **dwiema** a ogólną **dwoma**;
- formy innych przypadków, np. **osobach**, **nerce**, **wkłuciem**, pozostają numeryczne;
- liczby kończące się na 1 poza 11–19 pozostają numeryczne;
- liczby powyżej 999 pozostają numeryczne;
- daty, godziny, zakresy, identyfikatory, wartości dziesiętne i tokeny jednostek zachowują wcześniejsze reguły ochronne;
- normalizator nie interpretuje dawkowania, wyników badań, rozpoznań ani zaleceń.

## Mapowanie źródłowe UTF-16

Cała rozwinięta forma liczebnika mapuje się na dokładny zakres źródłowych cyfr. Nie zmienia się kontrakt indeksowania UTF-16. Testy po znaku spoza BMP sprawdzają, że mapowanie wskazuje wyłącznie cyfry źródłowe.

## Testy regresyjne

Dodano testy dla:

- rodzaju żeńskiego, nijakiego i męskoosobowego;
- liczebników 2–9, 10–19, dziesiątek i setek;
- liczebników złożonych, w tym 122, 222 i 999;
- wartości kończących się na 1, liczb spoza zakresu, form zbiorowych i niejednoznacznych;
- zachowania wcześniejszych reguł dopełniacza, celownika, dat, godzin i jednostek;
- dokładnego mapowania źródłowego UTF-16 po emoji.

## Podstawa językowa

- Zintegrowana Platforma Edukacyjna, **„Odmiana liczebnika i zaimka”**: https://zpe.gov.pl/a/odmiana-liczebnika-i-zaimka/DoluLQfXb — tabele narzędnika dla liczebników 2, 3 i 5, przykłady „dwiema paniami”, „dwoma samochodami”, „trzema oknami”, „pięcioma uczniami” oraz liczebników wielowyrazowych, w tym „ze stu czterdziestoma czterema stronami”.
- Instytut Języka Polskiego PAN, **„Fleksja”**: https://gramsem.ijppan.pl/hasla/fleksja/ — odmiana liczebników dziesiątkowych i setek oraz zasady odmiany liczebników wielowyrazowych.

Implementacja jest celowo węższa niż pełna fleksja opisana w źródłach: stosuje wyłącznie zamknięty słownik i wartości do 999. Wymagana pozostaje recenzja językowa oraz odsłuch na docelowych silnikach TTS.

Słownik obejmuje również wyniki, pomiary, narządy, stawy i mięśnie w tym przypadku. Przykład odczytu: „porównano z dwoma pomiarami”. Zakres odmiany liczb pozostaje ograniczony do obsługiwanych wartości.

Dla żeńskich nazw wyposażenia laboratoryjnego (probówka, pipeta, kuweta)
słownik obejmuje również celownik i miejscownik liczby mnogiej. Regresja
sprawdza m.in. „z 22 pipetami”, zachowanie cyfr w „21 pipetami” i zakres
źródłowy UTF-16 liczebnika w zdaniu ze znakiem spoza podstawowej płaszczyzny Unicode.
