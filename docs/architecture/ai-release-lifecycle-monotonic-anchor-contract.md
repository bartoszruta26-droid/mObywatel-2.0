<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Kontrakt monotonicznej kotwicy cyklu życia kluczy AI

## Status

Ten etap definiuje typ checkpointu, kontrakt dostawcy kotwicy i wspólną politykę monotoniczności. Nie dostarcza produkcyjnego dostawcy sprzętowego ani zdalnego. Nie deklaruje produkcyjnej ochrony przed rollback.

Kod:
- `AiReleaseKeyLifecycleAnchor.kt`
- `AiReleaseKeyLifecycleCheckpointPolicyTest.kt`

## Zawartość checkpointu

Checkpoint wiąże w jednej wartości:
- epokę root;
- identyfikator repozytorium i produktu;
- wersję i SHA-256 dokładnych bajtów pakietu zaufania;
- sekwencję i SHA-256 ostatniego zaakceptowanego przejścia;
- sekwencję i SHA-256 ostatniego zaakceptowanego unieważnienia.

Sekwencje przejść i unieważnień są niezależne, ale muszą być przechowywane i odczytywane jako jedna krotka. Checkpoint można utworzyć bezpośrednio z zaakceptowanego `AiReleaseKeyLifecycleState`.

## Kontrakt dostawcy

`AiReleaseKeyLifecycleAnchor` rozszerza istniejący `ModelTrustVersionAnchor`. Implementacja produkcyjna musi:
- używać tego samego monotonicznego magazynu dla wersji pakietu zaufania i krotki cyklu życia;
- atomowo odczytywać, porównywać i zatwierdzać wszystkie pola;
- przechowywać stan poza domeną odtwarzania danych aplikacji;
- zapewniać odporność na przywrócenie starszej kopii danych aplikacji i obrazu urządzenia;
- odrzucać rollback, equivocation i pominięcie sekwencji;
- zwracać sukces dopiero po trwałym zatwierdzeniu;
- odmawiać operacji, gdy dostawca jest niedostępny lub nie może potwierdzić stanu.

Dopuszczalny kierunek implementacji to zweryfikowany sprzętowy mechanizm monotoniczny dostępny na konkretnym urządzeniu albo uwierzytelniony zewnętrzny checkpoint związany z urządzeniem/instalacją. Sama sygnatura, atomowy rename, szyfrowanie pliku lub prywatny katalog aplikacji nie spełniają wymogu.

Nie ma domyślnej implementacji plikowej ani pamięciowej. Testy używają wyłącznie polityki wartościowej; nie dowodzą właściwości dostawcy sprzętowego lub zdalnego.

## Wiązanie z dokładnym poprzednikiem (CAS)

Kontrakt `advanceLifecycleCheckpoint(expected, next)` przyjmuje pełną krotkę
`expected`, na której wcześniej wykonano walidację podpisanego rekordu.
Dostawca musi w **jednej izolowanej i trwałej transakcji**:

1. odczytać bieżącą krotkę z zaufanego magazynu;
2. porównać **wszystkie** pola z `expected` (w tym oba skróty łańcuchów);
3. wywołać `AiReleaseKeyLifecycleCheckpointPolicy.validateCompareAndSwap(stored, expected, next)`;
4. zatwierdzić `next` tylko przy pełnej zgodności i zwrócić sukces dopiero po trwałym zapisie.

Inny zapis, rozbieżny poprzednik, brak magazynu lub niepewny wynik zatwierdzenia
powodują odmowę bez modyfikacji checkpointu. Nie wolno ponawiać operacji na
nowym stanie bez ponownej weryfikacji podpisanego rekordu. Testy obejmują
rozbieżny skrót przy tej samej sekwencji, poprawny poprzednik, przestarzały
poprzednik i próbę cofnięcia sekwencji. Są to **testy kontraktu**, a nie
testy produkcyjnej atomowości, odporności na przywrócenie kopii czy sprzętu.

## Polityka awansu checkpointu

`AiReleaseKeyLifecycleCheckpointPolicy.validateAdvance` wymaga:

1. tej samej epoki root; odzyskiwanie root jest osobną procedurą;
2. niezmiennego zakresu repozytorium i produktu;
3. niezmniejszającej się wersji pakietu zaufania;
4. tego samego skrótu przy tej samej wersji pakietu zaufania;
5. niezmniejszającej się sekwencji przejść;
6. niezmniejszającej się sekwencji unieważnień;
7. identycznego skrótu przy niezmienionej sekwencji każdego łańcucha;
8. wzrostu każdej sekwencji najwyżej o jedno ogniwo w pojedynczym zatwierdzeniu.

Ostatni warunek wymusza trwałe zatwierdzanie kolejnych rekordów bez pomijania pośrednich checkpointów. Ciągłość poprzednika, autoryzację podpisu i zakres rekordu nadal weryfikuje odpowiednio parser, magazyn zaufania i `AiReleaseKeyLifecycleStateValidator`.

## Zmiana pakietu zaufania

Checkpoint cyklu życia zawiera wersję i skrót pakietu zaufania. Po aktualizacji pakietu obie kotwice muszą wskazywać dokładnie tę samą parę. Jeżeli aktualizacja jednego zapisu nastąpi przed drugim, system ma odmawiać operacji zależnych od cyklu życia aż do uzyskania zgodnego stanu.

Nie wolno traktować zgodności jednego pliku jako dowodu atomowości dwóch niezależnych zapisów. Implementacja musi udokumentować sposób odzyskiwania po awarii pomiędzy aktualizacjami i zachować fail-closed.

## Ograniczenia

W repozytorium nie ma jeszcze:
- dostawcy Android Keystore/StrongBox z potwierdzoną gwarancją monotoniczności;
- zdalnego, uwierzytelnionego punktu kontrolnego z wiązaniem urządzenia;
- implementacji atomowego magazynu produkcyjnego;
- testów odtworzenia obrazu systemu, przywrócenia backupu, resetu aplikacji i awarii zasilania;
- dowodu, że konkretne urządzenie zapewnia wymagane właściwości.

Android Keystore sam w sobie nie jest automatycznie monotonicznym licznikiem. Przed implementacją trzeba potwierdzić konkretny mechanizm, API, model zagrożeń i zachowanie na wspieranych urządzeniach.

## Kryteria akceptacji przyszłego dostawcy

Dostawca nie może zostać uznany za produkcyjny bez:
- dokumentacji źródła zaufania i jego powiązania z urządzeniem;
- atomowego compare-and-swap całej krotki;
- testów rollbacku, equivocation, przerwania zapisu i odtworzenia backupu;
- testów po reinstalacji, aktualizacji APK i przywróceniu danych;
- testów na każdym wspieranym poziomie API i sprzęcie;
- niezależnego przeglądu bezpieczeństwa.

Do czasu spełnienia tych kryteriów platforma może raportować wyłącznie walidację logiczną w pamięci, bez deklaracji produkcyjnej ochrony anti-rollback.

## Regresja transakcyjna na JVM

`SqliteLifecycleCheckpointTest` używa tymczasowej bazy SQLite i fikcyjnego checkpointu.
Dwa niezależne połączenia konkurują o zapis dwóch różnych następców tej samej krotki.
Warunek SQL porównuje wszystkie pola poprzednika. Test odczytuje zwycięski checkpoint
przez nowe połączenie. Drugi scenariusz zamyka połączenie przed zatwierdzeniem,
sprawdza poprzednika po ponownym otwarciu i odrzucenie zapisu z rozbieżnym skrótem.
SQLite jest wyłącznie dostawcą testowym. Osobnej weryfikacji wymagają awaria zasilania,
przywrócenie kopii oraz trwałość zaufanej kotwicy poza danymi aplikacji.

Test odtworzenia kopiuje zamkniętą, tymczasową bazę sprzed awansu i przywraca
ją po zatwierdzeniu następcy. Dostawca lokalny odrzuca wtedy zapis oparty na
nowszym poprzedniku, ale ponownie przyjmuje już raz wykonane przejście. To
odtwarzalna granica lokalnego CAS. Wdrożenie wymaga trwałego porównania
z kotwicą spoza domeny odtwarzania kopii.

Scenariusz utraty potwierdzenia po zatwierdzeniu transakcji odtwarza żądanie
na nowym połączeniu SQLite. Ten sam poprzednik nie może ponownie zatwierdzić
tej samej operacji ani innego następcy. Odczyt wskazuje stan pierwszej
zatwierdzonej transakcji. Test modeluje restart wywołującego po zapisie.

Test izolacji SQLite utrzymuje otwartą transakcję pierwszego połączenia. Niezależny odczyt widzi poprzednika, a zapis przy zerowym czasie oczekiwania zwraca `SQLITE_BUSY`. Po zatwierdzeniu pierwszej transakcji ponowienie z pierwotną krotką aktualizuje zero wierszy. Scenariusz dotyczy lokalnej bazy testowej. Ochrona po odtworzeniu całej bazy wymaga niezależnej zaufanej kotwicy.

W trybie WAL czytelnik może nadal widzieć starą krotkę po zatwierdzeniu następcy przez inną transakcję. Test SQLite utrzymuje taki odczyt, sprawdza odrzucenie próby zapisu, kończy starą transakcję i ponawia CAS z pierwotnym poprzednikiem. Oczekuje zera zmienionych wierszy i zachowania kompletnej krotki zwycięzcy.

Test JDBC uruchamia osobną maszynę JVM nad tymczasową bazą i kończy ją natychmiast po zapisie warunkowym, przed lub po `commit()`. Nowe połączenie sprawdza dokładną krotkę i odrzucenie ponowienia ze starym poprzednikiem po zatwierdzeniu. Próba dotyczy śmierci procesu. Odporność na utratę zasilania i przywrócenie danych aplikacji wymaga odrębnej weryfikacji.
