<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Autoryzowana weryfikacja rekordów cyklu życia kluczy AI

## Status

Etap TKL-04 — połączenie kanonicznego parsera i weryfikatora RSA/SHA-256 z root-podpisanym magazynem kluczy oraz wersjonowanymi uprawnieniami.

Zmiana łączy kontrakty opracowane w etapach parsera rekordów, weryfikacji podpisów, uprawnień zastosowań i ścisłego dekodowania pakietów. Nie scala żadnego PR i nie zmienia `main`.

## Granica autoryzacji

Weryfikacja rekordu wymaga jednocześnie:

1. poprawnego formatu kanonicznego i właściwej domeny rekordu;
2. klucza wystawcy istniejącego w aktualnym pakiecie zaufania;
3. statusu wystawcy `ACTIVE`;
4. jawnego uprawnienia `transition` albo `revocation`, zależnie od rodzaju rekordu;
5. poprawnego podpisu RSA/SHA-256 nad dokładnymi oryginalnymi bajtami payloadu, łącznie z końcowym LF;
6. zgodności odcisku klucza wystawcy z rekordem.

Pakiet v1 pozostaje zgodny wstecznie, ale jego aktywne klucze mają wyłącznie uprawnienie `manifest`. Uprawnienia cyklu życia wymagają jawnego wpisu w schemacie v2.

## API

`ModelManifestTrustStore.verifyAuthorizedTransition(payloadBytes, signatureBase64)`:

- kopiuje wejściowe bajty;
- parsuje rekord `ai-release-key-transition`;
- pobiera wystawcę z aktualnego pakietu zaufania;
- wymaga uprawnienia `TRANSITION`;
- sprawdza podpis na tej samej kopii bajtów;
- wymaga, aby delegowane zastosowania były podzbiorem zastosowań wystawcy;
- zwraca `AuthorizedAiReleaseKeyTransitionSignature` z rekordem i wersją/skrótem pakietu użytego do autoryzacji.

`verifyAuthorizedRevocation(...)` analogicznie wymaga `REVOCATION` i zwraca `AuthorizedAiReleaseKeyRevocationSignature`.

Odczyt pakietu, kontrola statusu i zastosowań oraz weryfikacja podpisu odbywają się pod tą samą blokadą co aktualizacja magazynu. Unieważnienie nie może wejść pomiędzy wybór klucza a zakończenie sprawdzenia podpisu.
Jeżeli wywołujący ma następnie zatwierdzić krótki lokalny zapis stanu, powinien użyć `withAuthorizedTransition(...)` albo `withAuthorizedRevocation(...)`. Callback działa nadal pod blokadą magazynu, więc instalacja nowego pakietu lub unieważnienie nie może wejść między autoryzację a lokalny commit. Callback nie może wykonywać sieciowych ani długotrwałych operacji; wrapper zwrócony przez zwykłe `verifyAuthorized...` nie powinien być przechowywany i zatwierdzany później bez ponownej kontroli aktualności.

## Delegowanie uprawnień

Rekord przejścia może delegować wyłącznie zastosowania, które ma sam wystawca. Przykładowo wystawca z samym `transition` nie może nadać następcy `manifest` ani `revocation`.

To ograniczenie dotyczy deklarowanego zakresu delegacji. Pełna walidacja następcy wymaga jeszcze porównania identyfikatora, algorytmu i odcisku klucza z rekordem oraz aktualnym stanem łańcucha.

## Testy regresyjne

Testy obejmują:

- autoryzację przejścia przez klucz z `transition`;
- odmowę dla klucza manifest-only;
- odmowę eskalacji delegowanych zastosowań;
- autoryzację unieważnienia wyłącznie przez `revocation`;
- odmowę dla klucza mającego wyłącznie `transition`;
- zachowanie manifest-only dla schematu v1;
- odmowę dla wystawcy o statusie `REVOKED`;
- odmowę po zmianie payloadu już po podpisaniu;
- powiązanie wyniku z wersją i SHA-256 pakietu zaufania.

## Granice — czego ten etap nie dowodzi

Zwrócony typ oznacza wyłącznie: „podpis poprawny i wystawca autoryzowany do tego rodzaju rekordu w konkretnym pakiecie zaufania”.

Nie oznacza, że rekord został zaakceptowany do stanu. Osobny walidator musi sprawdzić:

- oczekiwaną epokę root;
- monotoniczną sekwencję i dokładny skrót poprzednika;
- brak replay i equivocation;
- zgodność `repositoryId` i `productId` z konfiguracją aplikacji;
- politykę czasu i okres ważności delegacji;
- ciągłość tożsamości klucza oraz terminalność unieważnienia;
- atomowe przejście całego stanu zaufania.

Nie ma produkcyjnego klucza root ani produkcyjnego dostawcy `ModelTrustVersionAnchor`. Testowy kotwicznik pamięciowy nie jest ochroną przed rollback. Nie deklaruje się produkcyjnej odporności na replay/rollback, odporności na urządzeniu zrootowanym ani kompatybilności kryptograficznej każdego urządzenia Android.

Weryfikacja obsługuje obecnie RSA/SHA-256. Parser może opisać algorytm następcy Ed25519, ale ten etap nie weryfikuje podpisów Ed25519.

## Zależności i walidacja

Gałąź jest oparta na head PR #270, który zawiera wersjonowane uprawnienia z #269 oraz ścisły dekoder JSON. Parser i weryfikator podpisów są przeniesione jako jawne pliki źródłowe z wcześniejszych etapów TKL-01/TKL-02.

Wymagane kontrole: testy JVM, walidacja DOCX, kompilacja debug APK, upload artefaktu i repository compliance. Sukces tych kontroli nie zastępuje testów na urządzeniu fizycznym ani zatwierdzenia produkcyjnego klucza root.
