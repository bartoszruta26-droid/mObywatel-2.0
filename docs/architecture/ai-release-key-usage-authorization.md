<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Jawne uprawnienia zastosowań kluczy wydawniczych AI

## Status

Etap TKL-03 — wersjonowane uprawnienia kluczy w root-podpisanym pakiecie zaufania.

Ta zmiana rozszerza wyłącznie walidację i odczyt magazynu kluczy. Nie podłącza jeszcze weryfikatora rekordów przejścia/unieważnienia do magazynu i nie aktualizuje stanu rotacji.

## Schemat pakietu

### Wersja 1 — zgodność wsteczna

Wpis klucza zawiera dotychczasowe pola `keyId`, `publicKeyX509` i `status`.

Ponieważ schemat v1 nie koduje uprawnień, każdy aktywny wpis otrzymuje wyłącznie domyślne uprawnienie:

- `manifest`

Brak pola `usages` nie może być interpretowany jako „wszystkie uprawnienia”. Pole `usages` w pakiecie v1 jest odrzucane jako niewersjonowane rozszerzenie.

### Wersja 2 — jawne uprawnienia

Pakiet v2 zachowuje główne pola `schemaVersion`, `version` i `keys`. Obiekt główny ma dokładnie te trzy pola.

Każdy wpis klucza zawiera dokładnie:

- `keyId`;
- `publicKeyX509`;
- `status`;
- `usages`.

`usages` jest niepustą tablicą unikalnych wartości tekstowych uporządkowanych rosnąco według ASCII. Dozwolone wartości:

| Wartość | Znaczenie |
|---|---|
| `checkpoint` | Weryfikacja checkpointów |
| `manifest` | Weryfikacja manifestów modeli |
| `revocation` | Wystawianie rekordów unieważnienia |
| `transition` | Wystawianie rekordów przejścia/delegacji |

Przykładowa kolejność tablicy:

```json
{
  "schemaVersion": 2,
  "version": 2,
  "keys": [
    {
      "keyId": "release-lifecycle-2026",
      "publicKeyX509": "<base64 DER SubjectPublicKeyInfo>",
      "status": "ACTIVE",
      "usages": ["checkpoint", "manifest", "revocation", "transition"]
    }
  ]
}
```

Przykład jest ilustracyjny. Wdrożenie wymaga podpisu root nad dokładnymi bajtami UTF-8 całego pakietu; nie wolno parsować i ponownie serializować pakietu przed weryfikacją podpisu.

## Polityka migracji i niezmienność uprawnień

- Pakiet v1 pozostaje poprawny i jest interpretowany jako manifest-only.
- Migracja do v2 musi jawnie wpisać `manifest` dla zachowanych kluczy v1.
- Istniejący `keyId` nie może uzyskać nowych uprawnień w późniejszym pakiecie. Zmiana materiału klucza nadal wymaga nowego `keyId`.
- Uprawnienia istniejącego klucza mogą zostać ograniczone, ale nie rozszerzone.
- Nowe uprawnienia wymagają nowej tożsamości klucza i osobnego wpisu podpisanego przez root.
- Status `REVOKED` pozostaje terminalny; unieważniony klucz nie jest zwracany dla żadnego zastosowania.
- Nieznane, puste, powtórzone lub nieuporządkowane wartości `usages` są odrzucane.

Polityka „nowy klucz dla rozszerzenia uprawnień” ogranicza ryzyko niezamierzonego awansu klucza, który wcześniej był używany wyłącznie do podpisywania manifestów.

## API magazynu

`trustedKey(keyId)` pozostaje zgodnym wstecznie skrótem dla zastosowania `MANIFEST`. Nie jest ogólnym mechanizmem autoryzacji.

`trustedKeyForUsage(keyId, usage)` zwraca aktywny klucz wraz z jawnie przyznanym zbiorem zastosowań albo `null`, jeżeli:

- wpis nie istnieje;
- wpis ma status `REVOKED`;
- pakiet nie przyznaje żądanego zastosowania.

`verifyManifest` korzysta wyłącznie z `MANIFEST`. Samo posiadanie klucza w magazynie nie uprawnia do podpisywania delegacji lub unieważnień.

## Granice bezpieczeństwa

Ten etap:

- nie provisionuje ani nie zmienia klucza root;
- nie weryfikuje rekordów TKL-01 i nie wywołuje jeszcze weryfikatora TKL-02;
- nie sprawdza kompletności łańcucha delegacji, epoki, sekwencji, czasu ani zakresu repozytorium/produktu;
- nie ustanawia świeżości listy unieważnień;
- nie dostarcza produkcyjnego dostawcy `ModelTrustVersionAnchor`;
- nie dowodzi odporności na przywrócenie starszego obrazu danych ani na rollback na urządzeniu zrootowanym.

`ModelTrustVersionAnchor` nadal jest kontraktem. Testowy dostawca pamięciowy potwierdza logikę jednostkową, nie właściwości sprzętu. Produkcyjnej ochrony anti-rollback nie deklarujemy.

## Testy

Testy JVM obejmują:

- zgodność v1 i domyślne manifest-only;
- jawne uprawnienia v2;
- brak pola, nieznane, puste, powtórzone i nieuporządkowane zastosowania;
- odrzucenie niewersjonowanego pola w v1;
- brak możliwości rozszerzenia uprawnień istniejącego `keyId`;
- dodanie nowej tożsamości z uprawnieniami cyklu życia;
- odmowę dla klucza unieważnionego;
- wymóg uprawnienia `manifest` podczas weryfikacji manifestu.

Testy nie zastępują przeglądu protokołu, testów integracyjnych ani walidacji na urządzeniu fizycznym.

## Dodatkowa walidacja jednoznaczności JSON

Magazyn dekoduje podpisany pakiet oraz lokalną kopertę przez `StrictJsonObjectDecoder`:

- wejście jest ograniczone rozmiarem przed dekodowaniem;
- UTF-8 jest dekodowany w trybie ścisłym; błędne sekwencje nie są zastępowane znakiem U+FFFD;
- nazwy pól są sprawdzane rekurencyjnie w każdym obiekcie;
- porównanie nazw następuje po dekodowaniu sekwencji JSON, więc równoważne zapisy z użyciem `\\uXXXX` nie omijają wykrywania duplikatów;
- dodatkowe dane po głównym obiekcie są odrzucane;
- maksymalna głębokość zagnieżdżenia wynosi 32, aby ograniczyć rekurencyjne zużycie stosu;
- pola `schemaVersion` i `version` muszą być kanonicznymi tokenami całkowitymi JSON; wartości ułamkowe i wykładnicze są odrzucane.

Weryfikacja podpisu nadal obejmuje dokładne oryginalne bajty. Dekoder nie normalizuje ani nie serializuje ponownie danych przed sprawdzeniem podpisu. Ścisłe dekodowanie ogranicza różnice interpretacji między parserami, ale nie zastępuje podpisu root ani przeglądu protokołu.
