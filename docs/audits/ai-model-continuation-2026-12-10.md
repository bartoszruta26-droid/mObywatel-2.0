<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Kontynuacja napraw modeli AI — 10 grudnia 2026

**Stan: `implemented_on_branch_pending_main`.** Rozszerzony kandydat jest zapisany na gałęzi
[`fix/ai-model-repairs-20261210`](https://github.com/bartoszruta26-droid/mObywatel-2.0/tree/fix/ai-model-repairs-20261210)
w [commicie kodu `3c257313391bde2b464704157969ea8a9ac485ba`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/3c257313391bde2b464704157969ea8a9ac485ba).
Odczyt źródeł potwierdzono **10 grudnia o 06:18:12 Europe/Warsaw** (`2026-12-10T05:18:12Z`).
Nie utworzono nowego PR ani nie przesunięto źródeł #398/#399. Żadne szerokie zadanie MASTER nie zostało zamknięte.

## Zakres zmian

| Ustalenie | Właściciel | Wynik na gałęzi |
|---|---|---|
| `MODEL_STAGING_LOCK_WAIT_INTERRUPTION` | MASTER-01-02 | Oczekiwanie za inną instancją magazynu używa `lockInterruptibly()`. Przerwanie kończy oczekiwanie przed otwarciem kanału blokady i pracą na plikach roboczych; zachowana jest flaga przerwania i działająca instalacja. |
| `LLM_UTF8_TOKEN_BUDGET_SPLIT` | MASTER-01-01 | Limit tokenów może zakończyć generację w środku znaku UTF-8. Wynik `LENGTH` zachowuje cały poprawny tekst i pomija wyłącznie prawidłowy, niedokończony prefiks znaku, bez odczytu dodatkowego tokenu. |
| `MODEL_LIFECYCLE_PROOF_MUTABILITY` — zachowany zakres #399 | MASTER-01-02 | Zintegrowano historię i kod niezmiennych wyników autoryzacji kluczy: brak publicznego `copy()` wyniku oraz własna, niemodyfikowalna kopia zastosowań klucza. [Pierwotny audyt i jego walidacja](model-key-proof-immutability-2026-12-09.md) pozostają odrębnym dowodem. |

Poprawka UTF-8 nie łagodzi błędów danych. Nieprawidłowe prefiksy, w tym `ED A0` i `ED BF`,
nadal kończą żądanie kontrolowanym błędem. Sam stan `UNDERFLOW` dekodera nie wystarcza do
uznania prefiksu za poprawny. Rzeczywisty koniec strumienia z uciętym znakiem także pozostaje
błędem; łagodzenie dotyczy wyłącznie limitu `LENGTH`. Zachowano dopisanie kompletnego tekstu
wstrzymanego jako możliwy początek sekwencji stop, liczenie zużytych tokenów i zwolnienie zasobów.

Kandydat obejmuje również wcześniejszy wariant P2 instalatora: wynik instalacji odporny na
błędy obserwatorów i sprzątania, diagnostykę starszego API oraz odzyskiwanie rozpoznanych plików
roboczych. Nie przyjmuje automatycznie własności nieoznaczonych plików historycznych,
nieprawidłowych rekordów właściciela ani odmiennego formatu stagingu #398. Blokada magazynu
nie jest transakcją całego rejestru między procesami. Dowód klucza wzmacnia kontrakt API;
nie podłącza trwałych aktualizacji stanu walidatora ani nie dowodzi obejścia produkcyjnej
weryfikacji oryginalnych bajtów manifestu.

## Pochodzenie kandydata

Zachowano oba źródła, wcześniejszą historię dokumentacji i rozstrzygnięcie P2. Kolejność
zdalnych commitów jest następująca:

| Commit | Rola | Rodzice |
|---|---|---|
| [`397c6bec8bf8397680fc84c5d67ed130aab0e1b7`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/397c6bec8bf8397680fc84c5d67ed130aab0e1b7) | Połączenie bieżącego main z kandydatem P2 | `00248dddb06bc6b2809d6d18cc2a39027705c662`, `d3db3d52069d0982ffe61a8225d64653bac2de48` |
| [`275eb085e150ca085a408bcffe035dfa4c72b925`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/275eb085e150ca085a408bcffe035dfa4c72b925) | Zachowanie historii #399 | `397c6bec8bf8397680fc84c5d67ed130aab0e1b7`, `b01fe144ee4d1891872a710d6a916fd61d744cb5` |
| [`f037979814fbbeaf3fb87743a0095ea8ed1dd663`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/f037979814fbbeaf3fb87743a0095ea8ed1dd663) | Przerywalne oczekiwanie na blokadę magazynu | `275eb085e150ca085a408bcffe035dfa4c72b925` |
| [`3c257313391bde2b464704157969ea8a9ac485ba`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/3c257313391bde2b464704157969ea8a9ac485ba) | Poprawny koniec UTF-8 przy limicie tokenów | `f037979814fbbeaf3fb87743a0095ea8ed1dd663` |

API GitHub potwierdziło głowę gałęzi oraz drzewa i rodziców wszystkich czterech commitów.
Końcowe drzewo `b5444bf3107d96b00f162a9871da2ad66acbcefa` jest identyczne z drzewem
lokalnie testowanego commitu `cebfab40b4be22a3bc4d8be42d5aefce3eaf4ff9`.
Późniejszy zapis niniejszej dokumentacji nie jest nowym wynikiem testów aplikacji.

## Weryfikacja lokalna

**105/105 testów JVM, 0 błędów, 15,618 s.** Skompilowano 18 rzeczywistych plików
produkcyjnych i siedem plików testowych. Kotlin 2.2.21, JUnit 4.13.2, docelowo JVM 17;
kod adaptera używa coroutines 1.9.0. Zastosowano atrapy mostu natywnego.

| Klasa | Liczba testów |
|---|---:|
| `ModelCatalogInfrastructureTest` | 38 |
| `FileModelArtifactStagingTest` | 8 |
| `InstalledModelMaintenanceTest` | 7 |
| `VerifiedLlamaModelSourceTest` | 9 |
| `AiReleaseKeyLifecycleSignatureVerifierTest` | 11 |
| `ModelManifestTrustStoreLifecycleVerificationTest` | 13 |
| `LlamaCppProviderTest` | 19 |
| **Razem** | **105** |

W tej kontynuacji dodano **cztery metody regresyjne**: jedną dla przerwania oczekiwania
na blokadę i trzy dla końca UTF-8. Przed poprawkami odtworzono odpowiednio **8 testów /
1 niepowodzenie** oraz **19 testów / 2 niepowodzenia**. Po poprawkach zestawy celowane
przeszły **8/8** i **19/19**, a następnie wspólny zestaw **105/105**. Test nieprawidłowych
bajtów przy limicie przechodził już przed poprawką; zachowuje wymaganą surową walidację.

Tymczasowy katalog dowodów wykonania: `jvm-validation/runs/mobywatel-integration-xfzqndpz`
(`commands.json`, `compiler.log`, `junit.log`). Wynik dotyczy wskazanego wyżej drzewa kodu.
Historyczne **61/61** dla `d3db3d5…`, **79/79** dla pierwotnego zakresu niezmienności
oraz CI #397 zachowują własne wersje i zakresy; nie zastąpiono ich nową liczbą testów.

## Main, PR, CI i APK

- Zaobserwowany main to `00248dddb06bc6b2809d6d18cc2a39027705c662`, drzewo
  `82d13374d7f63775fb963a3815ffc1d24720b832`, po dokumentacyjnym #400.
  Ostatni pełny odbiór aplikacji i testowe APK nadal dotyczą
  `131eb29fa719bcadd2bd0a3376a885081f47c83e` po #397.
- #398 pozostaje otwarty i niezmieniony na `55deb7ebee39f2b60a8f0414b4549f57d6250b68`;
  odczytany stan scalania to `dirty`. Uzgodnienie jego źródła pozostaje odrębnym krokiem.
- #399 pozostaje otwarty i niezmieniony na `b01fe144ee4d1891872a710d6a916fd61d744cb5`;
  odczytany stan scalania to `clean`. Jego historia i kod są już w rozszerzonym kandydacie,
  ale PR nie został scalony do main.
- Każdy z tych dwóch PR miał historyczne **3/3 workflow i 4/4 kontrole** zakończone
  powodzeniem dla własnego testowanego połączenia z bazą `131eb29…`. To inne wersje
  niż obecny kandydat; tych wyników nie przypisuje się `3c257313…`.
- Dla nowej gałęzi API Actions zwróciło **0 przebiegów**. Zapis gałęzi bez PR nie pasuje
  do wyzwalaczy tych workflow. Nie uruchomiono Android CI, emulatora, natywnej inferencji
  ani kompilacji lub publikacji nowego APK.

## Następny krok

Zachować zapisany kandydat i przed integracją ponownie sprawdzić głowy main, #398 oraz #399.
Osobno uzgodnić źródło istniejącego #398, z zachowaniem obu historii i bez dublowania PR.
Odbiór właściwego kandydata, scalenie do main i ewentualne APK wymagają odrębnych dowodów;
w obecnym trybie kontynuacji kodu nie uruchamia się nowych workflow Androida.
MASTER-01-01 i MASTER-01-02 pozostają częściowe, a kolejka zachowuje 35 otwartych
zadań MASTER i jedno ukończone.

Rejestr strukturalny: `progress.aiModelRepairContinuation` w
[roadmapie JSON](../roadmaps/master-development-roadmap.json).
