// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Cykl życia kluczy autorytetu wydawniczego AI

## Status i zakres

Dokument definiuje wymagania projektowe dla rotacji, delegowania i unieważniania kluczy używanych do podpisywania manifestów modeli oraz checkpointów świeżości. Jest specyfikacją przedimplementacyjną. Nie dostarcza klucza produkcyjnego, nie ustanawia zaufania do żadnego konkretnego wydawcy i nie zmienia zachowania aplikacji.

Protokół musi być wdrażany jako osobna, wersjonowana warstwa nad weryfikatorem podpisu i monotoniczną kotwicą świeżości. Do czasu implementacji i testów nie wolno deklarować obsługi rotacji ani unieważniania w aplikacji.

## Model kluczy

1. **Klucz root** — długoterminowy klucz zaufania, którego odcisk jest dostarczony aplikacji zaufanym kanałem poza katalogiem modeli. Klucz prywatny root pozostaje offline i nie podpisuje codziennych manifestów.
2. **Klucz wydawniczy** — krótkoterminowy klucz operacyjny podpisujący manifesty i checkpointy. Jest delegowany przez root lub przez uprawniony klucz nadrzędny zgodnie z ograniczeniami delegacji.
3. **Klucz awaryjny** — odrębny klucz odzyskiwania, przechowywany offline i objęty udokumentowaną procedurą wieloosobowej kontroli.
4. Każdy klucz ma niepowtarzalny `keyId`, algorytm, odcisk SHA-256 klucza publicznego, zakres zastosowania, numer epoki, okres obowiązywania i status.

Preferowane jest oddzielenie kluczy do podpisywania manifestów, checkpointów i metadanych unieważnień. Podpis musi być związany z domeną protokołu i konkretnym zastosowaniem, aby wykluczyć użycie podpisu z jednego celu w innym. Dla checkpointu manifestu aplikacja wymaga podpisanego pola `domain=ai-model-manifest-checkpoint` w schemacie 2; pole jest częścią dokładnych bajtów podpisu. Każdy inny typ obiektu musi używać własnej, niezamiennej domeny i wersji schematu.

## Kanoniczny rekord delegacji i rotacji

Wersja produkcyjna protokołu musi określić jeden kanoniczny format bajtów (kodowanie, kolejność pól, zakończenia linii, normalizację i limity). Nie wolno podpisywać niejednoznacznego JSON bez formalnej kanonikalizacji.

Rekord delegacji/rotacji powinien zawierać co najmniej:

- wersję schematu i identyfikator domeny protokołu, np. `ai-release-key-transition`;
- monotoniczny numer epoki oraz numer sekwencyjny;
- `keyId` i odcisk SHA-256 klucza poprzedzającego;
- `keyId`, algorytm i odcisk SHA-256 klucza następcy;
- dozwolone zastosowania następcy (manifest, checkpoint, lista unieważnień);
- zakres wersji/repozytorium/produktów, dla których delegacja jest ważna;
- czas rozpoczęcia i zakończenia delegacji;
- identyfikator poprzedniego rekordu przejścia oraz skrót jego dokładnych podpisanych bajtów;
- przyczynę przejścia i politykę okresu nakładania się kluczy;
- podpis uprawnionego klucza nadrzędnego.

Weryfikator musi sprawdzić podpis w kontekście właściwej domeny, relację następstwa, dozwolone zastosowanie, epokę, zakres i okres ważności. Nie wolno akceptować samodzielnie przedstawionego nowego klucza bez łańcucha zaufania prowadzącego do przypiętego root.

## Procedura zwykłej rotacji

1. Wygenerować nowy klucz wydawniczy w zatwierdzonym środowisku i opublikować jego klucz publiczny oraz odcisk.
2. Przygotować rekord przejścia podpisany kluczem nadrzędnym. W okresie nakładania obydwa klucze mogą być akceptowane wyłącznie wtedy, gdy polityka przejścia wyraźnie na to zezwala.
3. Opublikować rekord przejścia w niezależnym kanale dystrybucji i w katalogu, który sam nie stanowi źródła zaufania.
4. Klient weryfikuje pełny łańcuch do przypiętego root, zakres i monotoniczną epokę/sekwencję.
5. Po zakończeniu okresu przejściowego stary klucz przestaje podpisywać nowe obiekty. Weryfikacja historycznych artefaktów może pozostać możliwa, ale nie może umożliwiać instalacji lub aktywacji artefaktów wycofanych albo unieważnionych.
6. Stan epoki i skrótu ostatniego zaakceptowanego rekordu jest zapisywany atomowo w kotwicy odpornej na rollback.

Nie wolno obniżać epoki w ramach zwykłej rotacji. Powtórzenie tego samego numeru epoki z innym skrótem rekordu oznacza konflikt (equivocation) i musi zakończyć się odmową aktualizacji z alarmem diagnostycznym.

## Unieważnianie

Unieważnienie jest osobnym, podpisanym obiektem o własnym monotonicznym numerze sekwencyjnym. Musi wskazywać:

- unieważniany `keyId` i odcisk klucza;
- zakres unieważnienia (od teraz albo od wskazanego czasu/epoki);
- przyczynę w kontrolowanym słowniku, bez ujawniania danych wrażliwych;
- numer sekwencyjny, czas publikacji i opcjonalny termin ponownej oceny;
- identyfikator i skrót poprzedniego obiektu unieważnień;
- podpis klucza uprawnionego do unieważniania.

Klient nie może zaakceptować starszej listy unieważnień po zaakceptowaniu nowszej. Konflikt dwóch różnych list o tej samej sekwencji jest błędem bezpieczeństwa. Unieważnienie klucza powinno domyślnie blokować nowe podpisy; wpływ na historyczne artefakty musi wynikać z jawnej polityki incydentu.

Lista unieważnień wymaga świeżości. Podpisana, lecz stara lista nie dowodzi, że od tego czasu nie opublikowano nowego unieważnienia. Operacje wysokiego ryzyka wymagają online odświeżenia lub innego, jawnie określonego mechanizmu świeżości.

## Kompromitacja root i odzyskiwanie

Rotacja klucza wydawniczego nie rozwiązuje kompromitacji root. Odzyskiwanie root wymaga osobnego mechanizmu ustanowionego przy pierwszym provisionowaniu, np. zestawu kluczy odzyskiwania z progiem podpisów (m-of-n), rozdzielonych administracyjnie i przechowywanych offline.

Procedura odzyskiwania musi określać:
- minimalny próg niezależnych podpisów;
- sposób dystrybucji nowego root poza dotychczasowym kanałem;
- nową epokę zaufania i unieważnienie poprzedniego root;
- zachowanie urządzeń offline i procedurę bezpiecznej ponownej rejestracji;
- audyt działań i testy ćwiczeń odzyskiwania.

Jeżeli urządzenie nie potrafi zweryfikować przejścia root zgodnie z wcześniej provisionowaną polityką, powinno przejść w tryb fail-closed dla operacji wymagających zaufania do nowych modeli. Nie wolno automatycznie ufać kluczowi pobranemu z tego samego serwera, którego autentyczność ma on potwierdzać.

## Trwały stan i odporność na rollback

Stan klienta powinien obejmować co najmniej najwyższą zaakceptowaną epokę root, najwyższą sekwencję delegacji, najwyższą sekwencję unieważnień oraz skróty ostatnich zaakceptowanych rekordów. Aktualizacja stanu i zatwierdzenie odpowiedniej operacji muszą być transakcyjne albo zaprojektowane tak, by awaria nie mogła przywrócić starszego stanu zaufania.

Zwykłe preferencje aplikacji, plik JSON w katalogu danych ani kopia zapasowa przywracana przez użytkownika nie stanowią samodzielnie odpornej na rollback kotwicy. Właściwości sprzętowe Android Keystore/KeyMint należy deklarować dopiero po potwierdzeniu dostępności na obsługiwanych urządzeniach i testach konkretnej implementacji.

## Wymagane testy przed wdrożeniem

- poprawna rotacja i łańcuch delegacji;
- odrzucenie niepodpisanego, błędnie podpisanego i obcego klucza;
- odrzucenie niższej epoki/sekwencji oraz konfliktu tej samej sekwencji;
- wygaśnięcie delegacji i niedozwolone zastosowanie klucza;
- unieważnienie klucza wydawniczego i odrzucenie podpisów po dacie skuteczności;
- odrzucenie starszej listy unieważnień i konfliktu list;
- przerwanie procesu w każdym punkcie aktualizacji stanu;
- odzyskanie po awarii bez cofnięcia epoki;
- rotacja podczas pracy offline i bezpieczna odmowa operacji wymagającej świeżych danych;
- próby pominięcia kontroli domeny podpisu (cross-protocol substitution);
- odzyskiwanie po kompromitacji klucza wydawniczego oraz osobno root.

## Kryteria akceptacji

Implementację można uznać za gotową dopiero wtedy, gdy format jest wersjonowany i kanoniczny, klucze są provisionowane poza kanałem katalogu, łańcuchy i unieważnienia są weryfikowane, stan jest atomowy i odporny na rollback w określonym modelu zagrożeń, a testy obejmują awarie i konflikty. Dokumentacja musi wskazywać ograniczenia urządzeń zrootowanych, zegara i łączności.

Do tego czasu PR implementujący sam weryfikator checkpointu nie może być opisywany jako kompletna infrastruktura zaufania AI.
