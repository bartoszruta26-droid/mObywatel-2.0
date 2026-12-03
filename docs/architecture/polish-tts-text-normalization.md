// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Polski normalizator tekstu TTS — etap TTS-01D

## Cel

Etap rozszerza deterministyczny normalizator o ograniczoną listę jednostek miar oraz odczyt wybranych liczb całkowitych w zwykłym tekście. Zachowane jest mapowanie UTF-16 tekstu wynikowego do dokładnego zakresu tekstu źródłowego.

## Zasady

- Reguły mają jawny wykaz; nie korzystają z sieci ani modelu językowego.
- Wartość liczbowa i występujące po niej odstępy pozostają niezmienione.
- Rozwinięta nazwa jednostki mapuje się wyłącznie do źródłowego tokenu jednostki, a nie do liczby.
- Dla liczb całkowitych stosowane są jawne reguły polskiej odmiany: 1, końcówki 2–4 z wyłączeniem 12–14 oraz pozostałe liczebniki.
- Wartości dziesiętne otrzymują formę dopełniacza liczby pojedynczej.
- Nieznane jednostki, samodzielne symbole, nazwy leków i zapis chemiczny pozostają bez zmian. Daty i godziny w rozpoznawalnych zapisach liczbowych są chronione przed częściową zamianą.
- Token jednostki nie jest rozwijany, jeżeli bezpośrednio po skrócie występuje litera, cyfra lub podkreślenie; zapobiega to częściowemu dopasowaniu identyfikatorów alfanumerycznych.
- Liczba przed rozpoznaną jednostką, adresem ulicznym lub nieobsługiwanym krótkim tokenem jednostkopodobnym pozostaje zapisana cyframi. Dla krótkich słów liczebnikowych używana jest jawna lista wyjątków (np. „dni”, „lat”); nie jest to pełna analiza składniowa.
- Samodzielne liczby całkowite od 0 do 9999 mogą być odczytywane słownie w podstawowej formie liczebnika głównego rodzaju męskiego. Liczba poprzedzająca rozpoznaną jednostkę miary pozostaje cyframi.
- Rozwinięcie nie oznacza walidacji klinicznej ani interpretacji dawki.

## Odczyt liczb całkowitych

Przykłady: 0 → zero, 7 → siedem, 19 → dziewiętnaście, 42 → czterdzieści dwa, 101 → sto jeden, 2000 → dwa tysiące, 9999 → dziewięć tysięcy dziewięćset dziewięćdziesiąt dziewięć. Rozwinięcie liczby mapuje się do dokładnego zakresu cyfr źródłowych.

Samodzielne liczby korzystają z podstawowej formy liczebnika głównego. Zgodność rodzaju i przypadku jest stosowana wyłącznie dla jawnych klas rzeczowników opisanych niżej; nie jest wykonywana pełna analiza składniowa zdania ani odmiana liczebników porządkowych.

## Ograniczona odmiana rodzaju żeńskiego

Etap TTS-01E dodaje jawne formy „jedna” i „dwie” wyłącznie przed niewielką, kontrolowaną listą rzeczowników rodzaju żeńskiego (m.in. osoba, kobieta, godzina, minuta, sekunda, tabletka, kapsułka, dawka, kropla, łyżka, szklanka, strona, grupa, jednostka oraz wybrane nazwy ról klinicznych: pacjentka, lekarka, pielęgniarka, położna, diagnostka, terapeutka i fizjoterapeutka). Formy „trzy” i „cztery” pozostają niezmienione, ponieważ mają tę samą postać w rodzaju męskim i żeńskim.

Reguła jest leksykalna, a nie pełnoskładniowa: nie odmienia liczebników złożonych, nie rozpoznaje przypadków zależnych, rodzaju nijakiego ani rzeczowników spoza listy. Nieznane konteksty nie są automatycznie zgadywane. Przykłady: „1 osoba” → „jedna osoba”, „2 osoby” → „dwie osoby”, „3 godziny” → „trzy godziny”. Przed użyciem w odczycie klinicznym wymagane jest rozszerzenie słownika i przegląd językowy.

## Ograniczona odmiana rodzaju nijakiego

Etap TTS-01F dodaje jawne formy „jedno” i „dwa” przed kontrolowaną listą rzeczowników rodzaju nijakiego, których formy mianownika liczby pojedynczej i mnogiej pozwalają na jednoznaczne użycie tych liczebników (m.in. badanie/badania, miejsce/miejsca, okno/okna, zalecenie/zalecenia, ćwiczenie/ćwiczenia, pytanie/pytania, zadanie/zadania, urządzenie/urządzenia i dziecko).

Reguła działa wyłącznie dla wartości 1 i 2 oraz rzeczowników z listy. Nie obejmuje konstrukcji zbiorowych (np. „dwoje dzieci” — dlatego „2 dzieci” pozostaje cyframi), przypadków zależnych, liczebników złożonych ani nieznanych rzeczowników. Nie jest pełną analizą morfosyntaktyczną. Przykłady: „1 badanie” → „jedno badanie”, „2 badania” → „dwa badania”. Wymagany jest przegląd językowy przed zastosowaniem w odczycie klinicznym.

## Ograniczona odmiana rodzaju męskiego osobowego

Etap TTS-01I dodaje osobny słownik rodzaju męskiego osobowego dla wybranych nazw osób używanych w dokumentacji klinicznej i opiekuńczej. Wspierane są formy mianownika liczby pojedynczej oraz dopełniacza liczby mnogiej. Przykłady: „1 pacjent” → „jeden pacjent”, „2 pacjentów” → „dwóch pacjentów”, „5 lekarzy” → „pięciu lekarzy”, „22 terapeutów” → „dwudziestu dwóch terapeutów”, „102 ratowników” → „stu dwóch ratowników”, „2002 fizjoterapeutów” → „dwa tysiące dwóch fizjoterapeutów”.

Mianownik liczby mnogiej jest obsługiwany odrębną, wąską regułą TTS-01K opisaną niżej: wyłącznie wartości dokładnie 2, 3 i 4 przed formami z jawnego słownika otrzymują odpowiednio „dwaj”, „trzej” i „czterej”. Wartości 5+, inne liczby złożone przy formach mianownika mnogiego, przypadki zależne i formy niejednoznaczne pozostają cyframi. Reguła nie zgaduje odmiany na podstawie samego zakończenia słowa. Słownik jest zamknięty i wymaga testu dla każdej nowej formy.

## Ograniczona odmiana liczebników złożonych

Etap TTS-01G rozszerza odmianę żeńską na jawnie rozpoznane formy mianownika/biernika liczby mnogiej. Jeżeli liczebnik kończy się cyfrą 2, a jego dwie ostatnie cyfry nie tworzą 12, końcowy składnik „dwa” jest zastępowany formą „dwie”. Przykłady: „22 godziny” → „dwadzieścia dwie godziny”, „102 tabletki” → „sto dwie tabletki”, „122 kapsułki” → „sto dwadzieścia dwie kapsułki”. Dla rodzaju nijakiego zachowywana jest forma „dwa”, np. „22 badania” → „dwadzieścia dwa badania”.

Słownik rozdziela formy liczby pojedynczej, mianownika/biernika liczby mnogiej i dopełniacza liczby mnogiej. Liczba jest rozwijana tylko wtedy, gdy forma rzeczownika odpowiada jawnej klasie liczebnika. Niezgodne kombinacje (np. „25 tabletki”, „22 osób”) pozostają cyframi. Znane formy przypadków zależnych, np. celownik, narzędnik i miejscownik („22 godzinom”, „22 godzinami”, „22 godzinach”, „22 badaniu”), pozostają bez zmian. Dla „kropla” dopuszczono jawnie wariant dopełniacza liczby mnogiej „kropli” wyłącznie przy zgodnych liczebnikach, np. „5 kropli”; „2 kropli” pozostaje zapisem cyfrowym. Nie jest to pełny analizator morfosyntaktyczny; nowe rzeczowniki i formy przypadków wymagają jawnego wpisu i testu.

## Ograniczona forma biernika rodzaju żeńskiego — etap TTS-01J

Dla wartości dokładnie 1 normalizator stosuje formę „jedną” wyłącznie przed jawnym słownikiem jednoznacznych form biernika liczby pojedynczej rodzaju żeńskiego, np. „1 pacjentkę” → „jedną pacjentkę”, „1 tabletkę” → „jedną tabletkę”, „1 godzinę” → „jedną godzinę” i „1 dawkę” → „jedną dawkę”. Lista obejmuje również: osobę, kobietę, minutę, sekundę, kapsułkę, kroplę, łyżkę, szklankę, stronę, grupę, jednostkę, lekarkę, pielęgniarkę, diagnostkę, terapeutkę i fizjoterapeutkę.

Reguła nie rozwija wartości 2 ani innych liczebników przed tymi formami. Nie rozpoznaje składni całego zdania. Formy niejednoznaczne, które mogą być także narzędnikiem (np. „położną”, „godziną”, „dawką”), oraz wszystkie pozostałe przypadki zależne zachowują zapis cyfrowy. Mapowanie wypowiedzianego „jedną” wskazuje dokładnie na źródłowy znak cyfry „1” w jednostkach UTF-16. Każda nowa forma wymaga jawnego wpisu, regresji i przeglądu językowego przed użyciem w odczycie klinicznym.

## Ograniczony dopełniacz liczby pojedynczej — etap TTS-01P

Dla wartości dokładnie 1 normalizator obsługuje jawny słownik form dopełniacza liczby pojedynczej, w których forma liczebnika jest jednoznaczna:

- rodzaj żeński: „1 osoby” → „jednej osoby”, „1 tabletki” → „jednej tabletki”, „1 pacjentki” → „jednej pacjentki”;
- rodzaj nijaki: „1 badania” → „jednego badania”, „1 miejsca” → „jednego miejsca”, „1 dziecka” → „jednego dziecka”;
- rodzaj męski osobowy: „1 pacjenta” → „jednego pacjenta”, „1 lekarza” → „jednego lekarza”, „1 terapeuty” → „jednego terapeuty”.

Część powierzchniowych form jest homonimiczna między dopełniaczem a innym przypadkiem, np. „pacjenta” w bierniku rodzaju męskoosobowego albo „położnej” w celowniku. Reguła dopuszcza je tylko dlatego, że w tych użyciach wymagana jest ta sama forma liczebnika („jednego” lub „jednej”); nie próbuje rozstrzygać przypadku na podstawie całego zdania.

Niektóre formy dopełniacza liczby pojedynczej są jednocześnie formami liczby mnogiej innego typu składniowego, np. „osoby”, „godziny”, „badania” i „kropli”. Dla wartości dokładnie 1 pierwszeństwo ma jawna reguła dopełniacza liczby pojedynczej. Dla pozostałych wartości normalizator dopuszcza rozwinięcie tylko wtedy, gdy ta sama forma należy również do istniejącego słownika zgodnej liczby mnogiej; w przeciwnym razie pozostawia cyfry. Dzięki temu „1 osoby” może zostać odczytane jako „jednej osoby”, a „2 osoby” jako „dwie osoby”, podczas gdy „2 położnej”, „2 dziecka” i „2 pacjenta” pozostają bez zmian. Forma „kropli” nadal podlega odrębnej regule dopełniacza liczby mnogiej, więc „5 kropli” jest rozwijane, a niezgodne „2 kropli” pozostaje numeryczne.

Słowniki są zamknięte i oparte na całej rozpoznanej formie rzeczownika, a nie na samym zakończeniu. Reguła działa wyłącznie dla wartości 1. Nie rozszerza automatycznie form dla wartości 2–9999 ani nie próbuje wywnioskować przypadku z całego zdania. Znane formy celownika, narzędnika i miejscownika, formy niejednoznaczne oraz rzeczowniki spoza listy pozostają zapisane cyframi. Istniejące reguły mianownika/biernika, dopełniacza liczby mnogiej, dat, godzin i jednostek pozostają odrębne.

Wypowiedziane „jednej” lub „jednego” mapuje się wyłącznie do źródłowej cyfry „1” w indeksach UTF-16. Każda nowa forma wymaga osobnego testu regresyjnego i przeglądu językowego; reguła nie stanowi pełnego analizatora morfosyntaktycznego ani walidacji klinicznej.

## Ograniczony mianownik liczby mnogiej rodzaju męskiego osobowego — etap TTS-01K

Dla dokładnych wartości 2, 3 i 4 przed jawnym słownikiem form mianownika liczby mnogiej rodzaju męskoosobowego stosowane są odpowiednio „dwaj”, „trzej” i „czterej”. Przykłady: „2 pacjenci” → „dwaj pacjenci”, „3 lekarze” → „trzej lekarze”, „4 terapeuci” → „czterej terapeuci”. Słownik obejmuje wybrane nazwy osób używane w dokumentacji klinicznej i opiekuńczej, w tym pacjenci, lekarze, terapeuci, fizjoterapeuci, ratownicy, uczestnicy, pracownicy, chirurdzy, diagności, farmaceuci, specjaliści, konsultanci, studenci, asystenci i rehabilitanci.

Reguła nie zmienia rzeczownika i nie próbuje naprawiać niezgodnej formy. Dlatego „22 pacjenci”, „23 lekarze”, „24 terapeuci” i „5 pacjenci” pozostają cyframi; dla liczebników złożonych wymagana jest zgodna forma dopełniacza liczby mnogiej, np. „22 pacjentów” → „dwudziestu dwóch pacjentów”. Przypadki zależne (np. „2 pacjentami”, „3 lekarzach”), formy spoza słownika i inne wartości pozostają bez zmian. Jest to jawna reguła leksykalna, a nie pełny analizator morfosyntaktyczny. Mapowanie wypowiedzianego składnika liczebnika wskazuje dokładnie na źródłowy znak cyfry w jednostkach UTF-16.

Daty bez jawnej etykiety, lata poza rozpoznanym kontekstem daty, godziny bez jawnej etykiety, godziny z sekundami i proporcje pozostają numeryczne. Ograniczony odczyt godzin cyfrowych po jawnej etykiecie opisano w etapie TTS-01M. Etap TTS-01L rozwija dzień w jawnie oznaczonej dacie z nazwą miesiąca w dopełniaczu albo w polskim formacie liczbowym DD.MM.RRRR; rok nadal jest zapisywany cyframi. Dodatkowo jawne etykiety kontekstu daty i czasu (m.in. „data”, „dnia”, „dn.”, „rok”, „termin wizyty”, „godz.”, „godzina”, „o godzinie” oraz określenia „rano”, „wieczorem”, „w nocy”, „po południu” i „nad ranem”) chronią sąsiadujące liczby przed rozwinięciem. Są to zachowawcze strażniki, a nie parser dat i godzin. Zakresy dawek z łącznikiem lub zapisane słownie („od…do”, „między…a”) oraz jednostki złożone (np. mg/dl, mg/kg, ml/h) są zachowywane w całości, bez częściowego rozwijania tokenu. Dodatkowo zachowywane są tekstowe zakresy liczbowe „od N do M” i „między N a M”; jeśli zawierają jednostkę kliniczną, jednostka również nie jest częściowo rozwijana. To jawna ochrona zakresu, a nie interpretacja jego znaczenia. Reguła zachowuje mapowanie całego wypowiedzianego liczebnika złożonego do dokładnego zakresu cyfr UTF-16 w źródle. Przed zastosowaniem w odczycie klinicznym nadal wymagany jest przegląd językowy.


## Ograniczony odczyt dat z nazwą miesiąca — etap TTS-01L

Wyłącznie po jawnej etykiecie daty (np. „data urodzenia:”, „dnia”, „z dnia”, „termin wizyty:”) i dla kanonicznego dnia zapisanego jedną lub dwiema cyframi, normalizator może rozwinąć dzień do liczebnika porządkowego w dopełniaczu. Obsługiwane są daty z nazwą miesiąca („data: 5 maja 2026” → „data: piątego maja 2026”, „dnia 21 listopada 2026” → „dnia dwudziestego pierwszego listopada 2026”) oraz polski format liczbowy DD.MM.RRRR („data urodzenia: 05.03.2026” → „data urodzenia: piątego marca 2026”). W formacie liczbowym dzień i miesiąc wskazują własne cyfry, spacje wskazują odpowiednie kropki, a każda cyfra roku zachowuje własną pozycję UTF-16. Całe wyrażenie nadal wskazuje pełny zakres daty; w formacie z nazwą miesiąca rozwinięty dzień mapuje się do cyfr dnia, a miesiąc i rok pozostają bez zmian.

Dzień musi mieścić się w zakresie kalendarzowym miesiąca. Jeżeli po miesiącu występuje rok, musi mieć dokładnie cztery cyfry i mieścić się w zakresie 0001–9999. Dla 29 lutego, gdy podano rok, stosowana jest reguła lat przestępnych kalendarza gregoriańskiego. Daty niepoprawne, daty bez jawnej etykiety, formaty liczbowe, godziny i nieobsługiwane zapisy pozostają bez zmian. Nie jest to pełny parser dat ani konwersja roku na liczebnik.

Rozwinięty dzień mapuje się do dokładnego zakresu źródłowych cyfr UTF-16; pozostała część daty zachowuje mapowanie jeden do jednego. Reguła wymaga dalszego przeglądu językowego przed użyciem w dokumentacji klinicznej.

## Ograniczony odczyt godzin cyfrowych — etap TTS-01M

Normalizator rozwija zapis 24-godzinny wyłącznie po jawnej etykiecie `godzina`, `godz.`, `o godzinie` lub `o godz.`. Obsługiwane są godziny 01–23 i minuty 00–59 zapisane jako `HH:MM` (dopuszczalna jest także jednocyfrowa część godzinowa, np. `8:05`).

- `Godzina 08:30` → `Godzina ósma trzydzieści`
- `godz. 9:05` → `godzina dziewiąta zero pięć`
- `o godzinie 14:00` → `o godzinie czternastej`
- `o godz. 21:45` → `o godzinie dwudziestej pierwszej czterdzieści pięć`

Forma godziny zależy wyłącznie od jawnego kontekstu: mianownik po `godzina`/`godz.` oraz miejscownik po `o godzinie`/`o godz.`. Skróty `godz.` i `o godz.` są rozwijane odpowiednio do `godzina` i `o godzinie`, aby silnik syntezy otrzymał pełną formę leksykalną. Minuty 01–09 zachowują informację o zerze wiodącym („zero pięć”), a `00` minut nie jest wypowiadane. Godzina `00`, zapisy z sekundami, strefą czasową, niepoprawne wartości i godziny bez jawnej etykiety pozostają bez zmian. Godzina, dwukropek i minuty mają osobne zakresy UTF-16. W zapisie `08:05` słowo „zero” wskazuje pierwszą cyfrę minut, a „pięć” drugą. Dla pełnej godziny wypowiedziane słowo obejmuje również niewypowiadane `:00`. Reguła nie interpretuje stref czasowych, czasu letniego, dat ani znaczenia terminu wizyty i wymaga przeglądu językowego oraz odsłuchowego przed zastosowaniem klinicznym.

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

Odmiana nazwy jednostki zależy od wartości liczbowej, ale sama wartość pozostaje cyframi. Przykłady: 1 mg → 1 miligram, 2 mg → 2 miligramy, 5 mg → 5 miligramów, 21 mg → 21 miligramów, 22 mg → 22 miligramy, 1,5 mg → 1,5 miligramu. Jednostki złożone są rozwijane wyłącznie przez osobną, dokładną allowlistę; nieznane lub dłuższe zapisy ukośnikowe pozostają w całości bez zmian.

### Ograniczony odczyt wybranych jednostek złożonych — etap TTS-01N

Nowy etap rozszerza odczyt tylko dla pięciu jawnych zapisów klinicznych: mg/dl, mg/kg, mg/kg/dobę, ml/h i mmol/l. Liczba oraz odstępy zachowują zapis źródłowy, a rozwinięta nazwa jednostki mapuje się do całego oryginalnego tokenu jednostki. Odmiana licznika korzysta z istniejącej tabeli form jednostek; stały mianownik jest wypowiadany jako „na decylitr”, „na kilogram”, „na kilogram masy ciała na dobę”, „na godzinę” albo „na litr”.

Przykłady: 1 mg/dl → 1 miligram na decylitr, 2 mg/dl → 2 miligramy na decylitr, 5 mg/kg → 5 miligramów na kilogram, 1,5 mg/kg/dobę → 1,5 miligramu na kilogram masy ciała na dobę, 2 ml/h → 2 mililitry na godzinę, 5 mmol/l → 5 milimoli na litr.

Reguła odrzuca częściowe dopasowanie dłuższych zapisów (np. mg/kg/min), nie rozwija jednostek w proporcjach i zakresach dawek (w tym zakresów tekstowych „od 5 mg/kg do 10 mg/kg”) oraz zachowuje nieznane jednostki złożone. To normalizacja wymowy skrótu, a nie interpretacja dawki, przeliczenie jednostek ani walidacja kliniczna. Każde rozszerzenie allowlisty wymaga osobnego testu i przeglądu terminologicznego.

### Ograniczony odczyt wybranych jednostek laboratoryjnych — etap TTS-01O

Etap TTS-01O dodaje kolejną zamkniętą listę jednostek spotykanych w wynikach laboratoryjnych. Obsługiwane zapisy:

| Zapis | Odczyt |
|---|---|
| µmol/l, μmol/l, umol/l | mikromol na litr |
| ng/ml | nanogram na mililitr |
| mEq/l | miliekwiwalent na litr |
| IU/ml | jednostka międzynarodowa na mililitr |
| U/l | jednostka na litr |

Wielkość liter i opcjonalne odstępy wokół ukośnika są tolerowane, ale cały token musi odpowiadać jednej z jawnych reguł. Odmiana licznika korzysta z osobnych form: 1 µmol/l → 1 mikromol na litr, 2 µmol/l → 2 mikromole na litr, 5 µmol/l → 5 mikromoli na litr, 1,5 ng/ml → 1,5 nanogramu na mililitr, 2 mEq/l → 2 miliekwiwalenty na litr, 5 IU/ml → 5 jednostek międzynarodowych na mililitr i 1 U/l → 1 jednostka na litr.

U/l i IU/ml są odrębnymi symbolami i nie są wzajemnie zamieniane. Reguła nie przelicza jednostek, nie interpretuje wyniku, nie ocenia norm laboratoryjnych ani nie weryfikuje dawkowania. Nieznane warianty, np. µmol/mol, ng/mg, mEq/kg, IU/l/min i U/ml, pozostają w całości bez zmian. Zakresy i proporcje pozostają chronione; nie wolno rozwijać samego prefiksu jednostki. Mapowanie rozwiniętej nazwy wskazuje cały źródłowy token UTF-16, a liczba i odstępy zachowują mapowanie jeden do jednego. Każdy kolejny symbol wymaga osobnego testu i przeglądu terminologicznego.

## Integracja i mapowanie

Rozwinięcie jednostki mapuje się do zakresu tokenu jednostki; liczba i odstępy zachowują mapowania jeden do jednego. Synchronizacja podświetlania może wskazać jednostkę źródłową bez obejmowania liczby.

## Testy

Testy JVM obejmują liczebniki 1, 2–4, 5+, wyjątki 12–14, liczby złożone kończące się na 1–4, odmianę żeńską i nijaką, ograniczoną odmianę rodzaju męskiego osobowego, mianownik męskoosobowy dla dokładnych wartości 2–4 i jawnego słownika, biernik rodzaju żeńskiego dla wartości 1 wyłącznie w jawnych formach, kliniczne nazwy ról żeńskich, niezgodne formy i przypadki zależne pozostawiane cyframi, jawne etykiety daty i czasu, daty z nazwami miesięcy i lata, godziny nieoznaczone, jawnie oznaczone godziny cyfrowe i godziny z sekundami, wartości dziesiętne, proporcje, zakresy dawek zapisane łącznikiem i słownie (od–do, między–a), pięć jednostek złożonych TTS-01N oraz pięć rodzin jednostek laboratoryjnych TTS-01O, jednostki kliniczne, mapowanie źródłowe oraz regresję UTF-16.

## Ograniczenia

Nie rozwijamy jeszcze dat bez jawnej etykiety, godzin bez jawnej etykiety, godzin z sekundami, ułamków ani zakresów dawek. Jednostki złożone są obsługiwane wyłącznie w jawnej allowliście TTS-01N; nieznane warianty pozostają bez zmian. Adresy nie są rozpoznawane jako struktura; ich liczby mogą zostać odczytane jak zwykłe liczebniki, dlatego ten etap nie jest przeznaczony do bezpośredniego odczytu danych adresowych. Liczby poza zakresem 0–9999 pozostają cyframi. Nieoznaczone daty i godziny, zapisy dziesiętne i proporcje pozostają bez zmian; wyjątki obejmują wyłącznie jawnie oznaczone daty i godziny opisane powyżej. Odmiana żeńska i nijaka działa tylko dla jawnie wpisanych form i zgodnych klas liczebnika; mianownik męskoosobowy jest ograniczony do dokładnych wartości 2–4 i jawnego słownika; przypadki zależne poza jawnie obsługiwanym biernikiem rodzaju żeńskiego dla wartości 1, niejednoznaczne formy biernika oraz liczebniki porządkowe poza listą pozostają cyframi lub wymagają osobnej reguły. Jednostki złożone są rozwijane wyłącznie dla jawnych allowlist TTS-01N (mg/dl, mg/kg, mg/kg/dobę, ml/h, mmol/l) i TTS-01O (µmol/l, μmol/l, umol/l, ng/ml, mEq/l, IU/ml, U/l); nieznane i dłuższe warianty pozostają w całości niezmienione. Proporcje i zakresy dawek nadal są zachowywane bez rozwijania, aby uniknąć częściowego, mylącego odczytu. Przed zastosowaniem w dokumentacji klinicznej wymagane są dodatkowe testy językowe i przegląd ekspercki. Nie dodano runtime syntezy, wag głosu ani odtwarzania audio.


## Planowanie prozodii — etap TTS-01H

Normalizacja zwraca teraz również `prosodyPlan`, czyli plan fraz do syntezy. Plan zachowuje mapowanie zakresów UTF-16 do źródła i nie dopisuje do tekstu znaczników pauzy ani emocji.

- Frazy są rozdzielane na granicach przecinków, średników, dwukropków, zdań i akapitów.
- Chronione są przecinki dziesiętne, godziny nieoznaczone i typowe skróty. Jawnie oznaczone godziny cyfrowe są normalizowane przed planowaniem prozodii, a nieoznaczone zapisy HH:MM zachowują dwukropek bez dzielenia frazy.
- Pauzy mają jawne, testowane wartości początkowe.
- Zwolnienie i wyraźniejsza artykulacja są stosowane do ostrzeżeń, instrukcji i wartości medycznych w profilu MEDICAL.
- Długie neutralne frazy mogą być nieznacznie przyspieszone.
- Pytania zamknięte rozpoczynające się od „czy” mogą otrzymać rosnącą intonację; pytania otwarte nie są automatycznie oznaczane jako rosnące.
- Plan zachowuje zakresy akcentowania ważnych słów dla backendów, które obsługują akcent na poziomie słowa.

To jest heurystyczny plan wykonania, a nie pełny analizator składniowy ani model emocji. Wartości tempa i pauz wymagają strojenia odsłuchowego na urządzeniach.

Preferowany kandydat ONNX do prototypu ekspresji: polski Matcha-TTS-PL z tokenami zakresu wysokości, tempa i intonacji pytania. Mapowanie tokenów jest przypisane do konkretnego checkpointu. Piper VITS pozostaje wariantem lżejszym; RHVoice — zapasowym dostawcą Android TTS. Pełna ekspresja emocjonalna i akcentowanie słów wymagają modelu z odpowiednimi etykietami i możliwościami; sam klasyczny Piper/Matcha nie zapewnia dowolnych emocji.


## Granice zakresów UTF-16 i pary surogatów

Metoda `sourceRangeForOutput(startUtf16, endUtf16)` przyjmuje indeksy UTF-16 zgodne z `String.length`, `indexOf` i zakresami dopasowań Kotlin/JVM. Odrzuca jednak początek lub koniec zakresu umieszczony pomiędzy wysokim i niskim surogatem. Dzięki temu zaznaczenie nie może zwrócić połowy znaku spoza podstawowej płaszczyzny wielojęzycznej (np. emoji). Cały znak zajmuje dwie jednostki UTF-16 i jest mapowany jako niepodzielny zakres.

Testy regresyjne obejmują obie niedozwolone granice oraz zachowanie dokładnego mapowania znaku uzupełniającego po wcześniejszej zamianie skrótu. Mapowanie źródłowe nadal używa indeksów UTF-16, a nie indeksów punktów kodowych ani bajtów UTF-8.

## Identyfikatory i liczebniki w dokumentach

- Samodzielny numer z zerami wiodącymi zachowuje wszystkie cyfry (np. numer sprawy `007`). Pojedyncze zero i dzień w oznaczonej dacie mają odrębne reguły.
- Podkreślenie przed liczbą wiąże ją z identyfikatorem. Normalizator zachowuje m.in. `ID_5mg/kg` w całości.
- W miejscowniku obsługiwane są formy „świadkach”, „pełnomocnikach” i „wnioskodawcach”, np. „o dwudziestu trzech pełnomocnikach”.
- W narzędniku forma dwójki zależy od rzeczownika, np. „z dwiema pełnomocniczkami” oraz „z dwoma świadkami”.
- Celownik obejmuje adresatów korespondencji, np. „doręczono dwóm świadkom”. Dla form spoza obsługiwanego zakresu normalizator zachowuje cyfrę.
- Żeńskie formy „wnioskodawczyniach” i „pełnomocniczkach” również uruchamiają miejscownik, np. „o trzech wnioskodawczyniach”.
- Skróty otoczone granicami wyrazu mogą być rozwijane. Podkreślenie chroni składniki nazw plików i identyfikatorów, np. `np._wersja`.
- Samodzielne liczebniki są chronione także przy znaku minus U+2212. Zapisy `−5` i `7−2` zachowują cyfry.

Po rozwinięciu skrótu „O godz.” zakres etykiety jest odrębny od zakresu godziny. W tekście „😀 O godz. 08:05” zaznaczenie słów „ósmej zero pięć” wskazuje dokładnie „08:05”, również przy kilku odstępach lub przy braku odstępu po kropce.

W zakresach „od … do …” i „między … a …” liczba może bezpośrednio
poprzedzać jednostkę. Normalizator zachowuje oba końce takiego zakresu,
np. „od 2mg do 4mg” oraz „między 1,5mg/kg a 3mg/kg”.

Poza zakresami rozwinięta nazwa jednostki jest oddzielona od liczby także
przy zwartej pisowni źródła („2mg” → „2 miligramy”). Wstawiony odstęp
i rozwinięcie wskazują źródłowy symbol jednostki, a cyfry zachowują własne
pozycje UTF-16.

Jeśli dolna granica zakresu zakończonego łącznikiem lub myślnikiem zawiera
jednostkę, oba końce zachowują zapis źródłowy, także przy powtórzeniu
jednostki („2mg–4mg”, „1,5 ml/h — 3 ml/h”).

Odmiana jednostki przy całkowitej wartości korzysta z ostatnich dwóch cyfr
i osobnego sprawdzenia wartości jeden. Dzięki temu nawet liczba przekraczająca
zakres Long nie wymaga konwersji całego ciągu na liczbę wielkiej precyzji.

## Odstępy w liczbach i jednostkach

Spacja nierozdzielająca (U+00A0) i wąska spacja nierozdzielająca (U+202F) pozwalają rozpoznać jednostki tak samo jak zwykła spacja. Odstęp przed jednostką zachowuje oryginalny znak i pozycję UTF-16. W zapisie z grupami po trzy cyfry, takim jak `1 234 mg`, cały pomiar pozostaje w formie źródłowej. Dotyczy to również części dziesiętnej i jednostek złożonych.

Data kropkowana i godzina po jawnej etykiecie muszą kończyć się na granicy całego tokenu. Formy takie jak `data: 05.03.2026_archiwum`, `data: 05.03.2026.2` i `godzina 08:05+01:00` zachowują zapis źródłowy. Kropka kończąca zdanie pozostaje poza mapowaniem rozwinięcia.

### Wielkość liter w symbolach jednostek

Reguły rozróżniają m.in. `mg` i `Mg` oraz `mL` i `ML`. Dla obsługiwanych oznaczeń litra dopuszczają oba warianty, np. `mg/dL`, `mg/dl`, `ng/mL` i `ng/ml`. Przy niejednoznacznej pisowni pozostawiają całą liczbę, symbol jednostki oraz oryginalne pozycje UTF-16. Odstępy wokół ukośnika są dozwolone.

Jednostka prosta po liczbie z grupami tysięcy zachowuje zapis źródłowy, np. `1 001 mg`. Ostatnia grupa cyfr nie wystarcza do doboru formy jednostki dla całej liczby. Test obejmuje również spację nierozdzielającą, wąską spację nierozdzielającą, część dziesiętną i zakres źródłowy po emoji.
