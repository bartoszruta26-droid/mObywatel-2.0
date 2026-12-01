<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Walidacja ciągłości rotacji i unieważnień kluczy AI

## Status

Etap implementuje deterministyczny, bezstanowy względem platformy walidator przejść pomiędzy już uwierzytelnionymi rekordami cyklu życia kluczy. Stan wejściowy i wynikowy są niemutowalnymi wartościami JVM. Nie jest to jeszcze trwały magazyn cyklu życia ani produkcyjny mechanizm anti-rollback.

Kod:
- `AiReleaseKeyLifecycleStateValidator.kt`
- `AiReleaseKeyLifecycleStateValidatorTest.kt`

## Granica zaufania

Walidator przyjmuje wyłącznie:
- `AuthorizedAiReleaseKeyTransitionSignature`;
- `AuthorizedAiReleaseKeyRevocationSignature`;
- stan początkowy zbudowany z niezależnie uwierzytelnionego materiału bootstrap.

W zwykłym przepływie obiekty `Authorized...` pochodzą z `ModelManifestTrustStore.verifyAuthorizedTransition` albo `verifyAuthorizedRevocation`. Konstruktor tych obiektów ma widoczność wewnętrzną. Sam parser lub sam weryfikator podpisu nie wystarcza do utworzenia zaufanego przejścia.

Każdy stan wiąże:
- epokę root;
- identyfikator repozytorium i produktu;
- dokładną wersję pakietu zaufania;
- SHA-256 dokładnych bajtów pakietu zaufania;
- osobną sekwencję i skrót ostatniego przejścia;
- osobną sekwencję i skrót ostatniego unieważnienia;
- graf tożsamości kluczy, ich zastosowań, okresów obowiązywania, rodziców i statusów.

Weryfikator odrzuca obiekt `Authorized...`, jeżeli został autoryzowany względem innej wersji lub skrótu pakietu zaufania niż stan wejściowy. Po zmianie pakietu zaufania stan cyklu życia wymaga jawnego odtworzenia lub ponownej autoryzacji.

## Reguły sekwencji

Dla przejść i unieważnień prowadzony jest odrębny łańcuch.

1. Sekwencja niższa od zaakceptowanej jest odrzucana jako rollback.
2. Ta sama sekwencja i ten sam SHA-256 dokładnych bajtów oznaczają idempotentne ponowienie najnowszego rekordu.
3. Ta sama sekwencja z innym SHA-256 jest odrzucana jako equivocation.
4. Nowy rekord musi mieć dokładnie sekwencję poprzednią plus jeden.
5. Rekord musi wskazywać skrót poprzedniego zaakceptowanego payloadu.
6. Brakującego ogniwa nie wolno zastąpić samą wyższą wartością sekwencji.
7. Zmiana epoki root jest odrzucana; wymaga odrębnej procedury odzyskiwania root.

Skrót jest obliczany przez parser z dokładnych bajtów payloadu, łącznie z końcowym LF. Walidator nie serializuje ponownie rekordu.

## Reguły przejścia

Dla nowego przejścia walidator wymaga:
- zgodności epoki, repozytorium i produktu;
- zgodności wystawcy z zaakceptowanym identyfikatorem i odciskiem SHA-256;
- aktywnego wystawcy oraz aktywnego łańcucha jego przodków;
- uprawnienia `TRANSITION`;
- czasu wystawienia mieszczącego się w okresie wystawcy;
- zastosowań następcy będących podzbiorem zastosowań wystawcy;
- nieużywanego wcześniej `subjectKeyId` i odcisku klucza;
- okresu następcy zawartego w okresie wystawcy;
- algorytmu następcy obsługiwanego obecnie przez weryfikator aplikacji.

Aktualny etap dopuszcza wyłącznie `SHA256withRSA` jako algorytm aktywnego klucza w grafie. Parser kanoniczny rozpoznaje również identyfikator `Ed25519`, ale nie oznacza to obsługi tego algorytmu. Rekord delegujący Ed25519 jest na tym etapie odrzucany.

Nowy klucz otrzymuje niezmienny rodzic równy wystawcy. Identyfikator i odcisk są unikatowe w całym stanie.

## Reguły unieważnienia

Dla nowego unieważnienia walidator wymaga:
- zgodności epoki, repozytorium i produktu;
- aktywnego wystawcy z pasującym odciskiem;
- uprawnienia `REVOCATION`;
- czasu wystawienia mieszczącego się w okresie wystawcy;
- istniejącego celu z dokładnie pasującym `keyId` i odciskiem;
- celu, który nie jest root i nie został wcześniej unieważniony.

Unieważnienie klucza delegowanego unieważnia również wszystkich jego potomków w grafie. Jest to konserwatywna polityka: potomek nie pozostaje aktywny po wycofaniu klucza, który go delegował. Wystawca nie może unieważnić własnego klucza ani jednego ze swoich przodków, jeżeli operacja objęłaby również wystawcę.

Unieważnienie root jest odrzucone. Odzyskiwanie root wymaga osobnego, provisionowanego mechanizmu i nie jest zwykłym rekordem v1.

## Czas i zakres

Walidator sprawdza:
- czy `issuedAtEpochSeconds` wystawcy mieści się w jego zadeklarowanym okresie;
- czy okres następcy mieści się w okresie wystawcy;
- czy rekord wskazuje dokładnie skonfigurowane repozytorium i produkt.

Nie odczytuje zegara i nie dowodzi, że delegacja jest aktualnie ważna. Nie sprawdza świeżości listy unieważnień względem serwera ani nie zastępuje polityki zaufanego czasu. Brak zaufanego źródła czasu nadal musi powodować odmowę operacji, dla której bieżąca ważność ma znaczenie.

## Wymagania integracji i trwałości

Walidator zwraca nową wartość stanu i nie zapisuje jej na dysk. Nie ma tu implementacji:
- trwałego dziennika przejść i unieważnień;
- atomowego compare-and-swap krotki epoka/sekwencje/skróty;
- dostawcy monotonicznej kotwicy odpornej na odtworzenie całego katalogu danych aplikacji;
- zaufanego źródła czasu;
- synchronizacji online i dowodu świeżości;
- odzyskiwania po kompromitacji root.

Wywołanie walidatora może być wykonane w krótkim callbacku `withAuthorizedTransition` lub `withAuthorizedRevocation`, aby autoryzacja i kontrola lokalnego pakietu zaufania pozostały w tej samej sekcji krytycznej. Samo zapisanie wyniku do pliku aplikacji nie zapewnia odporności na rollback. Nie wolno używać tego stanu jako jedynej podstawy aktywacji modelu, dopóki trwały zapis nie zostanie powiązany z niezależną monotoniczną kotwicą i przetestowany na urządzeniach.

## Testy regresyjne

Testy obejmują:
- poprawne przejście i utworzenie potomka;
- idempotentny replay najnowszego rekordu;
- rollback, lukę sekwencji, błędny poprzednik i equivocation;
- zmianę epoki, repozytorium i produktu;
- niezgodną wersję lub skrót pakietu zaufania;
- nieznanego, unieważnionego, nieuprawnionego wystawcę i niezgodny odcisk;
- próbę eskalacji zastosowań;
- nieobsługiwany algorytm następcy;
- przekroczenie okresu ważności wystawcy;
- ponowne użycie identyfikatora lub odcisku;
- unieważnienie celu i wszystkich potomków;
- replay i equivocation unieważnienia;
- nieznany cel, niezgodny odcisk i próbę unieważnienia root;
- odmowę kolejnego przejścia wystawcy już unieważnionego;
- próbę unieważnienia własnego przodka przez potomka;
- niezależność sekwencji przejść i unieważnień;
- duplikaty odcisków i cykle grafu wejściowego.

## Ograniczenia i kryterium gotowości

Ten etap jest walidatorem protokołu, nie dowodem produkcyjnej ochrony anti-rollback. Nie dostarcza klucza root, nie provisionuje kluczy, nie zapisuje monotonicznego stanu, nie aktywuje modeli i nie deklaruje zgodności z urządzeniami Android. Przed użyciem do instalacji lub aktywacji modeli konieczne są trwały dziennik, monotoniczna kotwica, testy awarii i odtworzenia, testy na wspieranych urządzeniach oraz niezależny przegląd kryptograficzny.
