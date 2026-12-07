// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Monotoniczna świeżość manifestu katalogu modeli

## Cel

Podpis RSA dowodzi, że manifest podpisał zaufany klucz i że bajty nie zostały zmienione. Nie dowodzi, że manifest jest najnowszy. Ten etap dodaje wymaganą rewizję manifestu i wiąże ją z niezależnym checkpointem.

## Format i walidacja

- Manifest może zawierać dodatnie pole `revision`, które jest częścią dokładnych podpisywanych bajtów.
- Parser zachowuje zgodność dla niepodpisanych katalogów używanych wyłącznie do prezentacji; brak rewizji lub rewizja niedodatnia powoduje odmowę utworzenia `VerifiedAiModelCatalog`.
- `ModelManifestCheckpoint` wiąże dodatnią rewizję z SHA-256 dokładnych bajtów manifestu.
- Weryfikacja wymaga zgodności rewizji i skrótu z `ModelManifestFreshnessAnchor`.
- `assertCurrent` i krótki zapis/aktywacja ponownie sprawdzają checkpoint. Aktualizacja checkpointu unieważnia wcześniejszy katalog.
- Ten sam numer rewizji z innym skrótem jest konfliktem (equivocation), a starsza rewizja jest replay/rollback.

## Kontrakt dostawcy checkpointu

Interfejs nie ma domyślnej implementacji produkcyjnej. Dostawca musi pobierać lub przechowywać checkpoint z niezależnego, uwierzytelnionego kanału wydawniczego, odrzucać cofnięcie rewizji i różne skróty dla tej samej rewizji oraz synchronizować aktualizacje z odczytem. Pierwszy checkpoint musi być provisionowany z zaufanego źródła; nie wolno inicjalizować go na podstawie pierwszego dowolnego manifestu z sieci, bo umożliwiłoby to replay przy pierwszym uruchomieniu.

Plik prywatny aplikacji nie spełnia wymagań anti-rollback na urządzeniu zrootowanym. Kontrakt sam w sobie nie stanowi sprzętowego licznika monotonicznego. Produkcyjny dostawca, klucz root, polityka odzyskiwania i test urządzeniowy pozostają osobnym wymaganiem.

## Testy

Testy jednostkowe pokrywają akceptację zgodnego checkpointu, odrzucenie starszego manifestu po przesunięciu checkpointu, odrzucenie equivocation dla tej samej rewizji oraz odmowę manifestu bez rewizji. Nie pobiera się ani nie aktywuje wag modeli.
