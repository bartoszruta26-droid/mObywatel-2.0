<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Zamrożony wzorzec migracji dokumentów

`official_document_content-schema5.json` jest dokładną kopią historycznego agregatu
z commitu `746e2649ddb4d82f9d3b382c0eadf354892c69d8`, którego pełna walidacja Androida
zakończyła się powodzeniem. Plik należy wyłącznie do APK testów instrumentacyjnych.

- Źródłowy Git blob: `2ee76388acdc8d2aad7712a10fc5f37c747bc88e`.
- SHA-256: `3a2e81ad523212fe008ec8a15c3e4de70482835dd82e9ccc906a1e049fe8a17f`.
- Schemat 5, 255 historycznych dokumentów.
- Dowód CI: https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48319578350.

Nie aktualizować wzorca na podstawie bieżących plików tylko po to, aby test przeszedł.
Test sprawdza jego sumę, wszystkie historyczne ID, klucze, wartości i kolejność tablic,
a dla nowych dokumentów zgodność indeksu i podstawową kompletność. Kolejność kluczy
obiektów JSON nie ma znaczenia. Zamierzona przyszła migracja wymaga jawnego,
oddzielnie przejrzanego kontraktu; nie może pomijać dokumentów lub pól.

## Dlaczego osobny plik

Runtime odczytuje `src/main/assets/content/documents/official/<id>.json` przez
`BundledOfficialContent`. Stary `src/main/assets/content/official_document_content.json`
nie jest źródłem runtime. Commit `ee9bd1244a086ec825dca4033e1b7d01648f9cab`
zmienił w nim trzy wartości: `common_rights_nonparliamentary_mandate_act.defaults.f0`
oraz `common_rights_nonparliamentary_competency_scheme.defaults.f0` i `.f1`.
Podzielone zasoby pozostały niezmienione. Porównanie z edytowaną kopią przestało
więc sprawdzać historyczny wzorzec migracji.

Późniejsze zmiany starego agregatu zachowano bez nadpisywania. Ta naprawa nie wybiera
nowej treści prawnej ani nie przenosi jej do runtime; ustala jednoznaczne, sprawdzalne
źródło oczekiwań testu. Aktualizacje działających formularzy należy wykonywać
w kanonicznych podzielonych zasobach i obejmować właściwym przeglądem treści.
