<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Weryfikacja podpisów rekordów cyklu życia kluczy AI

## Status

Etap TKL-02 — ograniczona weryfikacja odłączonego podpisu RSA/SHA-256 dla kanonicznych rekordów przejścia i unieważnienia z TKL-01.

To jest prymityw kryptograficzny i zestaw testów JVM. Nie jest kompletnym weryfikatorem zaufania, nie aktywuje kluczy i nie zmienia magazynu zaufania.

## Zakres implementacji

AiReleaseKeyLifecycleSignatureVerifier udostępnia osobne wejścia:

- verifyTransitionSignature(...) — najpierw parsuje domenę ai-release-key-transition;
- verifyRevocationSignature(...) — najpierw parsuje domenę ai-release-key-revocation.

Obie metody sprawdzają:

1. kanoniczną strukturę i limit 4 KiB przez parser TKL-01;
2. rzeczywisty typ klucza wystawcy — obecnie wyłącznie RSA;
3. długość modułu RSA 2048–8192 bitów;
4. minimalny nieparzysty wykładnik publiczny 65537;
5. limit kodowania X.509 klucza publicznego 16 KiB;
6. zgodność SHA-256 kodowania klucza publicznego z odciskiem wystawcy w payloadzie;
7. limit długości Base64 wynikający z modułu RSA;
8. dokładną długość podpisu i kanoniczne kodowanie standard Base64;
9. jednorazową kopię wejściowego ByteArray, aby parser i weryfikator nie obserwowały różnych treści przy równoczesnej modyfikacji przez wywołującego;
10. podpis SHA256withRSA nad dokładnymi bajtami tej kopii, łącznie z końcowym LF.

Algorytm podpisu wynika z rzeczywistego typu przekazanego klucza, a nie z pola transportowego ani z subjectAlgorithm. To ostatnie pole opisuje algorytm klucza następcy, nie algorytm podpisu wystawcy.

## Granice zaufania — krytyczne

Pomyślna weryfikacja dowodzi wyłącznie, że:

- przekazany klucz RSA odpowiada odciskowi wystawcy w rekordzie;
- podpis RSA/SHA-256 jest poprawny dla dokładnych bajtów payloadu.

Nie dowodzi, że klucz:

- pochodzi z root-authenticated magazynu;
- ma status ACTIVE;
- ma uprawnienie transition albo revocation;
- jest dopuszczony dla wskazanego repozytorium i produktu;
- należy do aktualnej epoki i sekwencji;
- nie został unieważniony w nowszym rekordzie;
- jest częścią kompletnego łańcucha delegacji;
- jest aktualny względem niezależnej kotwicy.

Dlatego API nie zwraca typu Trusted ani Authorized. Wywołujący musi pozyskać klucz z niezależnie uwierzytelnionego magazynu i sprawdzić jego uprawnienia przed uznaniem rekordu za zaufany.

Obecny ModelManifestTrustStore przechowuje aktywne klucze RSA, lecz jego format pakietu nie zawiera jeszcze jawnych uprawnień zastosowań dla rekordów cyklu życia. Nie wolno używać samego trustedKey(keyId) jako dowodu uprawnienia do rotacji lub unieważniania. Następny etap musi dodać wersjonowane, podpisane przez root uprawnienia i atomowy odczyt klucza wraz z zakresem zastosowania.

## Algorytmy i zgodność platformy

- Zaimplementowano wyłącznie RSA z SHA-256, zgodnie z obecnym magazynem kluczy.
- Parser TKL-01 może rozpoznać identyfikator Ed25519 dla klucza następcy, ale ten etap nie implementuje weryfikacji podpisu Ed25519 ani nie deklaruje dostępności tego algorytmu na Androidzie minSdk 26.
- Testy tego etapu są testami JVM. Sukces kompilacji Android nie jest dowodem dostępności dostawcy kryptograficznego na każdym urządzeniu.
- Nie ustanowiono produkcyjnego klucza root ani dostawcy kotwicy monotonicznej.

## Testy regresyjne

Testy obejmują:

- poprawny podpis przejścia i unieważnienia;
- zmianę payloadu po podpisaniu;
- podpis innego klucza;
- niezgodność odcisku klucza mimo poprawnego podpisu;
- podpis obliczony bez końcowego LF;
- niekanoniczny i nadmiernie długi Base64;
- podpis o błędnej długości;
- zbyt słaby klucz RSA;
- klucz nie-RSA;
- błędną domenę protokołu.

## Następny wymagany etap

Przed połączeniem tego prymitywu z magazynem należy:

1. rozszerzyć podpisany przez root format pakietu kluczy o jawne, zamknięte uprawnienia manifest, checkpoint, transition i revocation;
2. zachować zgodność wyłącznie w trybie ograniczonym: pakiet bez uprawnień może służyć do dotychczasowego podpisywania manifestów, ale nie może autoryzować rekordów TKL;
3. dodać atomową metodę magazynu, która pod jedną blokadą sprawdza status, uprawnienie, keyId, odcisk i zwraca wynik weryfikacji;
4. dopiero potem zbudować walidator kompletnego łańcucha, zakresu repozytorium/produktu, epoki, sekwencji, idempotencji i equivocation;
5. podłączyć atomową aktualizację krotki kotwicy bez deklarowania produkcyjnej ochrony anti-rollback, dopóki nie istnieje niezależny monotoniczny dostawca.

Do czasu zakończenia tych etapów rekordy pozostają nieufne, a ten moduł nie może samodzielnie powodować zmiany stanu magazynu.
