<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Modele AI: jawna dezaktywacja zainstalowanej wersji

**10 grudnia 2026, 07:25:12 Europe/Warsaw. Stan: `implemented_on_branch_pending_main`.**
[Commit `8a2e570406503ba0319ae7b7db77a8eaa4edffda`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/8a2e570406503ba0319ae7b7db77a8eaa4edffda)
na istniejącej gałęzi `fix/ai-model-repairs-20261210` dostarcza dezaktywację
w `MASTER-01-02`. Punktem wyjścia jest `7b7c34a2aca213ce3804b7320a5910f466013259`,
obejmujący poprzednią [naprawę współbieżności](model-lifecycle-concurrency-2026-12-10.md).

## Usunięta blokada funkcjonalna

Domyślna ścieżka aplikacji prowadzi przez `MainActivity` → `AiSettingsScreen` →
„Zainstalowane modele AI” do `FileInstalledModelMaintenance.forAppFiles`.
Pozwalała odczytywać instalacje i usuwać nieaktywne wersje. Aktywnej wersji nie
można było usunąć, a bez skonfigurowanego `VerifiedModelManagement` użytkownik
nie mógł wybrać zastępczej. Ekran wymagał więc czynności, której nie udostępniał.

Nowa akcja „Dezaktywuj model” działa w obu rodzajach kart: dla wersji obecnej
w aktualnym katalogu oraz dla lokalnej instalacji bez takiej oferty. Potwierdzenie
wycofuje wybór konkretnej wersji; zachowuje plik i umożliwia późniejsze osobne
usunięcie. Operacja jest wykonywana na `Dispatchers.IO`, odświeża listę i zgłasza
błąd zapisu. Brak lub odwołanie katalogu nie blokuje lokalnej dezaktywacji.

## Kontrakt i spójność

`deactivate(modelId, version): Boolean` zwraca `true` po zapisaniu zmiany
`active=true` na `false` dla dokładnie wskazanego rekordu. Dla brakującej lub już
nieaktywnej wersji zwraca `false` bez zapisu rejestru. Zachowuje metadane,
inne wersje oraz niezależnie aktywne modele innych zadań AI. Nie otwiera pliku
modelu, nie sprawdza jego skrótu i nie wymaga katalogu ani gotowego silnika.

Maintenance zajmuje istniejącą blokadę cyklu życia modelu przed monitorem rejestru.
Odczyt, decyzja i zapis odbywają się pod wspólnym monitorem rejestru. Koordynator
deleguje do maintenance, bez powtórnego zajmowania blokady. Nieaktualne
potwierdzenie dla v1 nie dezaktywuje wybranej później v2. Dotychczasowe usuwanie
nadal odmawia skasowania aktywnej wersji i ponownie odczytuje jej bieżący stan.

`VerifiedLlamaModelSource` nie wydaje nowego modelu dla nieaktywnego rekordu.
Jego wcześniej wydany wynik traci aktualność, ponieważ kontrola porównuje cały
rekord. `LlamaCppProvider` wykonuje taką kontrolę m.in. po ładowaniu i przed
publikacją fragmentu tekstu. Dezaktywacja nie wywołuje bezpośrednio natywnego
`cancel` i nie stanowi gwarancji natychmiastowego przerwania już trwającej
operacji natywnej ani zwolnienia pamięci.

## Weryfikacja

| Zestaw | Wynik | Nowe metody |
|---|---:|---:|
| `InstalledModelDeactivationTest` | 4/4 | 4 |
| `InstalledModelMaintenanceTest` | 7/7 | 0 |
| `VerifiedLlamaModelSourceTest` | 10/10 | 1 |
| Razem, dwa rozłączne przebiegi | **21/21** | **5** |

Pierwszy przebieg kompilował 13 rzeczywistych plików produkcyjnych i 2 testowe
(JUnit **0,402 s**); drugi 18 produkcyjnych i 1 testowy (**2,680 s**).
Kotlin 2.2.21, JUnit 4.13.2, JVM target 17; zero błędów. Testy obejmują trwałość
i zachowanie metadanych, innych wersji i zadań, brak zapisu dla nieaktywnego lub
brakującego rekordu, nieaktualne potwierdzenie, dezaktywację modelu bez pliku
i jego osobne usunięcie, właściwą kolejność blokad oraz odrzucenie nieaktywnego LLM.

Tymczasowe katalogi `jvm-validation/runs/mobywatel-next-g0gdbq3r` i
`jvm-validation/runs/mobywatel-next-6b1v533a` zawierają `commands.json`,
`compiler.log` i `junit.log`. Testy wykonano na roboczych zmianach względem
powyższego punktu wyjścia; dokładne sprawdzone bloby są w JSON. Publikowany commit
ma identyczne źródła. `git diff --check` przechodzi.

Przegląd statyczny obejmuje oba miejsca wyświetlania akcji, potwierdzenie,
obsługę zajętości i błędów, pracę poza wątkiem UI oraz delegujące implementacje
interfejsu. Wrapper istniejącego testu Androida uzupełniono o nową metodę,
z zachowaniem sprawdzania wątku. Nie uruchamiano kompilacji Androida,
instrumentacji, emulatora, natywnej inferencji ani budowy APK; kontrola statyczna
nie zastępuje odbioru tego ekranu na urządzeniu.

## Pochodzenie i dalsza praca

Zdalny commit kodu ma rodzica `7b7c34a2aca213ce3804b7320a5910f466013259`
i drzewo `f1be1703603507d34fa88918e64dae405bd2ea6d`, identyczne z lokalnym commitem `947023b877da6bdeb6a09777a1bc256430757e0a`.
API potwierdziło głowę gałęzi, rodzica i drzewo oraz `0` przebiegów
Actions dla tej gałęzi. Dokładne bloby i wyniki zapisano w
`progress.modelDeactivationContinuation` w roadmapie JSON.

Main pozostawał na `00248dddb06bc6b2809d6d18cc2a39027705c662`; zmiana oczekuje
integracji. Nie zmieniano źródeł istniejących PR, harmonogramu ani APK. Wcześniejsze
wyniki testów zachowują własne wersje i zakresy; 36 zadań MASTER zachowuje statusy
(35 otwartych, jedno ukończone).

Produkcja nadal nie dostarcza implementacji kotwic `ModelTrustVersionAnchor`
i `ModelManifestFreshnessAnchor` ani wywołań składania `VerifiedModelManagement`,
koordynatora i profilu urządzenia. W sprawdzanych zasobach aplikacji nie znaleziono
przypiętego klucza root, podpisanego pakietu kluczy ani manifestu katalogu modeli.
Te brakujące elementy są wymagane do instalacji i aktywacji; nie zastępowano ich
kluczami testowymi. Rozmowa nadal używa `localAssistantHelp` i wymaga podłączenia
rzeczywistego LLM oraz pełnego przepływu szkicu. Dezaktywacja jest podłączoną
funkcją utrzymania instalacji, a nie deklaracją ukończenia całego `MASTER-01-02`.
