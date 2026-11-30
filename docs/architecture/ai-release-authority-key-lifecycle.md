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

## Kanoniczny format przejścia klucza — wersja referencyjna 1

Poniższy format jest normatywnym kontraktem serializacji dla implementacji protokołu. Nie jest jeszcze parserem ani wdrożeniem rotacji w aplikacji.

### Bajty i podpis

- Kodowanie: wyłącznie ASCII; niedozwolony BOM, znaki spoza ASCII, tabulatory i spacje końcowe.
- Zakończenia linii: LF (0x0A); dokładnie jeden końcowy LF.
- Kolejność pól: dokładnie taka jak w schemacie; brak pól opcjonalnych, duplikatów i rozszerzeń.
- Liczby całkowite: zapis dziesiętny bez znaku plus, separatorów i zer wiodących; zero jest dozwolone wyłącznie w polu, dla którego opisano je jako wartość specjalną.
- Skróty: 64 małe znaki szesnastkowe SHA-256.
- Identyfikatory: ASCII, wzorzec [A-Za-z0-9][A-Za-z0-9._-]{0,63}; identyfikatory produktu dodatkowo zapisane małymi literami.
- Podpis jest odłączony od payloadu i obejmuje dokładne bajty payloadu, łącznie z końcowym LF. Podpisu nie wolno obliczać po parsowaniu i ponownej serializacji.
- Algorytm podpisu wybiera się z uwierzytelnionego rekordu klucza wystawcy, a nie z niezaufanego nagłówka transportowego. Implementacja musi mieć zamkniętą allowlistę algorytmów.
- Odcisk klucza publicznego jest SHA-256 bajtów DER SubjectPublicKeyInfo. Klient pobiera klucz jako osobny obiekt i sam oblicza odcisk; nie ufa odciskowi podanemu bez weryfikacji klucza.

### Payload przejścia

Wersja 1 ma dokładnie 18 pól w następującej kolejności:

~~~text
schemaVersion=1
domain=ai-release-key-transition
rootEpoch=1
sequence=1
issuerKeyId=root-release
issuerPublicKeySha256=<64 lowercase hex>
subjectKeyId=release-2026-q4
subjectAlgorithm=SHA256withRSA
subjectPublicKeySha256=<64 lowercase hex>
usages=checkpoint,manifest,transition
repositoryId=1432331942
productId=obywatel-android
issuedAtEpochSeconds=1800000000
notBeforeEpochSeconds=1800000300
notAfterEpochSeconds=1831536000
overlapUntilEpochSeconds=0
previousTransitionSha256=-
reason=scheduled-rotation
~~~

Wartości w przykładzie skrótów są symbolami zastępczymi; przykład pokazuje kolejność i składnię, a nie kompletny artefakt kryptograficzny.

Znaczenie i walidacja pól:

- rootEpoch: dodatnia epoka przypiętego root; zmienia się wyłącznie w procedurze odzyskiwania root.
- sequence: dodatnia, kolejna sekwencja przejścia w danej epoce root.
- issuerKeyId i issuerPublicKeySha256: wystawca musi istnieć w aktualnym magazynie zaufania, mieć status aktywny i uprawnienie transition.
- subjectKeyId i subjectPublicKeySha256: nowy klucz; identyfikator i odcisk nie mogą kolidować z innym kluczem, także unieważnionym.
- subjectAlgorithm: wyłącznie wartość z wersjonowanej allowlisty implementacji, początkowo SHA256withRSA albo Ed25519. Wpis w schemacie nie oznacza, że oba algorytmy są już obsługiwane przez aplikację.
- usages: niepusta, bezduplikatowa lista z dozwolonych wartości checkpoint, manifest, revocation, transition, uporządkowana rosnąco według ASCII i rozdzielona przecinkami bez spacji.
- repositoryId i productId: zakres delegacji; klient odrzuca rekord przeznaczony dla innego repozytorium lub produktu.
- issuedAtEpochSeconds, notBeforeEpochSeconds i notAfterEpochSeconds: dodatnie sekundy Unix. Wymagane: issuedAt <= notBefore < notAfter.
- overlapUntilEpochSeconds: 0 oznacza brak nakładania. W przeciwnym razie wartość musi mieścić się w przedziale [notBefore, notAfter]. Stary klucz może być akceptowany w okresie nakładania wyłącznie zgodnie z podpisaną polityką przejścia. Koniec nakładania nie może przekraczać notAfter poprzedniego klucza; klient sprawdza tę relację z już zweryfikowanego rekordu poprzednika.
- previousTransitionSha256: SHA-256 dokładnych bajtów poprzedniego payloadu przejścia. Wartość '-' jest dozwolona wyłącznie dla pierwszego przejścia w nowej epoce root.
- reason: zamknięty słownik: scheduled-rotation, incident-response albo policy-change.

Czas systemowy urządzenia nie jest samodzielnym źródłem zaufania do ważności delegacji. Jeżeli polityka wymaga decyzji na podstawie czasu, implementacja musi wskazać zaufane źródło czasu i zachowanie przy braku synchronizacji; w przeciwnym razie operacja wymagająca tej decyzji kończy się odmową.

### Payload unieważnienia

Unieważnienie ma osobną domenę i osobny łańcuch sekwencyjny. Wersja 1 ma dokładnie 14 pól:

~~~text
schemaVersion=1
domain=ai-release-key-revocation
rootEpoch=1
sequence=1
issuerKeyId=release-2026-q4
issuerPublicKeySha256=<64 lowercase hex>
revokedKeyId=release-2026-q3
revokedKeyPublicKeySha256=<64 lowercase hex>
scope=all
reason=compromised
issuedAtEpochSeconds=1800000600
previousRevocationSha256=-
repositoryId=1432331942
productId=obywatel-android
~~~

Wartości skrótów są symbolami zastępczymi. Wersja 1 dopuszcza wyłącznie scope=all, aby uniknąć niejednoznacznego częściowego unieważnienia. Rozszerzenie zakresu wymaga nowej wersji schematu.

Dozwolone reason: compromised, retired, superseded albo policy-violation. Wystawca musi mieć aktywne uprawnienie revocation. Rekord wskazuje zarówno keyId, jak i odcisk klucza, a klient wymaga zgodności obu wartości z magazynem zaufania.

Unieważnienie staje się skuteczne po zweryfikowaniu podpisu, łańcucha i atomowym zapisaniu nowej sekwencji oraz skrótu w zaufanej kotwicy. Pole issuedAtEpochSeconds służy do audytu; nie opóźnia skutku unieważnienia i nie jest dowodem świeżości. Wersja 1 nie obsługuje wyjątków dla historycznych artefaktów. Jeżeli potrzebne będzie zachowanie wybranych artefaktów, muszą one otrzymać osobne, jawne i podpisane wyjątki wiążące się z ich dokładnymi skrótami.

### Reguły łańcucha i aktualizacji kotwicy

Dla przejść i unieważnień klient prowadzi oddzielne sekwencje i skróty w obrębie epoki root:

1. Niższa epoka lub sekwencja oznacza próbę rollbacku i jest odrzucana.
2. Ta sama sekwencja i ten sam skrót oznaczają idempotentne ponowienie; nie zmieniają stanu.
3. Ta sama sekwencja i inny skrót oznaczają equivocation; klient odmawia i rejestruje błąd bezpieczeństwa.
4. Wyższa sekwencja jest akceptowana wyłącznie po zweryfikowaniu kompletnego łańcucha i zgodności previous*Sha256 z aktualnym skrótem. Brakującego ogniwa nie wolno zastępować samą wyższą liczbą.
5. Zmiana rootEpoch wymaga odrębnego, provisionowanego mechanizmu odzyskiwania root z progiem podpisów. Zwykła rotacja klucza wydawniczego nie może zmienić epoki root.
6. Zapis stanu powinien być operacją compare-and-swap obejmującą co najmniej rootEpoch, transitionSequence/hash i revocationSequence/hash. Jeżeli kotwica nie obsługuje atomowej aktualizacji krotki, implementacja musi użyć jawnego protokołu odzyskiwania po awarii, który nigdy nie obniża żadnej zaakceptowanej wartości.
7. Dopiero po trwałym zatwierdzeniu nowego stanu klient publikuje nowy magazyn zaufania do użycia przez instalator. Awaria przed zatwierdzeniem pozostawia stary stan; awaria po zatwierdzeniu musi odtworzyć dokładnie obiekt wskazany przez kotwicę.

Aktualny checkpoint manifestu z domeną ai-model-manifest-checkpoint wiąże skrót manifestu i nonce żądania, ale sam w sobie nie dowodzi świeżości listy unieważnień ani pakietu delegacji. Przed produkcyjnym użyciem katalogu checkpoint musi zostać rozszerzony lub uzupełniony o podpisane skróty aktualnego pakietu zaufania i listy unieważnień. Do tego czasu nie wolno deklarować, że klient offline zna najnowszy stan unieważnień.

### Minimalny zestaw wektorów parsera

Testy parsera powinny używać osobnych fixture'ów dla obu domen i sprawdzać:

- dokładną liczbę i kolejność pól, ASCII, LF i pojedynczy końcowy LF;
- odmowę dla BOM, CRLF, dodatkowego pola, duplikatu, pustej wartości i białych znaków;
- odmowę dla domeny obcej, nieznanej wersji schematu i niekanonicznych liczb;
- odmowę dla nieuporządkowanych, powtórzonych lub nieznanych usages;
- ponowne obliczenie odcisku DER SubjectPublicKeyInfo i porównanie go z payloadem;
- wystawcę bez właściwego uprawnienia, niezgodny produkt/repozytorium i kolizję keyId;
- granice notBefore/notAfter/overlap oraz brak wiarygodnego czasu;
- poprawny łańcuch, brakujące ogniwo, błędny previous*Sha256, rollback i equivocation;
- unieważnienie z prawidłowym wystawcą, niezgodnym odciskiem, starszą sekwencją i konfliktem tej samej sekwencji;
- awarię przed i po zatwierdzeniu kotwicy oraz odtworzenie bez obniżenia stanu.

Wektory serializacji z symbolami zastępczymi skrótów nie są wektorami poprawnego podpisu. Testy kryptograficzne muszą dodatkowo używać kontrolowanych kluczy testowych i sprawdzać podpis dokładnych bajtów, a testy urządzeniowe muszą potwierdzić rzeczywiste właściwości kotwicy.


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


## Implementacja parsera payloadów — etap TKL-01

Etap TKL-01 dodaje wyłącznie parser strukturalny kanonicznych payloadów wersji 1 dla domen `ai-release-key-transition` i `ai-release-key-revocation`. Parser wymaga dokładnej liczby i kolejności pól, drukowalnego ASCII, LF i pojedynczego końcowego LF, kanonicznych liczb dziesiętnych, małych skrótów SHA-256, identyfikatorów z zamkniętymi wzorcami oraz dozwolonych wartości słowników.

Parser dodatkowo sprawdza:
- zgodność `sequence=1` ze znacznikiem poprzednika `-`, a dla kolejnych sekwencji wymagany jest skrót poprzedniego payloadu;
- odrębność identyfikatora i odcisku klucza następcy od wystawcy;
- niepustą, bezduplikatową i rosnąco uporządkowaną listę zastosowań;
- relację `issuedAt <= notBefore < notAfter` oraz granice okresu nakładania;
- pełny zakres `scope=all` dla unieważnienia w wersji 1.

Wynik zawiera SHA-256 dokładnych bajtów payloadu, łącznie z końcowym LF. Nie jest to dowód autentyczności. Parser nie przyjmuje podpisu, nie weryfikuje podpisu ani odcisku DER klucza, nie sprawdza uprawnień wystawcy, kompletności łańcucha, świeżości, zgodności zakresu repozytorium z konfiguracją aplikacji ani stanu kotwicy. Zwrócone rekordy pozostają danymi niezaufanymi aż do osobnej weryfikacji podpisu nad tymi samymi, oryginalnymi bajtami i sprawdzenia autoryzacji wystawcy.

Schemat dopuszcza identyfikatory algorytmów `SHA256withRSA` i `Ed25519`, ale parser nie implementuje żadnego z tych algorytmów. Istniejący weryfikator checkpointu nadal używa RSA/SHA-256; nie deklarujemy obsługi Ed25519 w aplikacji.

Testy JVM obejmują kanoniczne rekordy obu domen, dokładny skrót bajtów, BOM, znaki spoza ASCII, CRLF, brak/podwójny LF, pola brakujące, dodatkowe, powtórzone i przestawione, domenę i wersję, identyfikatory, skróty, algorytmy, zastosowania, liczby, granice czasu, sekwencje i zakres unieważnienia.

Ten etap nie implementuje weryfikacji kryptograficznej rekordów przejścia/unieważnienia, magazynu zaufania opartego na tych rekordach, aktualizacji atomowej krotki sekwencji ani odpornej na rollback kotwicy. Nie zmienia kluczy, nie pobiera modeli i nie aktywuje modeli.
