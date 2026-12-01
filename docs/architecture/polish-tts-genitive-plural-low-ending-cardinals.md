<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Zachowawcza odmiana liczebników w dopełniaczu liczby mnogiej

## Cel

Ten etap rozszerza polski normalizator TTS o ograniczoną odmianę liczebników 2–4 oraz wybranych liczebników złożonych przed jednoznacznymi formami dopełniacza liczby mnogiej. Wykorzystuje istniejące jawne słowniki rzeczowników żeńskich i nijakich. Nie wprowadza reguł opartych wyłącznie na końcówce wyrazu.

## Reguła liczebnika

Dla liczby od 2 do 9999 stosowana jest forma dopełniacza liczebnika tylko wtedy, gdy:
- końcowa cyfra wynosi 2, 3 albo 4;
- dwie ostatnie cyfry nie należą do zakresu 12–14;
- dokładna forma rzeczownika znajduje się w słowniku dopełniacza liczby mnogiej;
- forma nie jest równocześnie obsługiwaną formą mianownika/biernika liczby mnogiej innej klasy.

Przykłady:
- **2 nerek** → **dwóch nerek**;
- **3 nerek** → **trzech nerek**;
- **4 nerek** → **czterech nerek**;
- **22 nerek** → **dwudziestu dwóch nerek**;
- **102 nerek** → **stu dwóch nerek**;
- **122 badań** → **stu dwudziestu dwóch badań**;
- **2002 badań** → **dwa tysiące dwóch badań**.

Dla pozostałych zakończeń zachowana jest dotychczasowa forma liczebnika, np. **5 nerek** → **pięć nerek**, **25 nerek** → **dwadzieścia pięć nerek**, **112 badań** → **sto dwanaście badań**.

## Zakres słownika

Wykorzystane są istniejące formy dopełniacza liczby mnogiej, m.in.:

- żeńskie: osoby, kobiet, godzin, minut, sekund, tabletek, kapsułek, dawek, kropli, łyżek, szklanek, stron, grup, jednostek, pacjentek, lekarek, pielęgniarek, położnych, diagnostek, terapeutek, fizjoterapeutek, nerek, wątrób, śledzion, tętnic, żył, komórek, tkanek, kończyn, ran, blizn, próbek, komór, jam, chrząstek, płytek, błon, siatkówek, macic, trzustek;
- nijakie: badań, miejsc, okien, zaleceń, ćwiczeń, zdarzeń, rozpoznań, świadczeń, pytań, zadań, urządzeń, stężeń, ciśnień, złamań, zakażeń, zapaleń, uszkodzeń, krwawień, znieczuleń, podań, wkłuć, stłuczeń, przemieszczeń, powikłań, zwężeń, wstrzyknięć, przetoczeń, przeszczepień.

Słownik jest zamknięty. Nowe formy wymagają jawnego wpisu i testu.

## Rozstrzyganie niejednoznaczności

Formy współdzielone z mianownikiem/biernikiem liczby mnogiej pozostają przy wcześniejszej regule. Przykładowo **2 kości** zachowuje odczyt **dwie kości**; normalizator nie próbuje wnioskować, czy chodzi o mianownik/biernik, czy dopełniacz. Analogicznie formy **osoby** i **badania** pozostają obsługiwane przez istniejące reguły liczebników żeńskich/nijakich i dopełniacza liczby pojedynczej.

Formy przypadków zależnych, których nie obejmuje dokładny słownik, nadal pozostają cyframi. Ten etap nie rozszerza celownika, narzędnika ani miejscownika.

## Liczebniki złożone

Dla końcówek 22–24, 32–34 itd. oraz odpowiednich wartości z zakresu 1000–9999 wykorzystywana jest jawna forma dopełniacza składników liczebnika, np.:
- **22 nerek** → **dwudziestu dwóch nerek**;
- **24 stężeń** → **dwudziestu czterech stężeń**;
- **102 nerek** → **stu dwóch nerek**;
- **122 badań** → **stu dwudziestu dwóch badań**.

Liczby kończące się na 12–14 nie otrzymują formy dopełniacza liczebnika: **112 badań** → **sto dwanaście badań**.

## Ochrona kontekstów

Nadal obowiązują wcześniejsze zabezpieczenia dla:
- dat i godzin;
- wartości dziesiętnych;
- zakresów liczbowych;
- adresów i identyfikatorów;
- jednostek miar i jednostek złożonych;
- form rzeczowników spoza jawnych słowników;
- przypadków zależnych nieobjętych regułą.

Normalizator nie interpretuje dawki, wyniku badania, rozpoznania ani zalecenia.

## Mapowanie źródłowe UTF-16

Cała rozwinięta forma liczebnika mapuje się na dokładny zakres źródłowych cyfr. Nie zmienia się kontrakt indeksowania UTF-16. Testy obejmują liczebniki złożone po znaku spoza BMP (emoji), aby sprawdzić, że zakres źródłowy nadal wskazuje wyłącznie cyfry, a nie przesunięcie w punktach kodowych.

## Testy

Dodano regresje dla:
- form 2, 3 i 4 w rodzaju żeńskim i nijakim;
- liczebników złożonych 22, 23, 24, 102, 122, 1002 i 2002;
- zakończeń 12–14;
- zachowania dotychczasowej odmiany 5+;
- form współdzielonych, takich jak kości;
- nieobsługiwanych przypadków zależnych;
- mapowania źródłowego UTF-16 po emoji.

## Ograniczenia

To jawna reguła leksykalna, nie pełny analizator morfosyntaktyczny. Nie określa przypadku na podstawie całego zdania i nie ocenia poprawności klinicznej. Recenzja językowa oraz odsłuch na docelowych silnikach TTS pozostają odrębnymi wymaganiami.
