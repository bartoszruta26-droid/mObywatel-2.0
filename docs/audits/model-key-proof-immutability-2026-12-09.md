<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Niezmienność wyników autoryzacji cyklu kluczy modeli

**Data:** 9 grudnia 2026. **Właściciel zakresu:** MASTER-01-02.
**Ustalenie:** MODEL_LIFECYCLE_PROOF_MUTABILITY.
**Stan:** implementacja i regresje JVM gotowe; pełne CI i scalenie do odbioru.

## Ustalenie

Typy `AuthorizedAiReleaseKeyTransitionSignature` i
`AuthorizedAiReleaseKeyRevocationSignature` miały wewnętrzne konstruktory,
ale jako klasy danych udostępniały publiczne, wygenerowane `copy()`.
Pozwalało to zastępować pola obiektu już oznaczonego jako autoryzowany.
Ponadto `record.usages` przechowywało listę bez niezmiennej kopii:
zmiana elementu albo modyfikacja listy źródłowej zmieniała odczytywane
zastosowania klucza po utworzeniu wyniku.

Walidator cyklu kluczy przyjmuje taki wynik jako potwierdzenie wcześniejszej
weryfikacji podpisu i uprawnień wystawcy. Niezmienność tego wyniku jest więc
częścią kontraktu między magazynem zaufania a walidatorem.

## Naprawa

- Oba wyniki są zwykłymi klasami z zachowanymi wewnętrznymi konstruktorami
  i właściwościami. Nie generują fabryk `copy()`.
- Rekord przejścia zawiera własną kopię `usages`, opakowaną w listę
  niemodyfikowalną. Elementy i pozostałe pola są niezmiennymi wartościami.
- Rekord unieważnienia nie ma kolekcji wymagającej takiej kopii.
- W obecnych wywołaniach nie stwierdzono zależności od destrukturyzacji,
  wygenerowanego `copy()` lub strukturalnej równości obu wyników.

[Commit implementacji](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/78b92dd9ff8c58bb35601792e0d9c92956b6317b)
ma drzewo `f9cfc48424e02528a311944c88991a844b13b0b0`, identyczne
z lokalnie zweryfikowanym kodem.

## Weryfikacja

Przed poprawką: **13 testów, 3 niepowodzenia**. Nowe regresje potwierdziły
publiczne fabryki kopii, modyfikowalność zastosowań zweryfikowanego wyniku
oraz zależność od listy źródłowej.

Po poprawce: **79/79 testów JVM**, Kotlin 2.2.21, JUnit 4.13.2, target JVM 17.
Skompilowano 13 rzeczywistych plików produkcyjnych; sprawdzono:

- `ModelManifestTrustStoreLifecycleVerificationTest`;
- `AiReleaseKeyLifecycleStateValidatorTest`;
- `AiReleaseKeyLifecycleRecordParserTest`;
- `ModelManifestTrustStoreTest`.

Niezależny przegląd nie znalazł istotnego błędu w tym zakresie.
`git diff --check` przechodzi. Testy JVM nie zastępują pełnego CI aktualnej
głowy i nie oznaczają zamknięcia całego MASTER-01-02.

## Granice wniosku

W sprawdzonej bazie `131eb29fa719bcadd2bd0a3376a885081f47c83e` nie znaleziono
produkcyjnych wywołań aktualizacji stanu przez ten walidator. Obecny
`VerifiedAiModelCatalog` sam weryfikuje oryginalne bajty i podpis manifestu
oraz ponownie sprawdza dowód zaufania. Nie wykazano obejścia produkcyjnej
instalacji manifestu. Ta dostawa wzmacnia kontrakt API przed dalszą integracją
cyklu kluczy; nie podłącza trwałych aktualizacji jego stanu.
