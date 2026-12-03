// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Pochodzenie manifestu modelu — implementacja etapu

## Zakres

Ten etap wymusza typowany dowód pochodzenia manifestu na granicy instalacji i aktywacji modelu. Nie dodaje runtime inferencji ani nie pobiera wag.

## Łańcuch zaufania

1. `ModelManifestTrustStore` weryfikuje dokładne bajty pakietu kluczy podpisane przypiętym kluczem root.
2. Magazyn sprawdza pakiet względem `ModelTrustVersionAnchor`: wersję monotoniczną oraz SHA-256 dokładnych bajtów podpisanego pakietu.
3. Manifest jest weryfikowany podpisem RSA/SHA-256 przez klucz o statusie `ACTIVE` z aktualnego pakietu.
4. `ModelManifestProvenance` wiąże SHA-256 dokładnych bajtów manifestu UTF-8, identyfikator klucza podpisującego, wersję pakietu zaufania i SHA-256 dokładnych bajtów tego pakietu.
5. `VerifiedAiModelCatalog.verify(...)` jest jedyną publiczną drogą utworzenia katalogu dopuszczonego do instalacji. Konstruktor pozostaje prywatny.
6. `ModelInstallationCoordinator` przyjmuje `VerifiedAiModelCatalog`, a nie ogólny `AiModelCatalog`. Ponownie weryfikuje dowód po pobraniu i przed zapisem artefaktu, przed rejestracją oraz przed aktywacją.
7. Krótka operacja zapisu rejestru/aktywacji odbywa się pod blokadą magazynu zaufania, aby rotacja lub unieważnienie nie mogły przeplatać się z zatwierdzeniem lokalnego stanu.

## Ograniczenia wejścia kryptograficznego

Publiczny `SignedModelManifestVerifier` ogranicza rozmiar klucza X.509 do 16 KiB, dopuszcza RSA 2048–8192 bitów i wylicza maksymalną długość Base64 podpisu z rozmiaru modułu RSA. Długość zakodowanego wejścia jest sprawdzana przed dekodowaniem; długość bajtowa podpisu jest sprawdzana przed wywołaniem `Signature.verify`.

## Zachowanie przy zmianie zaufania

- Zmiana pakietu kluczy zmienia checkpoint, a więc unieważnia wcześniej utworzony dowód, nawet gdy ten sam klucz pozostaje aktywny.
- Unieważnienie klucza powoduje błąd ponownej weryfikacji.
- Jeżeli zaufanie zmieni się podczas pobierania, instalacja kończy się odmową przed zapisaniem artefaktu i rekordu.
- Jeżeli klucz zostanie unieważniony po instalacji, aktywacja jest odrzucana. Sam plik zainstalowanego artefaktu nie jest automatycznie usuwany; pozostaje nieaktywny do jawnej, bezpiecznej obsługi porządkowej.

## Świeżość manifestu i replay

Ten etap wiąże katalog z dokładnymi bajtami i bieżącym pakietem kluczy, ale nie wprowadza jeszcze monotonicznego numeru rewizji samego manifestu. Starszy manifest, który nadal ma poprawny podpis aktywnego klucza, może być ponownie zweryfikowany. Przed podłączeniem zdalnego katalogu do instalacji trzeba dodać i zakotwiczyć wersję/revizję manifestu albo równoważny uwierzytelniony checkpoint świeżości. Nie należy utożsamiać dowodu integralności z dowodem aktualności.

## Granica ochrony przed rollbackiem

`ModelTrustVersionAnchor` nadal jest kontraktem. Testowy kotwicznik pamięciowy nie jest implementacją produkcyjną. Nie dostarczono jeszcze przypiętego produkcyjnego klucza root, produkcyjnego niezależnego i odpornego na rollback dostawcy checkpointu sprzętowego albo uwierzytelnionego zewnętrznego oraz polityki odzyskiwania i walidacji na urządzeniu fizycznym.

Prywatny plik aplikacji, nawet z podpisem i atomowym zapisem, nie zapewnia ochrony przed przywróceniem starej kopii danych na urządzeniu zrootowanym. Ten etap nie deklaruje pełnej ochrony anti-rollback.

## Zgodność i testy

Implementacja pozostaje w module Android/Kotlin używającym Java 17 i `minSdk 26`; nie dodaje bibliotek natywnych ani zależności runtime.

Testy obejmują odrzucenie nadmiernie długiego Base64 przed dekodowaniem, powiązanie dowodu z manifestem i dokładnym checkpointem, unieważnienie dowodu po rotacji pakietu, odmowę instalacji przy unieważnieniu klucza podczas pobierania oraz odmowę aktywacji już zainstalowanego artefaktu po unieważnieniu klucza.

Wersja schematu, rewizja, rozmiar artefaktu i podany limit RAM wymagają liczb całkowitych mieszczących się w typie Long. Parser weryfikuje wersję przed zwężeniem typu. Podane ograniczenia ABI, języki i możliwości wymagają tablic tekstów. Pomyłka typu w `requiredAbis` odrzuca manifest, aby uszkodzone ograniczenie sprzętowe nie zostało potraktowane jako pusta lista. Brak opcjonalnej tablicy zachowuje dotychczasowe znaczenie.


## Niezmienność tożsamości kluczy

W kolejnych pakietach root-signed każdy wcześniej znany `keyId` musi pozostać obecny z tym samym materiałem klucza publicznego. Status `REVOKED` jest terminalny; wpis pozostaje jako podpisany tombstone. Rotacja używa nowego identyfikatora. Reguła jest sprawdzana przy przejściu z poprzedniego zapisanego pakietu do kandydata, a testy obejmują reaktywację, usunięcie tombstone'u i ponowne przypisanie identyfikatora.
