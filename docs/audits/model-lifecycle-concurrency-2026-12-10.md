<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Modele AI: kolejność instalacji, aktywacji i usuwania

**10 grudnia 2026, 07:06:12 Europe/Warsaw. Stan: `implemented_on_branch_pending_main`.**
[Commit `0843cbba2bda29a934b9a6ed44bbe9ee2126e8b5`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/0843cbba2bda29a934b9a6ed44bbe9ee2126e8b5)
na istniejącej gałęzi `fix/ai-model-repairs-20261210` naprawia ustalenie
`MODEL_INSTALL_CONCURRENT_REGISTRY_COMMIT` w `MASTER-01-02`. Punktem wyjścia jest
`626c8e5702f78a2c1c274cd0a7eece94a6390edc`, czyli poprzednia dostawa
[limitów szkicu i ścisłego JSON](draft-template-limits-and-json-2026-12-10.md).

## Potwierdzony problem

Koordynator sprawdzał brak rekordu na początku instalacji. Między opublikowaniem
`model.bin` a późniejszym `registry.upsert` inny koordynator mógł odzyskać ten plik
i zakończyć własną instalację. Monitor `@Synchronized` jednego koordynatora nie
chronił przed drugą instancją używającą tych samych ścieżek.

Odtworzono trzy skutki na rzeczywistych wątkach JVM:

| Przeplot przed naprawą | Skutek |
|---|---|
| A publikuje plik; B zapisuje rekord i aktywuje model; A zapisuje swój rekord | Aktywny rekord B ze znacznikiem czasu 222 zostaje zastąpiony nieaktywnym rekordem A ze znacznikiem 111. |
| A publikuje plik; B instaluje i usuwa model; A kończy zapis | A zwraca sukces i zapisuje rekord wskazujący na usunięty plik. |
| A publikuje plik; B go rejestruje; zmienia się zaufanie przed zatwierdzeniem A | Wycofanie A usuwa artefakt należący już do prawidłowo zapisanego rekordu B. |

Zatrzymanie A wykorzystuje istniejący callback zegara po publikacji, przed zapisem
rejestru. B ma odrębne instancje koordynatora, magazynu i rejestru dla tych samych
ścieżek. Pierwsze odtworzenie dało 41 testów i 3 błędy nowych regresji, bez timeoutów.

## Wdrożona zmiana

`FileInstalledModelRegistry.withModelOperation` współdzieli przerywalną blokadę według
kanonicznej ścieżki rejestru, identyfikatora modelu i wersji. Obejmuje ona całą
instalację wraz z zatwierdzaniem, wycofaniem i sprzątaniem oraz aktywację i usuwanie
tej wersji. Druga operacja czeka do zakończenia pierwszej, a następnie odczytuje
aktualny stan. Powtórne `install` zachowuje dotychczasowy błąd już zarejestrowanej wersji.

Blokada konkretnej wersji jest zajmowana przed blokadami zaufania, rejestru i magazynu.
Pobieranie oraz hashowanie nie trzymają blokady zaufania ani monitora całego rejestru.
Nowa blokada nie serializuje różnych modeli lub wersji; współdzielony downloader,
magazyn lub krótki zapis rejestru nadal mogą mieć własną synchronizację.

Usunięto zewnętrzne monitory `@Synchronized` koordynatora, które mogłyby tworzyć cykl
oczekiwania z nową blokadą i callbackiem. Stan pojedynczej instalacji jest lokalny
dla wywołania. Usuwanie uzyskuje blokadę raz, w `FileInstalledModelMaintenance`;
koordynator tylko do niego deleguje. Nie zmieniano formatu rejestru, mechanizmu
publikacji pliku ani dotychczasowego pierwszeństwa wyjątków i zachowania rollbacku.

Przerwanie oczekiwania odtwarza flagę przerwania i zgłasza `InterruptedException`
przed rozpoczęciem operacji. Ponowne wejście tego samego wątku do operacji na tej
samej wersji jest odrzucane, dzięki czemu callback nie omija ochrony. Uzyskana
blokada jest zwalniana w `finally`, także przy błędzie lub anulowaniu operacji.

## Weryfikacja

Docelowe regresje dopuszczają oba prawidłowe porządki: B kończy się przed wznowieniem
A albo czeka, aż A zakończy całą operację. W pierwszym przypadku zachowują pierwotne
wymagania ochrony wyniku B; w drugim sprawdzają wynik A oraz późniejszą aktywację,
usunięcie lub zmianę zaufania. Kolejkowanie nie jest traktowane jako błąd testu.

Do trzech regresji przeplotu dodano przerwanie oczekującej instalacji bez jej skutków
ubocznych, niezależną instalację innego modelu oraz odrzucenie ponownego wejścia.
Przed zmianą produkcji docelowe **44 testy wykazały 5 błędów nowych scenariuszy**;
przypadek innego modelu i wszystkie 38 wcześniejszych testów przeszły.

| Zestaw po poprawce | Wynik | Nowe metody |
|---|---:|---:|
| `ModelCatalogInfrastructureTest` | 44/44 | 6 |
| `InstalledModelMaintenanceTest` | 7/7 | 0 |
| Razem, jeden wspólny przebieg | **51/51** | **6** |

W istniejącej regresji usuwania wywołano maintenance bez testowego zagnieżdżenia
wewnątrz monitora rejestru, aby zachować właściwą kolejność blokad. Nadal sprawdza
ona oczekiwanie na transakcję rejestru i odmowę usunięcia właśnie aktywowanego modelu.

Kompilacja obejmowała 13 rzeczywistych plików produkcyjnych i 2 testowe. Kotlin 2.2.21,
JUnit 4.13.2, JVM target 17; wspólny przebieg JUnit trwał **10,043 s**, zero błędów.
Niezależny przegląd kolejności blokad, przerwania, pełnego sprzątania i pierwszeństwa
wyjątków nie wykazał blokera. `git diff --check` przechodzi.

Tymczasowe logi i dokładne polecenia w `jvm-validation/runs/`:

- pierwsze odtworzenie 41/3: `mobywatel-next-cyxq9lz6`;
- docelowe regresje przed poprawką 44/5, 10,573 s: `mobywatel-next-lzmfcrwz`;
- wspólny odbiór po poprawce 51/51: `mobywatel-next-ftgl6iap`.

## Pochodzenie, zakres i dalszy rozwój

Zdalny commit ma rodzica `626c8e5702f78a2c1c274cd0a7eece94a6390edc` i drzewo
`3f737e6400bd3c1022bc33912daf706fae2f9178`, identyczne z lokalnym commitem kodu
`b2ad1bada3fb1dad9087ab4962e4d8fb686703c6`. API potwierdziło te dane, głowę gałęzi
i zero przebiegów Actions dla gałęzi napraw. Bloby pięciu plików zapisano w
`progress.modelLifecycleRepairContinuation` w roadmapie JSON.

Gwarancja dotyczy jednego procesu, wspólnego kanonicznego rejestru i operacji przez
koordynator oraz maintenance. Bezpośrednie niskopoziomowe wywołania rejestru lub
magazynu i oddzielny proces nie uczestniczą w tej blokadzie. Poprawka nie stanowi
pełnej transakcji między procesami ani dowodu podłączenia instalatora do produkcyjnego UI.

Nie uruchamiano Android CI, kompilacji APK, emulatora ani natywnej inferencji.
Main pozostawał na `00248dddb06bc6b2809d6d18cc2a39027705c662`; źródła istniejących PR,
harmonogram i APK nie były zmieniane. Poprzednie wyniki 54, 43 i 105 testów zachowują
własne wersje i zakresy. Nadal jest 35 otwartych MASTER i jedno ukończone.

Kolejny przebieg powinien odczytać bieżącą gałąź i kontynuować istniejącą kolejkę AI:
produkcyjny katalog z aktualnym dowodem zaufania, profil urządzenia i `runtimeReady`
dla instalacji oraz aktywacji, a następnie podłączenie LLM i pełnego przepływu szkicu.
Integracja kandydata do main pozostaje osobnym odbiorem. Naprawionego przeplotu
nie należy ponownie oznaczać jako nieodtworzonego kandydata.
