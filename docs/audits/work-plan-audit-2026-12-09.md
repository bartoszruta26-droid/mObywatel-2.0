<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Audyt i uporządkowanie listy prac — 2026-12-09

## Aktualizacja wykonania — 21:34 Europe/Warsaw

Zbadana wersja main: `13c98bfe2b5216a865142add27126b8f74cf3065`. Ta migawka poprzedza scalenie aktualizacji dokumentacyjnej. Sekcja aktualizuje rozliczenie dostawy i kolejki; wcześniejsze sekcje pozostają datowanymi migawkami, a nie aktualnym statusem PR. Nie przeprowadzono ponownego pełnego audytu aplikacji ani odbioru na fizycznym telefonie.

- [#392](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/392) scalono wraz z historiami #379 i #391; GitHub potwierdza ich formalne scalenie. Pełny formularz i anulowanie narzędzi AI mają odrębne ustalenia `PR379_TEMPLATE_MARKDOWN` oraz `AI_CANCEL_LATE_TOOL_EXECUTION`. Integracja przeszła pełne CI; kod jest na main `60652b76378561e20f45889a4d9b3a34da4248a2`.
- Naprawy instalatora przyjęto przez #396 do main; historie #394 i #395 zachowano. [#396](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/396), głowa `f3ba427c2a51a8d27da37ae54d12ef7d41f6b548`, obejmuje 23 nowych testów regresji. Prace dotyczą migracji rejestru, bezpiecznej aktywacji, wznawiania HTTP, odzyskania pliku po przerwaniu przed rejestracją i usuwania bez podążania za dowiązaniami.
- Zbadana wersja main: komplet kontroli zakończony sukcesem. Wyniki: [Android GUI validation](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48395687036) — success; [Android prototype build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48395686948) — success; [Repository compliance (alfa)](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48395686704) — success. Oddzielne wyniki #396: [Android prototype build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48393717242) — success; [Repository compliance (alfa)](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48393717219) — success; [Android GUI validation](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48393717154) — success.
- debug-latest wskazuje `13c98bfe2b5216a865142add27126b8f74cf3065`; tryb podpisu: tymczasowy klucz debugowy GitHub Actions. Metadane i dowody artefaktu zachowano osobno. Nie potwierdzono zgodności aktualizacji oraz odtworzenia danych na fizycznym urządzeniu.
- Zachowano 36 MASTER, 35 nieukończonych zadań, wszystkie źródłowe mapowania i zależności. Po dostawie szczególnego P1 formularza `MASTER-07-01` wraca do zwykłego P2; pierwszym rozwojowym zakresem pozostaje AI. `MASTER-01-02` i `MASTER-03-01` nadal są częściowe; nie oznaczono rzeczywistego LLM ani UI instalacji jako ukończonych.

Dokładne SHA, wyniki i pozostałe kroki: [lista MD](../roadmaps/master-development-roadmap.md) oraz [JSON](../roadmaps/master-development-roadmap.json). Nie odtwarzać już odebranych napraw ani traktować wyniku innej głowy jako nowego CI. Odbiór techniczny formularza nie stanowi oceny prawnej; plan OpenMed nie stanowi walidacji klinicznej.

## Historyczna aktualizacja wykonania — 20:00:16 Europe/Warsaw

Poniższa aktualizacja zachowuje stan z 20:00; sekcje 1 i dalsze zachowują pierwotną migawkę audytu z 19:14. Bieżące ustalenia wykonania są w najnowszej aktualizacji na początku dokumentu oraz w nadrzędnej liście MD/JSON. Nie wykonano ponownego audytu całego kodu.

- [#386](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/386) scalono; [#387](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/387) zamknięto jako duplikat po przeniesieniu wybranych uzupełnień.
- [#389](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/389) dostarczył przejrzane #381, #383 i pełną naprawę #388. Wynikowy main: `18f3c7de4be888f0391a7675eff5b02d6449efcb`. JVM, instrumentacja, build i REUSE zakończyły się sukcesem dla integracji oraz tego main.
- Przyczyna wspólnej regresji: trzy późniejsze zmiany pól archiwalnego agregatu. Runtime czyta osobne zasoby; 255 historycznych plików nie zmieniło się od ostatniej zielonej bazy. Test otrzymał własny niezmienny wzorzec z przypiętym SHA-256 i nadal porównuje wszystkie historyczne pola. Treści produkcyjnych nie zmieniono.
- MASTER-00-02 zamknięto po rzeczywistym odbiorze. Dawne scope/acceptance zachowano w scopeHistory. Niezależny P1 formularza #379 przeniesiono jawnie do MASTER-07-01; nie przypisano #379 wyniku CI #389.
- [Przegląd formularza #379](civic-agreement-rendering-review-2026-12-09.md) potwierdził brak pełnej treści templateMarkdown w podglądzie/PDF. Potrzebne są wiązania 27 pól, § 1–7, oba podpisy, puste wartości i wielostronicowy opis. Cały PR pozostaje otwarty.
- debug-latest i APK wskazują `18f3c7de4be888f0391a7675eff5b02d6449efcb`. Tryb podpisu: tymczasowy klucz debugowy GitHub Actions. Dowód aktualizacji/odtworzenia danych na fizycznym urządzeniu pozostaje otwarty; samo CI i testowy pakiet go nie zastępują.
- Plan 93 integracji/372 podzadań nadal jest planning_only. UI-01–03 znajduje się na main, lecz pełny odbiór wyglądu i dostępności pozostaje osobny.

Aktualny rozkład 36 MASTER: `{"partial": 21, "done": 1, "planned": 4, "needs_verification": 3, "deferred": 6, "device_validation_required": 1}`. Historyczne liczby w dalszej części odnoszą się do pierwotnej migawki. Bieżące statusy, formalne stany PR, dokładne checkout SHA, kontrole i metadane APK zapisano w [JSON](../roadmaps/master-development-roadmap.json).



## 1. Wniosek i zakres

Najpierw trzeba usunąć wspólny błąd testu zgodności zasobów, następnie podłączyć istniejące fundamenty AI do rzeczywistego silnika i jednego pełnego przepływu użytkownika. Projekt ma dużo zaimplementowanych elementów, których ogólna lista prac nie odróżnia od planów. Samo scalenie dokumentacji, obecność klasy albo zaznaczenie pola w historycznym PR nie potwierdzają działania funkcji w aktualnym APK.

Raport uzasadnia porządek w [nadrzędnej liście prac](../roadmaps/master-development-roadmap.md) i jej [wersji JSON](../roadmaps/master-development-roadmap.json). Zachowuje kierunek „AI pierwsze”, źródłowe identyfikatory oraz odroczenie pozostałych integracji Androida. Nie wprowadza zmian aplikacji, nie zamyka zadań wykonawczych i nie zastępuje testów urządzenia. Nie przeprowadzono oceny prawnej treści formularzy ani walidacji klinicznej.

| Element odniesienia | Migawka |
|---|---|
| Kod i dokumentacja main | `e44ec4300dbc4c54419b333b421b80a1b2e9a3d4` |
| Najnowszy scalony plan | PR #385, nadrzędna roadmapa AI/UI/OpenMed |
| Odczyt stanu PR, CI i APK | 2026-12-09, 19:14:37 Europe/Warsaw; 18:14:37 UTC |
| Źródłowy spis Android/UI | PR #383, przypięta rewizja `65a52c99196d591c80ece5a45c73cf15ca7f9727` |
| Metoda | Porównanie planów, kodu, istniejących testów, metadanych i logów GitHub Actions |
| Wykonanie w audycie | Bez nowych uruchomień Gradle, emulatora, urządzenia, kont pocztowych i prywatnych serwerów |

Głowy otwartych PR sprawdzono oddzielnie od przypiętej wersji spisu. Ponowny odczyt spisu Androida i dokumentu UI z aktualnej głowy #383 (`51174103cf98c9afbbf242574a3882c80faf9206`) potwierdził identyczność ich treści z powyższą rewizją; nadrzędna lista wskazuje nowszą głowę. Poniższe wyniki dotyczą wskazanej migawki, a nie każdej późniejszej zmiany. Podstawą odniesienia jest [commit main](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4).

## 2. P0: wspólny błąd testów blokuje odbiór aplikacji

Wszystkie trzy otwarte PR mają `mergeable=true`, ale stan `unstable` i negatywny wynik zadania „Android tests and debug APK”. Kompilacja, testy JVM oraz REUSE przechodzą; zatrzymuje się część instrumentalna. Dawne wpisy o konflikcie tekstowym #379 i konieczności naprawy licencji nie opisują już całego bieżącego problemu.

| PR | Głowa sprawdzona w migawce | Wynik i dowód |
|---|---|---|
| [#379 — opracowanie prawne](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/379) | `4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a` | [Instrumentacja: failure](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366823602/job/148527925961) |
| [#381 — domyślne Rachunki](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/381) | `f0528b9e88fa23b4bcf31ea8d4a6edb0edb59622` | [Instrumentacja: failure](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366503186/job/148526835710) |
| [#383 — integracje Androida](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/383) | `51174103cf98c9afbbf242574a3882c80faf9206` | [Instrumentacja: failure](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366324198/job/148526156796) |

W każdym przypadku zawodzi `SplitOfficialAssetsTest.splitAssetsMatchLegacyFixture`, zgłaszając różnicę dla `common_rights_nonparliamentary_competency_scheme`. Wszystkie głowy zawierają tę samą częściową korektę testu. Na ostatnim przebiegu main obejmującym zmianę aplikacji, dla `7cc17ea46c0ec36292a7157bbb28a76cf85e9a9a`, ten sam test zatrzymał się wcześniej na `common_rights_nonparliamentary_mandate_act`. Zobacz [przebieg main](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48365597120/job/148523651648).

To dowód niespójności porównywanych zasobów, a nie dowód awarii konkretnego gestu lub ekranu. Naprawa powinna wyjaśnić wszystkie różnice między historycznym wzorcem a aktualnymi dokumentami: odróżnić zamierzone migracje od regresji, zachować identyfikatory i nie wyciszać asercji. Następnie trzeba przenieść wspólną korektę do aktualnych baz i ponownie sprawdzić każdą głowę. PR-y zmieniają wspólne pliki, w tym `MainActivity.kt` i test zasobów, więc wynik jednego nie zastąpi weryfikacji pozostałych.

Dla samego `e44ec43` nie było zarejestrowanych check runs, przebiegów push ani statusów commitów. Zwrócone `pending` jest pustym wynikiem zbiorczym, nie trwającym testem. Filtry ścieżek workflow Androida wyjaśniają brak uruchomienia po zmianach dokumentacyjnych. Nie wolno przypisać temu commitowi zielonego CI ani przenieść na niego wyniku starszej rewizji bez wskazania ograniczenia.

## 3. Scalenie, przegląd i APK to różne stany

PR #378, #382, #384 i #385 są scalone. Oznacza to obecność ich zmian w main; nie zamyka automatycznie funkcji opisanych w planach. W szczególności PR #384 i #385 dostarczyły audyt i dokumentację, a nie uruchomiony moduł OpenMed.

Migawka [debug-latest](https://github.com/bartoszruta26-droid/mObywatel-2.0/releases/tag/debug-latest) wskazuje commit `746e2649ddb4d82f9d3b382c0eadf354892c69d8`. APK zaktualizowano 2026-12-09 o 14:18:50 UTC. Nie obejmuje późniejszych scaleń #378, #382, #384 i #385; zmiana nazwy aplikacji z #382 jest zatem scalona, lecz nie znajduje się w tym opublikowanym pakiecie. Publikacja po późniejszym przebiegu została pominięta po niepowodzeniu instrumentacji. Ruchomy tag trzeba zawsze odczytywać wraz z konkretnym SHA i datą pliku.

Przeglądy automatyczne trzech otwartych PR nie zostały ukończone z powodu limitu usługi; brak formalnych recenzji nie jest pozytywną recenzją ani sam w sobie błędem kodu. Metadane repozytorium wskazywały niechronione main, brak wymaganych statusów i pusty zbiór rulesets. Dodatkowo [workflow REUSE](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/.github/workflows/reuse.yaml) uruchamia push dla `master`, podczas gdy domyślną gałęzią jest `main`; kontrola PR działa. Kolejka stabilizacji powinna zawierać uzgodnienie wyzwalaczy i zasad odbioru.

Wydanie deklaruje tymczasowy klucz debug środowiska Actions. Przed następnym pakietem potrzebny jest sprawdzony scenariusz aktualizacji i zachowania danych dla zamierzonego klucza podpisującego. Sam plik APK nie dowodzi bezpiecznej aktualizacji istniejącej instalacji.

## 4. AI: istnieją fundamenty, brakuje połączenia z wykonaniem

### Modele i rozmowa

[AssistantConversationScreen](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AssistantConversationScreen.kt) w `submit()` wywołuje `localAssistantHelp()`, czyli deterministyczne odpowiedzi o obsłudze aplikacji. Ekran jawnie pokazuje brak aktywnego LLM. [LlmProvider](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/LlmProvider.kt) definiuje strumień, błędy, lokalność i granice żądania, ale sam kontrakt nie generuje odpowiedzi.

[ModelInstallationCoordinator](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/catalog/ModelInstallationCoordinator.kt) ma instalację, aktywację i usuwanie, weryfikację SHA, zgodności urządzenia oraz ponowne sprawdzenie zaufania przed zatwierdzeniem. Infrastruktura zawiera podpisane manifesty, rejestr i wznowienie pobierania. Tymczasem [MainActivity](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/MainActivity.kt) wywołuje ustawienia AI bez `VerifiedModelManagement`; [katalog](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/catalog/AiModelCatalogScreen.kt) otrzymuje domyślnie brak usługi i blokuje instalację oraz aktywację.

MASTER-01 powinien więc prowadzić do przypiętego runtime, wstrzyknięcia istniejącego katalogu i rzeczywistej rozmowy. Odbiór wymaga strumienia tokenów, anulowania, pomiaru pamięci, zgodności urządzenia i odmowy transferu w trybie lokalnym. Zapis preferowanego modelu oraz trybu w ustawieniach nie wystarcza.

### Mowa i asystent dokumentów

[AiToolScreen](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AiToolScreen.kt) dla TTS i Lektora uruchamia planowanie oraz normalizację tekstu; odtwarzanie głosu nie jest podłączone. Należy zachować rozbudowany polski normalizator, prozodię, segmentację i eksport WAV, a dodać silnik oraz odtwarzacz. Pierwsze kryterium jest proste: rzeczywisty polski dźwięk offline na urządzeniu, z przerwaniem i wznowieniem długiego tekstu.

[OnDeviceDictation](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/speech/dictation/OnDeviceDictation.kt) jest rzeczywistą integracją systemowego rozpoznawania mowy. Wymaga API 31 i dostępnej lokalnej usługi, podczas gdy aplikacja ma minSdk 26. Zwraca końcowy tekst, bez wyników częściowych. To częściowa implementacja ASR; nadal potrzeba macierzy obsługiwanych urządzeń, integracji kontraktu, kontroli mikrofonu, VAD i osobnego odbioru rozmowy dwukierunkowej.

[AssistantHistoryStore](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AssistantHistoryStore.kt) zawiera szyfrowaną historię i projekty. [AssistantTurnCoordinator](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantTurnCoordinator.kt), rejestr narzędzi i przepływ szkicu dokumentu mają ograniczenia kontekstu, zakresu i zgód. Należy je połączyć, a nie odtwarzać. Pierwszy przepływ odbioru: wybrany dokument → wynik roboczy → podgląd → zatwierdzenie, wraz z odmową dostępu poza wyborem i cofnięciem uprawnień.

Julia/ChatGPT/AutoPilot pozostają na ścieżce ręcznego przekazywania. Obecność lokalnego modelu sesji nie oznacza aktywnego transportu. Zadania AB muszą zachować odrębne dowody dla komunikacji, zgód, ponowień, statusu i anulowania.

## 5. Poczta, Nextcloud, kopie i podpisy: rozszerzać istniejący kod

[Opis klienta poczty](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/mail-imap-client.md) i kod obejmują IMAP/POP3, indeks, ograniczony podgląd treści, SMTP z potwierdzeniem, załączniki, szkice, DW/UDW, odpowiedź wszystkim, kontakty i opcjonalną synchronizację w tle. MASTER-09 nie powinien przedstawiać tych elementów jako niewykonanych od podstaw. Pozostają testy interoperacyjności, duże skrzynki, zachowanie urządzenia w tle oraz konkretne brakujące rozszerzenia.

Oddzielny [OfficialMailNotificationScreen](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/OfficialMailNotificationScreen.kt) jest szkieletem: interfejs źródła istnieje, lecz monitor IMAP i rejestr nie są podłączone. Nie można utożsamić gotowego klienta pocztowego z ukończonym monitorowaniem korespondencji urzędowej. Wymagany jest jawnie włączany adapter, kontrola źródła, deduplikacja oraz testy bez automatycznego potwierdzania odbioru.

[NextcloudIntegration](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/NextcloudIntegration.kt) ma klienta HTTPS, szyfrowane konto, obsługę części zasobów oraz kodowanie Tables. [Dokumentacja](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/nextcloud-integration.md) rozróżnia listowanie Files/CalDAV, tytuły Notes i odsyłacze do interfejsu serwera od pełnej synchronizacji. Odbiór powinien dotyczyć konkretnych operacji, ETag, konfliktów, odwołania dostępu i zachowania po błędzie; otwarcie strony serwera nie zastępuje natywnej funkcji.

[AutomaticRecoveryStore](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AutomaticRecoveryStore.kt) implementuje generacje archiwów, weryfikację zapisu i odtwarzanie. Nadal trzeba potwierdzić kompletność objętych magazynów, spójność między nimi i odtworzenie po reinstalacji. [Opis odzyskiwania](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/AUTOMATIC_ENCRYPTED_RECOVERY.md) wymaga uzgodnienia: początek deklaruje niezależny sekret i wyłączenie PIN-u, a końcowa sekcja oraz kod dopuszczają wariant oparty na aktualnym PIN-ie. Porządkowanie planu rejestruje tę rozbieżność; nie zmienia samodzielnie przyjętej konfiguracji.

[LocalPadesSigner](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/LocalPadesSigner.kt) wykonuje dwa etapy podpisu z kluczem Keystore. Komentarz kodu wymaga testów wykonania PDF na urządzeniu przed ekspozycją produkcyjną. Status powinien brzmieć „implementacja do odbioru”, z testem podpisania, niezależnej weryfikacji i zachowania po modyfikacji PDF; nie „brak podpisów” ani „gotowe PAdES”.

## 6. Integralność listy i poprawki mapowania

Porównanie źródłowego spisu z dotychczasową macierzą potwierdziło zachowanie identyfikatorów Androida, rodziców i podzadań oraz identyfikatorów OM. Nie wykryto duplikatów w tych porównywanych zbiorach; zależności źródłowego spisu Androida nie tworzą cyklu. To wynik inwentaryzacji danych wejściowych, nie walidacja nowej wersji planu.

| Zbiór | Liczba | Znaczenie |
|---|---:|---|
| Grupy MASTER / zadania nadrzędne | 12 / 36 | Koordynacja, nie suma wszystkich funkcji |
| Grupy Android / funkcje / podzadania | 20 / 93 / 372 | Identyfikatory źródłowe bez renumeracji |
| OpenMed | 26 | OM-001–026 |
| Most AutoPilot | 36 | AB-01–36 |
| Wspólne UI | 12 | UI-01–12 |
| Ruch podglądu z #288 | 24 | Pakiety 01–04 i pozycje 05–24 |
| Kolejka VIS z #285 | 25 | Osobny zbiór prac wizualnych |

Źródła: [spis Android](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/65a52c99196d591c80ece5a45c73cf15ca7f9727/obywatel-android/app/src/main/assets/content/android_integration_backlog.json), [OM](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/openmed/ROADMAP.md), [AB](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md), [UI](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/65a52c99196d591c80ece5a45c73cf15ca7f9727/docs/roadmaps/android-system-integration.md).

Właściciel funkcji Androida powinien oznaczać etap jej rozszerzenia lub aktywacji. Ponowne użycie OCR, podpisów czy kontaktów należy wskazać osobną relacją do wcześniejszego zadania. Samo przenoszenie właściciela całej grupy tworzyłoby zależności wstecz i mogłoby znosić odroczenie integracji systemowych.

OM-011 jest klientem Android REST wymagającym gateway i autoryzacji OM-003/004. Docelową integrację należy przypisać MASTER-06; kontrakt i atrapę serwera można przygotować wcześniej. Nie zalicza się pełnego OM-011 do lokalnego MVP. OM-020 zachowuje jeden identyfikator, lecz wymaga osobnego odbioru trybu lokalnego oraz późniejszych trybów zdalnych/hybrydowych.

UI-01–03 są zaznaczone w źródle PR #383, ale w migawce pozostają na gałęzi. W szczególności UI-03 nie jest jeszcze gotowym wspólnym komponentem main. OpenMed powinien zależeć od odebranego minimalnego zestawu UI, nie od całej migracji dwunastu zadań. [Audyt OpenMed](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/openmed/ANDROID_AI_CONVERGENCE_AUDIT.md) pozostaje planem; nie potwierdza działającego OpenMedKit ani centrum medycznego.

## 7. Odzyskane kolejki historyczne i zależności

Źródłem **24 prac ruchu** jest [PR #288](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/288), scalony jako `c6805f8405928e8c610b846e78faf9f45a3e165f`. Nie należy odtwarzać całej gałęzi. Część kodu i testów istnieje; [procedura walidacji](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/roadmaps/local-preview-motion-validation.md) nadal oznacza fizyczne pomiary jako niewykonane. Statusy historyczne zachowują wartość dowodową dla własnych rewizji, ale wymagają odniesienia do obecnego main.

[Komentarz w #285](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285#issuecomment-7360773440) zawiera **25 identyfikatorów VIS**. Występujące tam `target=24` nie jest liczbą zadań. [Uzgodnienie historyczne](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285#issuecomment-7521936231) wskazuje odzyskanie wybranych ulepszeń przez #339, #348, #353, #357, #359, #360 i #361 oraz brak potwierdzonego odbioru fizycznego. Oba zbiory trzeba zachować oddzielnie. Także puste pola AB nie dowodzą braku kodu; AB-01 i AB-25 mają historycznie odnotowane audyty.

Zależności wymagają czterech korekt: tekstowy asystent nie czeka na całą mowę; audyt kontraktów OpenMed może towarzyszyć AI; lokalny przepływ medyczny potrzebuje konkretnych runtime/OCR/polityki, a nie całego Graphic Studio i mostu; MASTER-11 jest bramką wybranego wydania, a nie warunkiem ukończenia wszystkich przyszłych specjalizacji przed jakimkolwiek wydaniem.

## 8. Kolejność wykonania i zasady odbioru

1. **MASTER-00:** uzgodnić zasoby i historyczny wzorzec testu, usunąć wspólny błąd, odświeżyć PR, wykonać przegląd i pełne CI dla wskazanych SHA.
2. **MASTER-01:** podłączyć zaufany katalog i jeden rzeczywisty runtime, następnie ekran rozmowy, strumień, anulowanie i politykę lokalności.
3. **MASTER-03 w wersji tekstowej:** uruchomić jeden kontrolowany przepływ dokumentu przez istniejący koordynator i rejestr narzędzi. Nie uzależniać go od całej ścieżki głosowej.
4. **MASTER-02 i minimalny MASTER-04:** dołączyć głos oraz wspólne komponenty przy konkretnych ekranach; zachować bieżące preferencje i ograniczenia zakresu UI.
5. **MASTER-05:** zweryfikować artefakty i kontrakty OpenMed, potem lokalny przepływ na danych syntetycznych. Warunki użycia rzeczywistych danych obowiązują przed takim użyciem.
6. **Kolejne zakresy i MASTER-11:** rozwijać potwierdzone braki dokumentów, poczty, kopii, animacji i integracji, a wydawać tylko wybrany zakres z aktualnymi dowodami.

Każde zadanie powinno mieć własny rezultat, zależności, stan, dowód implementacji i mierzalne kryterium odbioru. Osobno zapisuje się obecność na gałęzi, scalenie, wynik testu, pomiar sprzętowy i publikację APK. Brak dowodu pozostaje brakiem dowodu; nie zamienia się w zero błędów ani w wykonanie zadania.

Raport nie dowodzi kompletności wszystkich historycznych PR, interoperacyjności usług, bezpieczeństwa każdej ścieżki ani wydajności urządzeń.

## 9. Sprawdzenie uporządkowanej listy

Po przygotowaniu plików wykonano walidację strukturalną i niezależny przegląd mapowań. Potwierdzono poprawność JSON, zachowanie wszystkich 12 grup i 36 ID MASTER, 36 odrębnych kryteriów odbioru, zgodność statusów i kolejności Markdown/JSON oraz brak cykli i nieistniejących ID w zależnościach. Wszystkie 93 funkcje Androida zachowują dotychczasowe ID, rodziców, właścicieli i 372 podzadania; zachowano 26 OM, 12 UI, 36 AB, 24 pozycje #288 i 25 VIS z #285.

Zweryfikowano ścieżki dowodów i nowo wprowadzone względne odsyłacze. Historyczne odsyłacze w niezmienionej części README nie należały do tej walidacji. Przegląd skorygował dwie relacje ponownego użycia: mapy nie zależą od silnika PDF, natomiast systemowe udostępnianie `quick_share` używa mechanizmów plików/dokumentów, a nie protokołu OWD.

JSON ma `schemaVersion: 2`: dodano jawne stany, zależności zadań, kroki, dowody oraz mapowania ponownego użycia; zachowano istniejące identyfikatory źródłowe. Obecne 36 szerokich zadań ma 18 stanów częściowych, 4 blokady, 4 plany, 3 pozycje do weryfikacji, 6 odłożonych i 1 wymagającą urządzenia. Te liczby opisują kolejkę, nie procent ukończenia aplikacji. Kontrole plików planu nie zastępują nieudanej instrumentacji Androida ani odbioru na urządzeniu.


## 10. Uzgodnienie równoległego audytu i brakujących źródeł

Do tej wersji włączono uzupełnienia równoległego audytu #387. Zachowano strukturę #386, wszystkie ID i bramki wybranego wydania. Nie powstaje drugi rejestr tych samych zadań.

### Źródłowe zakresy AI i V2

| Źródło | Zakres | Zasada |
|---|---:|---|
| [Blueprint AI](../architecture/ai-platform-implementation-blueprint.md) | 26 ID | Jawne mapowanie i źródłowe priorytety w JSON. QA-01/02 obowiązują ciągle w odpowiednim zakresie; GRAPH-02–04 pozostają P3. |
| [Odłożony plan V2](../PLAN_WDROZENIA_AUDYTU_V2.md) | 18 G-03–G-20; 2 wyłączone | Nie wznawiać całego V2 przez zmianę listy. G-01/02 pozostają wyłączone; checkpointy z 2026-12-05 trzeba uwzględnić przy rozliczaniu obecnego kodu. |

Uzgodniono również końcowy rozdział [źródłowego planu OpenMed](../openmed/ROADMAP.md). Lokalny odbiór obejmuje OM-010/012 i OFFLINE OM-020, po niezbędnych kontraktach i bramkach. Serwerowy przepływ zachowuje kolejność OM-003/004 → OM-007/008 → OM-011 → tryby zdalne OM-020 oraz MCP/ExApp według zależności. Lokalny test nie zamyka całych OM-020/022/024.

### Rzeczywiście testowane wersje kodu

Logi instrumentacji potwierdzają testowanie syntetycznych commitów scalenia PR z bazą. Zdarzenie: `pull_request`. Źródłowy `headSha` nie jest faktycznie uruchomioną wersją kodu; wynik nie opisuje czystego main. Uzupełniono te dane w `progress.pullRequests`.

| PR | Testowany commit połączenia | Baza połączenia | Dowód |
|---|---|---|---|
| #379 | `818274566ee41407bd2de97e498c1aba9f99185e` | `e44ec4300dbc4c54419b333b421b80a1b2e9a3d4` | [Log instrumentacji](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366823602/job/148527925961) |
| #381 | `a29f3d3913695aed7ece8470d9dc3e91ae6a9cfe` | `e44ec4300dbc4c54419b333b421b80a1b2e9a3d4` | [Log instrumentacji](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366503186/job/148526835710) |
| #383 | `d4e26af03a36b55ddcbd55cf8dd83afed9d96dab` | `c7387b58b81af94091f1a8c4736b7a987863d533` | [Log instrumentacji](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366324198/job/148526156796) |

### Priorytetowe pozostałości historyczne

To częściowe rozliczenie, nie pełny audyt wszystkich historycznych PR.

| PR | Potwierdzony punkt odniesienia | Pozostały zakres |
|---|---|---|
| [#13](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/13) | Zamknięty bez scalenia; [wcześniejszy raport](historical-pr-reconciliation-2026-12-08.md) wskazuje istniejące testy dokumentów i brak dawnych plików nawigacji. | Sprawdzić równoważne aktualne scenariusze nawigacji i tylko unikalne brakujące przypadki. |
| [#76](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/76) | [Scalony #364](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/364) odzyskał wielostronicowy test PDF i poprawkę obcinanych wysokich wierszy. | Nie ponawiać tej pracy; porównać pozostałe fragmenty etykiet i edytora. |
| [#87](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/87) | [Scalony #120](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/120) wdrożył selektywnie AtomicFile; wcześniejszy raport potwierdzał sumy i ponowienia. | Oddzielnie rozliczyć pozostałe zmiany katalogu SVG; nie scalać całej starej gałęzi. |

Uzupełnienia sprawdzono względem przypiętych źródeł: 26 unikalnych ID blueprint, 18 odłożonych G i 2 wyłączenia, kompletność dotychczasowych 36 MASTER / 93 funkcji / 372 podzadań oraz spójność Markdown/JSON. Nie wykonano dodatkowej kompilacji Androida ani odbioru urządzenia.

## Historyczny audyt kolejki — 9 grudnia 2026, 20:38 Europe/Warsaw

Migawka głowy repozytorium: `73b2bc936ee8c32da60203758a0543ad9869d93b` (#390, tylko dokumentacja). Ostatnia pełna walidacja aplikacji i testowe APK dotyczą `18f3c7de4be888f0391a7675eff5b02d6449efcb`. [REUSE #390/main](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48381705937) przeszedł; brak nowego Android CI dla dokumentacyjnej głowy nie jest nowym wynikiem testów aplikacji.

- W chwili odczytu trzy otwarte PR (#379, #391, #392), bez odrębnych otwartych issues w odczytanej kolekcji. #392 obejmuje historie obu wcześniejszych PR; porównania GitHub pokazują 0 behind, odpowiednio 21 i 2 ahead. Przeznaczyć jeden pakiet do odbioru, nie zamykać poprzedników przed potwierdzeniem integracji.
- Końcowa głowa #392 `de5e88847892b8d4e847a870881a659174e06edf`: [REUSE success](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388245829), [build w toku](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388246054), [GUI w toku](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388245560). Nie przyznano statusu done. #391: GUI failure, build i REUSE success. Rozliczać osobno pełny wzór i anulowanie AI; #392 nie jest pełną integracją LLM.
- [Ochrona main](https://api.github.com/repos/bartoszruta26-droid/mObywatel-2.0/branches/main) jest wyłączona, [rulesets](https://api.github.com/repos/bartoszruta26-droid/mObywatel-2.0/rulesets) puste. P0: wymagana decyzja polityki kontroli i zgodności podpisu/odtworzenia na urządzeniu; do tego czasu ręczna kontrola dokładnej głowy.
- Kolejka wykonawcza została uzupełniona o wszystkie 35 nieukończonych MASTER (21 partial, 4 planned, 3 needs_verification, 1 device_validation_required, 6 deferred). MASTER-00-02 pozostaje done. Włączyć MASTER-00-01/03 i MASTER-11-01/02 jako stałe P0 / warunkową bramkę wydania, a nie blokadę całego rozwoju. UI, OpenMed, OWD/QR i pomiary urządzeń mają jawne miejsca w kolejce. MASTER-07-01 pozostaje P2 jako całość, jego bieżący finding jest P1. Zachowano wszystkie źródłowe identyfikatory, zależności, statusy i regułę AI_FIRST.

Zakres: odczyt GitHub i kontrola spójności kolejki MD/JSON. Nie wykonano ponownego pełnego audytu kodu, Gradle, testu fizycznego telefonu, analizy logów #392 ani oceny prawnej lub klinicznej. Brak przydzielonych wykonawców i terminów. Żaden PR kodowy nie jest scalany przez niniejszą zmianę.

