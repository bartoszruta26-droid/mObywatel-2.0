<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# mObywatelska 2.0 — uporządkowana lista prac

**Audyt źródłowy: 9 grudnia 2026; ręczna kontynuacja: 10 grudnia 2026. Potwierdzony `main`:** `029241df74af1c8955f65f5b94e211834db351b0`. Gałąź robocza `fix/ai-model-repairs-20261210` ma poprawkę `d276633a08ef86d780bd3a24a9788c7757d6dfc4`: rozróżnienie `IllegalArgumentException` podczas prewalidacji i pracy dostawcy (6/6 celowanych scenariuszy Kotlin/JVM na rzeczywistym pliku koordynatora i lekkich dublerach zależności). **Nie wykonano pełnych testów Gradle/JUnit ani Androida.** Gałąź i `main` mają rozbieżną historię; scalenie wymaga osobnego przeglądu, rozwiązania rozbieżności i wymaganych kontroli dokładnego SHA. Ostatnia pełna baza aplikacji z testowym APK: `131eb29fa719bcadd2bd0a3376a885081f47c83e` po #397, nie nowy kandydat.

[Pełny raport audytu](../audits/work-plan-audit-2026-12-09.md) · [Lista i mapowania JSON](master-development-roadmap.json) · [Kontynuacja napraw AI — 10 grudnia](../audits/ai-model-continuation-2026-12-10.md) · [Anulowanie szkicu i limit odpowiedzi](../audits/ai-cancellation-and-output-limit-2026-12-10.md) · [Limity pól i ścisły JSON](../audits/draft-template-limits-and-json-2026-12-10.md) · [Współbieżność operacji modeli](../audits/model-lifecycle-concurrency-2026-12-10.md) · [Dezaktywacja modeli](../audits/model-deactivation-2026-12-10.md) · [Historia i kopia PDF](../audits/assistant-history-and-pdf-working-copy-2026-12-10.md) · [Użyteczne źródła formularza](../audits/official-form-source-eligibility-2026-12-10.md) · [Eksport DOCX i obrazy](../audits/docx-export-session-and-image-fit-2026-12-10.md)

**Najnowsza ręczna kontynuacja (10 grudnia 2026):** `3d5f533afcc5f2d9a252ee3148322faa96968354` dodaje cofnięcie potwierdzenia pojedynczego pola szkicu dokumentu bez zmiany wartości, pochodzenia ani potwierdzeń pozostałych pól. Weryfikacja: 12 lokalnych scenariuszy modelu i 6 nowych testów regresyjnych JVM (z lokalnym zamiennikiem API JUnit), wszystkie pomyślne; interfejs Compose sprawdzony statycznie. Nadal na gałęzi `fix/ai-model-repairs-20261210`, bez scalenia do `main`, Android CI i APK. Szczegóły: [raport](../audits/draft-field-review-reopen-2026-12-10.md).

**Kontynuacja rozmowy AI — 10 grudnia 2026:** [`53cb483`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/53cb48343a4fb8874bab23d3adaf527347a1c9a8) odrzuca odpowiedzi dostawcy zakończone `LENGTH` jako niekompletne (`OUTPUT_TRUNCATED`), zarówno bez narzędzi, z niedokończoną propozycją narzędzia, jak i po poprzedniej rundzie narzędzia. Dodano 3 testy regresyjne do `AssistantTurnCoordinatorTest` (nie uruchamiano projektowego JUnit). Lokalna kontrola reguł Kotlin/JVM 6/6, ale nie jest kompilacją pełnego koordynatora. Bez Android CI, scalenia i APK. [Raport](../audits/assistant-turn-truncation-2026-12-10.md).

**Kontynuacja AI — 10 grudnia 2026:** [`b4c6c71`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/b4c6c7179a88a7c21261b3631d9ef032c1b0e66d) wzmacnia protokół strumienia lokalnego LLM: tekst, propozycje narzędzi i zamknięcie rundy wymagają wcześniejszego `Started`; powtórne `Started` lub `Usage` są odrzucane. Błąd inicjalizacji `Failed` bez `Started` pozostaje poprawny. **Lokalnie 10/10 scenariuszy** i **6/6 testów mechanizmu z zamiennikiem JUnit**; 6 nowych testów integracyjnych koordynatora dodano, lecz nie uruchomiono w zestawie projektu. **Bez nowego Android CI, scalenia i APK.** [Raport](../audits/assistant-llm-event-order-2026-12-10.md).

**Kontynuacja ochrony strumienia LLM — 10 grudnia 2026:** [`f50a93d`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/f50a93d0c5c91390c416badfc978456b6036546d) odrzuca tekst i propozycje narzędzi przekazane po rozliczeniu `Usage`, a także wszystkie zdarzenia po końcowym `Completed` lub `Failed`. Nadal dopuszcza zwykłe zakończenie bez `Usage` oraz `Failed` przed `Started`. **Red–green:** przed zmianą test odtworzył błąd; po zmianie 8/8 bezpośrednich scenariuszy i 10/10 testów logiki na rzeczywistej klasie Kotlin/JVM z lokalnym zamiennikiem API JUnit. To nie jest pełna kompilacja koordynatora ani Androida. Oczekuje integracji do `main` i odbioru z dokładnego SHA. [Raport](../audits/assistant-llm-usage-terminal-2026-12-10.md).

**Kontynuacja ochrony wywołań narzędzi — 10 grudnia 2026:** [`2898b69`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/2898b691441ff4af3085d3e02c2eac4aadca4747) unieważnia wywołania oczekujące na zgodę lub bieżącą autoryzację po `AssistantToolRegistry.clearSession`, także gdy nowa sesja użyje tego samego identyfikatora. Działania dopuszczone do wykonania przed zamknięciem zachowują swój rzeczywisty wynik. **4/4 testy lokalne JVM** klasy `AssistantToolSessionLease` z lekkim zamiennikiem JUnit; **3 testy współbieżności rejestru dopisane, ale nieuruchomione** w środowisku projektu. Nie wykonywano Androida ani scalenia do `main`. [Raport](../audits/assistant-tool-session-revocation-2026-12-10.md).

**Granica autoryzacji narzędzi AI — 10 grudnia 2026:** [`59c1fdc`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/59c1fdc66c645281bcf5a59d4fef44a0c5d624a8) uniemożliwia ponowne wykonanie tego samego callbacku przez adapter autoryzacji, zabrania jego użycia po zakończeniu autoryzacji i odrzuca deklarację powodzenia bez rzeczywistego wywołania. **Red–green:** 3 nowe testy odtworzyły błędy na poprzednim kodzie (7/10); po poprawce **10/10 testów Kotlin/JVM** na rzeczywistym `AssistantToolRegistry` i `AssistantToolSessionLease`, z biblioteką Coroutines oraz lekkim zamiennikiem JUnit. To nie jest pełna kompilacja Gradle/Android; trzy nowe testy integracyjne i wcześniej dodane scenariusze sesji sprawdzono w izolowanym zestawie. [Raport](../audits/assistant-tool-authorization-boundary-2026-12-10.md).

**Integralność wyników narzędzi AI — 10 grudnia 2026:** [`d654fc7`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/d654fc7e861672a82647608eaf18f090eab622b9) uniemożliwia podmianę rzeczywistego wyniku narzędzia przez adapter autoryzacji. Rejestr przechwytuje wynik dopuszczonego wywołania i zwraca go zamiast pola `authorizationResult.result`; pusty wynik nie daje sukcesu. **Red–green:** 2 nowe testy odtworzyły usterkę (10/12 na poprzednim kodzie); po zmianie **12/12 testów Kotlin/JVM** na rzeczywistych klasach rejestru i blokady sesji. Zastosowano Coroutines i lekki zamiennik JUnit, nie uruchamiano projektowego Gradle ani Androida. [Raport](../audits/assistant-tool-result-integrity-2026-12-10.md).

**Raportowanie efektów narzędzi AI — 10 grudnia 2026:** [`6b06ebd`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/6b06ebd54b4cbb961b0f1af0d592b3d15e2dd86d) zachowuje rzeczywisty wynik callbacku narzędzia, nawet jeżeli adapter autoryzacji po wykonaniu zapisu zwróci `Rejected` albo rzuci wyjątek niebędący anulowaniem. **Red–green:** 2 nowe przypadki wykryły błędy na `bd72390` (12/14); po naprawie **14/14 lokalnych testów Kotlin/JVM** z kompilacją rzeczywistego rejestru, blokady sesji i lekkim zamiennikiem JUnit. Zapisany blob kodu i testów odpowiada przebadanym plikom; pełne testy `AssistantToolRegistryTest` i Gradle/Android nadal nieuruchomione. [Raport](../audits/assistant-tool-post-execution-outcome-2026-12-10.md).

**Asynchroniczna autoryzacja narzędzi AI — 10 grudnia 2026:** [`877a625`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/877a62531c812467607974775a96056ee3dbb7c6) usuwa przedwczesne zgłoszenie odmowy/sukcesu przez `AssistantToolRegistry`, gdy callback narzędzia już się rozpoczął, lecz pozostaje zawieszony po przedwczesnym zakończeniu adaptera. Rejestr czeka teraz na zakończenie działania, nie uruchamia spóźnionych wywołań i zachowuje anulowanie. **Red–green:** 14/17 testów na bazie `73e3543`; **17/17 Kotlin/JVM** po zmianie; powtórzenie kompletnego celowanego zestawu **20 razy bez błędu**. Testy: prawdziwe klasy rejestru i dzierżawy, Coroutines, minimalny typ propozycji LLM, lokalny zamiennik JUnit. Bez pełnego Gradle/JUnit, Androida, CI i scalenia do `main`. [Raport](../audits/assistant-tool-async-authorization-2026-12-10.md).

**Powtarzalne testy narzędzi AI — 10 grudnia 2026:** [`4ba133e`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/4ba133eafeddceee5a346a3e9fcd17ee5253c9f4) wprowadza `scripts/test-assistant-registry-jvm.sh`. W trybie offline kompiluje rzeczywiste `LlmProvider.kt`, `AssistantToolRegistry.kt` i `AssistantToolSessionLease.kt` oraz uruchamia **42/42 testów Kotlin/JVM** (25 historycznych + 17 nowszych); kontrolne uszkodzenie listy dozwolonych narzędzi dało **41/42 oraz niezerowy kod zakończenia**, po cofnięciu modyfikacji znowu 42/42. Wewnętrzny zamiennik JUnit, to **nie** testy projektowe Gradle/JUnit ani Androida. [Raport](../audits/assistant-registry-offline-jvm-harness-2026-12-10.md).

**Anulowanie po nieoczekiwanym błędzie asystenta — 10 grudnia 2026:** [`95c00ec`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/95c00ecb9352070cfae4f4c4e4f54dcccd7908c9) dodaje `cancelGeneration(request.requestId)` w obsłudze nieoczekiwanych wyjątków koordynatora rozmowy. TDD: test błędu odbiorcy strumienia wykazał brak anulowania na poprzednim kodzie; po poprawce **3/3 scenariusze Kotlin/JVM** (błąd odbiorcy, błąd dostawcy, normalny koniec bez anulowania). Trzy nowe testy dodano do `AssistantTurnCoordinatorTest`, lecz nie wykonywano pełnego projektu. Gałąź nadal poza `main`, nowy `main` jest rozbieżny. [Raport](../audits/assistant-turn-unexpected-stream-cancellation-2026-12-10.md).

**Poprawne rozróżnianie wyjątków argumentów w rozmowie AI — 10 grudnia 2026:** [`d276633`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/d276633a08ef86d780bd3a24a9788c7757d6dfc4) odróżnia `IllegalArgumentException` przed próbą uruchomienia dostawcy od wyjątku tego samego typu po rozpoczęciu wywoływania dostawcy lub podczas powiadomienia UI. Drugi przypadek zwraca `PROVIDER_FAILURE` i anuluje generowanie, pierwszy pozostaje `CONTEXT_LIMIT_REACHED` bez anulowania. **Red–green:** nowy scenariusz wykazał błędną klasyfikację na wcześniejszym kodzie; po poprawce **6/6 celowanych testów Kotlin/JVM** (rzeczywisty `AssistantTurnCoordinator.kt` z izolowanymi dublerami kontraktów). Dwa testy regresji dodano do `AssistantTurnCoordinatorTest` i rozszerzono jeden istniejący; nie wykonano ich w pełnym Gradle/JUnit. Gałąź nadal poza `main`. [Raport](../audits/assistant-turn-invalid-argument-phase-2026-12-10.md).

## Najbliższa kolejka

**35 otwartych MASTER, 1 ukończone.** Priorytet P0 działa stale; odbiór wydania jest warunkowy i nie wstrzymuje niezależnego AI. Naprawy pełnego formularza i anulowania AI dostarczono przez #392. `MASTER-07-01` wraca do kolejki P2 dla pozostałego zakresu; żaden identyfikator nie został usunięty. Kolejka obejmuje wszystkie nieukończone zadania, także odłożone.

| Kolejność | Priorytet | Zadania | Wynik do odebrania |
|---|---|---|---|
| 1 | P0 | `MASTER-00-01`, `MASTER-00-03`, `MASTER-11-01`, `MASTER-11-02` | Rozliczyć aktywną kolejkę PR; utrzymać bramkę jakości stale, potwierdzić podpis i bezstratne odtworzenie na urządzeniu, a wydanie dopuścić dopiero po spełnieniu zależności. Nie wstrzymywać niezależnego rozwoju AI. |
| 2 | P1 | `MASTER-01-01`, `MASTER-01-02`; równolegle `MASTER-04-01`, `MASTER-05-01` | Podłączyć dostarczony w #397 adapter LLM do rozmowy: dostarczyć produkcyjny katalog i aktualne dowody zaufania, profil urządzenia oraz runtimeReady; odebrać strumień, anulowanie i zasoby na fizycznym ARM64. Wcześniejsze naprawy instalatora #396 z historiami #394/#395 pozostają dostarczone. |
| 3 | P1 | `MASTER-01-03`, `MASTER-03-01`, `MASTER-03-02`, `MASTER-04-02`, `MASTER-04-03` | Tekstowa rozmowa i jeden pełny przepływ dokumentu; dostępność i wspólną kolejkę UI odbierać przy zmienianych ekranach, bez czekania na całą ścieżkę głosową. |
| 4 | P1 | `MASTER-02-01`, `MASTER-02-02`, `MASTER-02-03`, `MASTER-03-04`, `MASTER-03-03` | Rzeczywiste audio, rozmowa, most oraz zweryfikowane braki studia; odrębne dowody odbioru. |
| 5 | P1 | `MASTER-05-02`, `MASTER-05-03` | Lokalny przepływ OpenMed na danych syntetycznych, z minimalnym odebranym UI. |
| 6 | P2 | `MASTER-07-01`, `MASTER-07-02`, `MASTER-07-03`, `MASTER-08-01`, `MASTER-08-02`, `MASTER-08-03`, `MASTER-09-01`, `MASTER-09-02`, `MASTER-09-03` | Domknąć istniejące moduły dokumentów, OWD/QR, ruchu, Nextcloud, poczty i kopii. Niezbędny test odtworzenia dla P0 realizować wcześniej bez zamykania całego MASTER-09-03. P1 pełnego formularza dostarczono przez #392; pozostały odbiór katalogu zachowuje P2. |
| 7 | P2 | `MASTER-06-01`, `MASTER-06-02`, `MASTER-06-03` | Odłożony serwer i specjalizacje OpenMed po odbiorze lokalnego zakresu i właściwych bramkach. |
| 8 | P3 | `MASTER-10-01`, `MASTER-10-02`, `MASTER-10-03` | Odłożone rozszerzenia Androida po bramce AI albo jawnej decyzji właściciela. |

P0 wymaga ręcznego sprawdzania aktualnych kontroli, dopóki main nie ma wymuszonych bramek. MASTER-09-03 może dostarczyć potrzebny dowód odtworzenia wcześniej, bez automatycznego zamykania całego zakresu P2. Zachować pierwszeństwo AI, zależności odbioru i limit jednej nowej ścieżki funkcjonalnej.

## Potwierdzony stan repozytorium

| Element | Stan po kontynuacji |
|---|---|
| Lista prac | #386 i #390 scalone; #387 skonsolidowany. Zachowano 12 grup / 36 MASTER, zależności i mapowania źródłowe. |
| Wspólna regresja | MASTER-00-02 ukończony przez #389: zamrożony wzorzec 255 dokumentów i pełne porównanie pól. |
| Formularz i anulowanie AI | #392 scalony wraz z historiami #379/#391. Oba ustalenia mają osobne kryteria i dowody. |
| Modele AI | #396 dostarczył naprawy instalatora, a #397 rzeczywisty adapter LLM i lokalną obsługę instalacji w UI. PR #397 i jego wynikowy main `131eb29…` mają pełny odbiór CI. MASTER-01-01/02 pozostają częściowe. |
| Bieżąca wersja main | `00248dddb06bc6b2809d6d18cc2a39027705c662`, drzewo `82d13374d7f63775fb963a3815ffc1d24720b832`, po dokumentacyjnym #400; odczyt 10 grudnia o 06:18:12 Europe/Warsaw. |
| Ostatni pełny odbiór aplikacji | `131eb29fa719bcadd2bd0a3376a885081f47c83e`: PR #397 przeszedł 6/6 workflow; wynikowe main 3/3 workflow push, API 26 7/7 i GUI API 34 322 app + 4 PAdES. |
| Kandydat dalszych napraw | `8deaee81e10c7a24e69cfd65935c7ee4c348828b` na `fix/ai-model-repairs-20261210`: wszystkie wcześniejsze naprawy, jedna operacja DOCX od generowania do zapisu oraz poprawne dopasowanie i centrowanie zastąpionych obrazów. Eksporter i XML 8/8 JVM; UI przejrzane statycznie, bez scalenia i nowego Android CI. |
| APK | debug-latest wskazuje `131eb29fa719bcadd2bd0a3376a885081f47c83e`; 417 767 692 bajty, SHA-256 potwierdzony przez API/log/checksum. Tymczasowy klucz debugowy GitHub Actions; aktualizacja istniejącej instalacji wymaga osobnego odbioru. |
| Ochrona main | Brak wymuszonych kontroli pozostaje P0 w MASTER-00-03/MASTER-11-01. |
| Android | 93 możliwości / 372 podzadania nadal planning_only; informacyjne strony i plan nie oznaczają 93 aktywnych integracji. |
| OpenMed | Audyt i plan są scalone; nie potwierdzono działającego SDK ani Centrum medycznego. |

### Rozstrzygnięcia bieżących PR

| PR | Formalny stan | Głowa | Dostawa / dalszy krok |
|---|---|---|---|
| [#379](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/379) | scalony | `4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a` | Zmiany dostarczone przez #392; zachować historyczne wyniki własnej głowy i osobny odbiór pełnej integracji. |
| [#391](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/391) | scalony | `1f086b8f990402a0e9f1685a71ef2ec222fec38c` | Historyczny przebieg GUI własnej głowy był nieudany. Naprawiony formularz dostarczono przez zieloną integrację #392; wyników własnej głowy nie zmieniono. |
| [#392](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/392) | scalony | `de5e88847892b8d4e847a870881a659174e06edf` | Dostarczono formularz i kontrole anulowania AI; każde ustalenie rozliczone oddzielnie. Pełne CI integracji zakończone sukcesem. Nie oznacza podłączenia LLM. |
| [#394](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/394) | scalony | `1c4252af6308b251f707755fc8abbdbf92f0ba13` | Historia zachowana w #396; odbiór tego pakietu nie zastępuje testu UI ani podłączenia runtime. |
| [#395](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/395) | scalony | `19dd1c18a303e8576a09be6d43903c9448faeb15` | Historia zachowana w #396; odbiór tego pakietu nie zastępuje testu UI ani podłączenia runtime. |
| [#396](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/396) | scalony | `f3ba427c2a51a8d27da37ae54d12ef7d41f6b548` | Naprawy instalatora przyjęto przez #396 do main; historie #394 i #395 zachowano. |
| [#397](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/397) | scalony | `58babeace5f84b6fb9ac0e4e495497ba3fb41500` | Main `131eb29fa719bcadd2bd0a3376a885081f47c83e`; drzewo identyczne z testowanym połączeniem. Sześć kontroli PR i trzy kontrole push/main zakończone sukcesem; nowe APK wskazuje ten sam commit. |
| [#398](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/398) | otwarty; źródło nieuzgodnione; `dirty` | `55deb7ebee39f2b60a8f0414b4549f57d6250b68` | Historia zachowana przez P2 `d3db3d5…` w rozszerzonym kandydacie `3c257313…`. Źródło PR niezmienione; uzgodnienie przed integracją pozostaje odrębne. |
| [#399](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/399) | otwarty; `clean` | `b01fe144ee4d1891872a710d6a916fd61d744cb5` | Kod i historia niezmiennego dowodu klucza są w rozszerzonym kandydacie `3c257313…`; źródło PR niezmienione, bez scalenia do main. |

Wcześniejsze #381/#383/#388 dostarczono przez #389; #386 i #390 rozliczają dokumentację, a #387 jest zamkniętym duplikatem. Ich historyczne wyniki zachowano w JSON. Wynik integracji nie zastępuje wyniku własnej historycznej głowy PR.

### Dowody CI

| Weryfikacja | Testowany zakres | Wyniki |
|---|---|---|
| Integracja #392 | Głowa `de5e88847892b8d4e847a870881a659174e06edf`, testowane połączenie `193bd03f60e7037d364efdefbffe1d3050cca63a`; wynikowy main `60652b76378561e20f45889a4d9b3a34da4248a2` ma tę samą zawartość drzewa | [Repository compliance (alfa)](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388245829) — success; [Android prototype build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388246054) — success; [Android GUI validation](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388245560) — success |
| Integracja #396 | Głowa `f3ba427c2a51a8d27da37ae54d12ef7d41f6b548`; testowane połączenie `ed9288c198b13353e076843600caea53d3f51204` z bazą | [Android prototype build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48393717242) — success; [Repository compliance (alfa)](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48393717219) — success; [Android GUI validation](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48393717154) — success |
| Poprzedni pełny odbiór main | `13c98bfe2b5216a865142add27126b8f74cf3065` | [Android GUI validation](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48395687036) — success; [Android prototype build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48395686948) — success; [Repository compliance (alfa)](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48395686704) — success |
| Ostatni pełny odbiór aplikacji po #397 | `131eb29fa719bcadd2bd0a3376a885081f47c83e` — dokładny checkout potwierdzony w logu każdego joba | [Compliance](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584250) — success; [build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584134) — success, JVM/DOCX/oba ABI/APK; [GUI](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584159) — success, API 26 7/7 i pełny API 34 322 app + 4 PAdES |

### Rozliczone naprawy i pozostały zakres

| Ustalenie | Właściciel | Dostarczony wynik |
|---|---|---|
| PR379_TEMPLATE_MARKDOWN | MASTER-07-01 | #392: 27 pól, § 1–7, nota, podpisy, puste pola, wielostronicowy PDF i podgląd. Odbiór techniczny odrębny od oceny prawnej. |
| AI_CANCEL_LATE_TOOL_EXECUTION | MASTER-03-01 | #392: sześć regresji, brak późniejszych operacji po anulowaniu, utrzymana autoryzacja, zakres i limity. Nie oznacza podłączenia LLM ani cofnięcia zakończonej operacji. |
| Instalator modeli AI | MASTER-01-02 | #396 (scalony): migracja rejestru, sprawdzanie aktywacji, wznowienie HTTP, odzyskanie artefaktu po przerwaniu i bezpieczne usuwanie. 23 nowych testów; pełny zakres UI, runtime, aktualizacji i rollback pozostaje otwarty. |

[Przegląd formularza](../audits/civic-agreement-rendering-review-2026-12-09.md) opisuje błąd źródłowego #379. Dawne [GUI failure #391](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48384046148) i [sześć nieudanych regresji przed poprawką](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48385879364/job/148596100302) pozostają dowodami historycznymi. Stan scalenia, wynik testów, aktywacja funkcji i publikacja APK są rozliczane oddzielnie.

Czasowe odpowiedzi HTTP 408/429/500/502/503/504 zachowują poprawną część pobrania do ponowienia. Poprawkę obejmują trzy nowe regresje downloadera i koordynatora. Osobny przebieg JVM: 40 testów, 0 błędów; Kotlin 2.2.21, 12 plików produkcyjnych katalogu i dwie klasy testowe. Na poprzedniej głowie dwie nowe regresje odtworzyły błąd. Pełne CI Androida pozostaje odrębną bramką.

### Kontynuacja P1: lokalny LLM i obsługa instalacji

**Dostarczono i odebrano #397; stan: `merged_verified_on_main`.** [PR #397](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/397) scalono 9 grudnia o 22:33:59 Europe/Warsaw do `131eb29fa719bcadd2bd0a3376a885081f47c83e`. Głowa `58babeace5f84b6fb9ac0e4e495497ba3fb41500`, testowane połączenie `771716fb59daaedcd977d6a1c7dc2f01d9d46212` i wynikowy main mają identyczne drzewo `ac0e0116d0bdd036805515a29115fae345c19564`. Rodzice scalenia: `e950157cdc61c9b0b8790d8333030726f2c31415` i głowa PR. Szczegóły: `progress.localLlmAndModelMaintenance` w JSON.

Historia poprzedniej głowy `d69de98b937781aec34cb90e6c95c9aabb2f5822`: [Android prototype build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48403852381) przeszedł JVM, walidację DOCX i kompilację APK obu ABI; [natywny job API 26](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48403852339/job/148660623259) zakończył 7/7 testów sukcesem. Trzy osobne workflow przeglądarki, mostu i ruchu podglądu nie przeszły: logi wykazały `CXX1300`, brak CMake 3.31.6. Nie uznano tych awarii za pominięte lub zaliczone testy.

Trzeci commit `58babeace5f84b6fb9ac0e4e495497ba3fb41500` dodaje wyłącznie przypięcie NDK/CMake w tych trzech workflow (**+51/−0**). Ponowny odbiór wszystkich sześciu workflow dla tej głowy zakończył się sukcesem. Wyniki wcześniejszej głowy pozostają historyczne; wynikowe main przeszło także odrębny odbiór trzech workflow push.

| Zakres | Dostarczona zmiana | Nadal do odebrania |
|---|---|---|
| MASTER-01-01 | Rzeczywisty `LlamaCppProvider`, własny JNI i llama.cpp v1.1.1 przypięty do `1579b02545274244eb159d204218d8dfab37baf0`; podpisany katalog, aktywny rekord, SHA-256, ścieżka i ABI/RAM są sprawdzane przed użyciem modelu. | Produkcyjne zaufanie, rozmowa w UI oraz pomiary na fizycznym ARM64. |
| MASTER-01-02 | Lokalne usuwanie z potwierdzeniem, ochrona aktywnej wersji i wspólny monitor rejestru; Qwen zapisuje preferencję bez błędnego dopasowania publicznego ID do manifestu. | Produkcyjna instalacja/aktywacja, aktualizacja, rollback i odrębna integracja dalszych poprawek instalatora. |
| MASTER-11-01 | Nowy natywny job API 26 x86_64 poprzedza pełny GUI i publikację APK. | Pozostałe kryteria wybranego wydania, w tym podpis i aktualizacja na fizycznym urządzeniu. |

Walidacja lokalna: **32 nowe testy JVM** (16 dostawcy, 9 źródła zweryfikowanego modelu, 7 obsługi instalacji) oraz **40 wcześniejszych regresji katalogu**, bez błędów. **Trzy testy rzeczywistej inferencji** Qwen2.5-0.5B Q4_0 przeszły osobno w Release i Debug na hoście x86_64: strumień i ponowne żądanie, anulowanie oraz odrzucenie tokenu zmieniającego rolę. Wagi mają SHA-256 `7671c0c304e6ce5a7fc577bcb12aba01e2c155cc2efd29b2213c95b18edaf6ed`; [pełne przypięcie i warunki testu](../architecture/llama-cpp-runtime-v1.1.1.md) są zapisane odrębnie. Wagi nie są częścią APK ani repozytorium.

**Odbiór PR: 6/6 workflow.** [GUI](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48405873711): API 26 **7/7**, pełny API 34 **322/322 app + 4/4 PAdES**, zakończony o 22:33:13 Europe/Warsaw; [build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48405873254): JVM, DOCX i APK obu ABI; [compliance](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48405873376), [ruch podglądu](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48405873263), [przeglądarka](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48405873421) i [most](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48405873228) także zakończone sukcesem. Wyspecjalizowane kontrole obejmują odpowiednio 18, 9 i 22 testy — są podzbiorami pełnej instrumentacji, nie dodatkowymi unikatowymi testami. Wszystkie logi wskazują checkout `771716fb59daaedcd977d6a1c7dc2f01d9d46212`.

**Historyczny main po #397: odbiór zakończony, 3/3 workflow push.** [Compliance](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584250) (job 148684749850), [build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584134) (job 148684748961: JVM, DOCX i APK obu ABI) oraz [GUI](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584159) zakończyły się sukcesem. Natywny [job API 26](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584159/job/148684750795) przeszedł **7/7** testów, a [pełny job GUI API 34](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48410584159/job/148690103309) **322 testy app + 4 PAdES**. GUI zakończono o 22:59:51 Europe/Warsaw. Log każdego joba potwierdza dokładnie checkout `131eb29fa719bcadd2bd0a3376a885081f47c83e`. Trzy kontrole wyspecjalizowane mają wyłącznie trigger `pull_request`; nie dopisujemy ich do przebiegów main. Odczyt całości potwierdzono o 23:00:59 Europe/Warsaw.

Pięć nowych testów UI oraz siedem natywnych scenariuszy odebrano w PR i wynikowym main. Ekran rozmowy nadal wywołuje `localAssistantHelp()`; nie skonfigurowano produkcyjnego katalogu zaufania. Wszystkie trzy zadania pozostają **częściowo wykonane**. Liczba zadań, ich właściciele, zależności i kolejka pozostają bez zmian.

### Testowe APK po #397

[Wydanie debug-latest](https://github.com/bartoszruta26-droid/mObywatel-2.0/releases/tag/debug-latest), identyfikator **440004972**, było gotowe 9 grudnia o **22:59:29 Europe/Warsaw**. Tag i `target_commitish` wskazują dokładnie `131eb29fa719bcadd2bd0a3376a885081f47c83e`.

| Zasób | Identyfikator | Rozmiar | SHA-256 |
|---|---|---:|---|
| [app-debug.apk](https://github.com/bartoszruta26-droid/mObywatel-2.0/releases/download/debug-latest/app-debug.apk) | 857442429 | 417 767 692 bajty | `e99f221bee73422b8444ac078315e2f1d82e29cbabf04059b4bdbc3586636b33` |
| [app-debug.apk.sha256](https://github.com/bartoszruta26-droid/mObywatel-2.0/releases/download/debug-latest/app-debug.apk.sha256) | 857442434 | 125 bajtów | `64df0bc8f27ed7bb2e160196166c2ec790cf0c79bd924cee9279bd7daf24f532` — skrót samego pliku checksum |

Treść pobranego pliku checksum zawiera identyczny SHA-256 APK jak API GitHub i log upload. Skrót samego pobranego pliku checksum także zgadza się z API. Zasób APK zaktualizowano o 22:59:29, a checksum o 22:59:13 Europe/Warsaw. **Całego APK nie pobierano ani nie hashowano lokalnie**; potwierdzono zgodność pochodzenia i opublikowanych sum.

Pakiet pozostaje podpisany tymczasowym kluczem debugowym runnera; brak stałych sekretów podpisujących i potwierdzenia ciągłości aktualizacji istniejącej instalacji. Kandydaty P2 i dalszych napraw opisane niżej nie są częścią tego APK.

### Dalsze naprawy instalatora w MASTER-01-02

Poniższy zapis zachowuje **historyczny kandydat P2 z 9 grudnia** i jego dowód 61/61. Rozszerzony kandydat z 10 grudnia, obejmujący również #399 oraz nowe poprawki, ma osobny [raport i wynik 105/105](../audits/ai-model-continuation-2026-12-10.md).

**Stan: `implemented_on_branch_pending_integration`.** Gałąź `fix/model-installer-outcome-and-staging-20261209` pochodzi z main `131eb29fa719bcadd2bd0a3376a885081f47c83e`. Jej zapisany kandydat to [commit scalający `d3db3d52069d0982ffe61a8225d64653bac2de48`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/d3db3d52069d0982ffe61a8225d64653bac2de48), drzewo `ad25fa341d4e26ed9f0bc53db7bc0ede81e53c80`, rodzice `457c3836ecdd83cfc7d54c7581c5a1c78499fb5c` i `55deb7ebee39f2b60a8f0414b4549f57d6250b68`. API potwierdziło drzewo, obu rodziców, dokładnie cztery zmienione pliki wobec main oraz zgodność czterech blobów z lokalnie zweryfikowanym kodem. Lista blobów: `progress.modelInstallerResilience.sourceBlobs` w JSON.

Pierwotne commity [obserwatora i sprzątania — `1d7910c407bba58d9d38e1561a17c7dcd812b4ea`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/1d7910c407bba58d9d38e1561a17c7dcd812b4ea) oraz [plików roboczych — `457c3836ecdd83cfc7d54c7581c5a1c78499fb5c`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/457c3836ecdd83cfc7d54c7581c5a1c78499fb5c) pozostają w historii. **Main i APK po #397 nie zawierają tych poprawek P2.** Istniejący PR #398 nadal wskazuje alternatywną głowę `55deb7eb…`; opis PR wskazuje wspólnego kandydata, ale jego źródło nie zostało przesunięte. Nie utworzono drugiego PR tej dostawy.

Oba wcześniejsze ustalenia P2 pozostają otwarte w `MASTER-01-02` jako **`implemented_pending_integration`**. Nie blokują historycznej dostawy #396 i nie tworzą nowych zadań MASTER.

| Ustalenie | Wykonany zakres na gałęzi | Następny krok |
|---|---|---|
| MODEL_INSTALL_OBSERVER_CLEANUP_ERRORS | Zwykłe wyjątki wszystkich obserwatorów są informacyjne; błędy sprzątania nie maskują zatwierdzonego sukcesu. `installWithDiagnostics` zachowuje raport, a starsze `install` automatycznie zapisuje zanonimizowaną diagnostykę. | Uzgodnienie źródła istniejącego #398, integracja i odrębny odbiór. |
| MODEL_STAGING_AFTER_PROCESS_KILL | UUID, rozpoznanie właściciela i oczekująca blokada chronią działającą instalację; sprzątanie usuwa rozpoznane osierocone pliki po zakończeniu procesu. Zdrowy `model.bin` jest odczytywany bez tworzenia metadanych blokady. | Uzgodnienie istniejącego #398 i odbiór integracji, z zachowaniem ograniczeń plików historycznych. |

Koordynator nadaje pierwszeństwo fatalnemu `Throwable`, następnie anulowaniu lub przerwaniu, następnie zwykłemu wyjątkowi; wcześniejszą przyczynę zachowuje jako `suppressed`, którego kolejność nie jest częścią kontraktu. Zabezpiecza samosupresję, podejmuje oba działania sprzątające niezależnie i zachowuje możliwość wznowienia po przerwanym transferze I/O. Zdrowa instalacja działa także przy dostępie tylko do odczytu; sprzątanie uruchamia się przy odzyskiwaniu nieopublikowanego modelu oraz jawnym install/remove. Zanonimizowane logowanie ze starszego API zostało wdrożone i niezależnie zaakceptowane.

**Walidacja historycznego kandydata P2: 61/61 testów JVM — 17 nowych regresji i 44 dotychczasowe, 10,325 s.** Wynik dotyczy dokładnie `d3db3d52069d0982ffe61a8225d64653bac2de48`; kompilacja Kotlin obejmuje 18 plików produkcyjnych i cztery testowe:

| Zestaw | Testy | Nowe regresje |
|---|---:|---:|
| ModelCatalogInfrastructureTest | 38 | 10 |
| FileModelArtifactStagingTest | 7 | 7 |
| InstalledModelMaintenanceTest | 7 | 0 |
| VerifiedLlamaModelSourceTest | 9 | 0 |

**Poprzedni dowód zachowano w historii:** 59/59 JVM, 15 nowych regresji i 44 dotychczasowe, dotyczyło `457c3836ecdd83cfc7d54c7581c5a1c78499fb5c`, drzewa `8ff50e93f606afc34cf2a5976675564aaf11feb2` i klas 36 + 7 + 7 + 9. Historyczny, celowany odbiór pierwszego commitu `1d7910c4…` wynosił 36/36. Osobny przebieg 7/7 testów magazynu obejmował rzeczywisty proces JVM: ochronę blokadą podczas jego życia oraz sprzątanie po `destroyForcibly`; te same siedem regresji wchodzi w 59/59 oraz jego późniejszy odbiór 61/61. Historie: `validationHistory`, `sourceHistory` i historie walidacji obu ustaleń w JSON.

Nie uruchomiono nowego Android CI ani emulatorów. Wyniki CI #397 dotyczą wcześniejszego kodu; testy alternatywnego #398 nie zostały przeniesione, a jego CI nie stanowi dowodu odbioru wybranego wariantu P2.

**Ograniczenie:** nieoznaczone historyczne `.model-<nanoTime>.part`, pliki z nieprawidłowymi rekordami owner i pliki w odmiennym formacie #398 nie są automatycznie migrowane ani kasowane, ponieważ brak rozpoznanej własności.

#### Porównanie z równoległym PR #398 i zachowanie historii

Porównano [PR #398](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/398), gałąź `fix/master-01-02-install-outcome`, głowę `55deb7ebee39f2b60a8f0414b4549f57d6250b68`, z gałęzią P2. **Wybrano wariant P2 z automatycznym, zanonimizowanym logowaniem diagnostyki starszego API `install` z #398.** Rozstrzygnięcie jest zapisane w `d3db3d5…`, którego drugi rodzic zachowuje historię #398.

| Obszar porównania | Wybrany kontrakt i rozstrzygnięcie |
|---|---|
| Pliki robocze i współbieżność | UUID, rozpoznanie właściciela i oczekująca blokada z wariantu P2; ochrona plików działającej instalacji. |
| Zdrowa instalacja | Odczyt `model.bin` bez tworzenia metadanych blokady, także przy dostępie tylko do odczytu. |
| Wynik instalacji i obserwatorzy | `installWithDiagnostics`; zwykłe błędy wszystkich obserwatorów są informacyjne. Zwykłe błędy sprzątania nie maskują zatwierdzonego sukcesu. |
| Wyjątki kontrolne i fatalne | Pierwszeństwo fatalnego `Throwable`, następnie anulowania/przerwania, następnie zwykłych wyjątków. Kolejność `suppressed` nie jest częścią kontraktu. |
| Diagnostyka starszego API | Automatyczne, zanonimizowane logowanie z #398 dla wywołujących `install`, którzy nie odbierają raportu `installWithDiagnostics`; wdrożone i niezależnie zaakceptowane. |
| Zgodność plików roboczych | Bez migracji i usuwania nieoznaczonych plików historycznych oraz plików w odmiennym formacie #398. |

**Istniejący PR #398 pozostaje otwarty na alternatywnej głowie `55deb7eb…`.** Jego opis zaktualizowano 9 grudnia o 23:16:12 Europe/Warsaw, wskazując wspólnego kandydata `d3db3d5…` i potrzebę uzgodnienia źródła przed scaleniem. Zmiana opisu nie przesuwa gałęzi ani nie zmienia kodu objętego CI tego PR. [PR #399](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/399), głowa `b01fe144ee4d1891872a710d6a916fd61d744cb5`, dotyczy niezależnego niemutowalnego dowodu klucza; pozostaje otwarty i niezmieniany, poza tym historycznym kandydatem P2. Jego kod i historia są teraz zachowane w rozszerzonym kandydacie z 10 grudnia opisanym odrębnie w progress.aiModelRepairContinuation.

**Techniczny następny krok:** przed integracją ponownie odczytać aktualne HEAD rozszerzonego kandydata z progress.aiModelRepairContinuation, źródłowych gałęzi #398/#399 i main. Następnie uzgodnić przesunięcie źródła istniejącego #398 do aktualnego kandydata zawierającego obie historie, bez tworzenia drugiego PR i bez utraty ewentualnych nowszych zmian. Dopiero rzeczywista integracja i odbiór właściwego zakresu pozwolą zamknąć oba ustalenia. **Nie wykonywać przesunięcia automatycznie w obecnym trybie prac kodowych bez nowego Android CI.** Main i APK po #397 pozostają osobnym, wcześniejszym checkpointem.

**Tryb dalszej kontynuacji:** istniejący cogodzinny harmonogram został dostosowany do dalszych zmian kodu, zapisu gałęzi i krótkiej lokalnej weryfikacji. Nie uruchamia nowych workflow Androida ani emulatorów i nie czeka na ich zakończenie; istniejące bramki jakości pozostają włączone. Ten zapis nie uruchamia harmonogramu ani żadnego zadania CI.

### Kontynuacja napraw AI — 10 grudnia 2026

**Stan: `implemented_on_branch_pending_main`.** Rozszerzony kandydat [`3c257313391bde2b464704157969ea8a9ac485ba`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/3c257313391bde2b464704157969ea8a9ac485ba) jest zapisany na gałęzi `fix/ai-model-repairs-20261210`. Zachowuje bieżący main z dokumentacją #400, wariant P2 `d3db3d5…`, źródłową historię #398 oraz kod i historię #399. API potwierdziło głowę, drzewa i rodziców czterech commitów 10 grudnia o 06:18:12 Europe/Warsaw.

| Ustalenie | Właściciel | Wykonany zakres na gałęzi |
|---|---|---|
| `MODEL_STAGING_LOCK_WAIT_INTERRUPTION` | MASTER-01-02 | Przerywalne oczekiwanie za inną instancją magazynu; zachowana flaga przerwania i aktywny zapis, bez wejścia w kanał blokady i pliki robocze po przerwaniu oczekiwania. |
| `LLM_UTF8_TOKEN_BUDGET_SPLIT` | MASTER-01-01 | Przy limicie `LENGTH` zachowany kompletny tekst i pominięty wyłącznie poprawny niepełny znak UTF-8, bez dodatkowego tokenu. Błędne bajty, w tym `ED A0`, oraz ucięty rzeczywisty koniec strumienia pozostają błędem. |
| `MODEL_LIFECYCLE_PROOF_MUTABILITY` — zachowany #399 | MASTER-01-02 | Niezmienny wynik autoryzacji bez publicznego `copy()` i bez aliasu modyfikowalnej listy. Historyczny audyt i jego odbiór pozostają odrębne. |

**Wspólny odbiór: 105/105 JVM, 0 błędów, 15,618 s; 18 plików produkcyjnych i siedem testowych.** Cztery nowe metody regresyjne obejmują jedną naprawę blokady i trzy scenariusze UTF-8. Przed poprawkami: 8 testów / 1 niepowodzenie oraz 19 testów / 2 niepowodzenia; po poprawkach zestawy celowane przeszły 8/8 i 19/19. Wynik zbiorczy pochodzi z lokalnego commitu `cebfab40b4be22a3bc4d8be42d5aefce3eaf4ff9`; jego drzewo `b5444bf3107d96b00f162a9871da2ad66acbcefa` jest identyczne z drzewem zdalnego commitu kodu `3c257313…`. Nowy zapis dokumentacji nie zastępuje testu kodu.

#398 i #399 pozostają otwarte i niezmienione. Historyczne 3/3 workflow i 4/4 kontrole każdego PR dotyczą innych testowanych połączeń z bazą `131eb29…`; nie potwierdzają tego kandydata. Dla nowej gałęzi API Actions zwróciło 0 przebiegów. Nie utworzono nowego PR, nie uruchomiono Android CI, emulatora ani natywnej inferencji i nie przygotowano nowego APK. Uzgodnienie źródła #398, odbiór integracji i main pozostają osobnymi krokami. Oba zadania MASTER pozostają częściowe.

[Szczegółowy audyt, pochodzenie commitów i liczby klas](../audits/ai-model-continuation-2026-12-10.md) · rejestr `progress.aiModelRepairContinuation` w JSON. Dawne dowody 61/61 P2, niezmienności #399 i CI #397 zachowano bez nadpisywania.

### Ręczna kontynuacja: anulowanie szkicu i limit odpowiedzi

**Stan: `implemented_on_branch_pending_main`.** Commit tego wcześniejszego etapu
[`a5918a0360cf3a87aec262e2bcac9d81e4e717b5`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/a5918a0360cf3a87aec262e2bcac9d81e4e717b5)
zachowuje poprzednią gałąź i dodaje dwa ustalenia:

| Ustalenie | Właściciel | Dostarczona zmiana |
|---|---|---|
| DOCUMENT_DRAFT_CANCELLATION_BOUNDARIES | MASTER-03-02 | Przerwane żądanie nie rozpoczyna generowania ani nie zwraca szkicu po anulowaniu walidacji lub parsowania. |
| LLM_STOP_OUTPUT_LIMIT_ACCOUNTING | MASTER-01-01 | Limit obejmuje publikowany tekst; znacznik STOP i odrzucony przyrostek nie powodują fałszywego przekroczenia. |

Weryfikacja obejmuje **20/20 testów szkicu i 23/23 testy dostawcy LLM w osobnych przebiegach**,
osiem nowych metod regresyjnych i odtworzenie błędów przed zmianami. Zachowano ochronę
przed rzeczywistym nadmiarem tekstu, za dużym fragmentem i niepoprawnym UTF-8.
Nie uruchamiano ponownie całego zestawu 105 testów ani Androida. Komponent szkicu i LLM
nadal wymagają właściwego podłączenia do UI; nie zamknięto całych zadań MASTER.

[Raport i dokładne dowody](../audits/ai-cancellation-and-output-limit-2026-12-10.md);
zapis strukturalny: `progress.aiManualRepairContinuation`. Następna praca zaczyna się
od świeżego odczytu aktualnej głowy tej samej gałęzi i kolejki, bez powtarzania tych poprawek.

### Ręczna kontynuacja: limity pól szkicu i ścisły JSON

**Stan: `implemented_on_branch_pending_main`.** [Commit `99fd90c260b52bfc296f1e1f9bc0bfc9a51a7717`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/99fd90c260b52bfc296f1e1f9bc0bfc9a51a7717)
rozwiązuje dwa kolejne ustalenia w `MASTER-03-02`:

- `DOCUMENT_DRAFT_TEMPLATE_LENGTH_LOSS`: limit szablonu jest przenoszony do pola przez parser i adapter formularzy; obowiązuje przy edycji, kopiowaniu i potwierdzaniu. Panel odrzuca zbyt długą zmianę przed wywołaniem operacji domenowej.
- `DOCUMENT_DRAFT_LENIENT_JSON`: wspólny ścisły dekoder odrzuca dodatkowy tekst, drugie obiekty, duplikaty nazw i niestandardową składnię. Konwersja surowego UTF-16 nie wprowadza cicho znaku zastępczego.

**Weryfikacja: 48/48 + 6/6 JVM**, 12 nowych metod regresyjnych, osobne odtworzenie błędów
przed zmianami. Panel Compose oceniono statycznie; nie wykonywano Androida ani ponownie
wcześniejszych zestawów LLM/instalatora. MASTER pozostają w dotychczasowych stanach.
[Raport i ograniczenia](../audits/draft-template-limits-and-json-2026-12-10.md) oraz
`progress.documentDraftRepairContinuation` zawierają dokładne bloby i zakresy weryfikacji.

**Dalszy los wskazanego kandydata:** przeplot instalacji dwóch koordynatorów został
następnie odtworzony i naprawiony w poniższej kontynuacji. Pierwotne ustalenie i jego
rozstrzygnięcie zachowano w JSON; nie jest już kandydatem bez reprodukcji.

### Ręczna kontynuacja: wspólne operacje modeli

**Stan: `implemented_on_branch_pending_main`.** [Commit `0843cbba2bda29a934b9a6ed44bbe9ee2126e8b5`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/0843cbba2bda29a934b9a6ed44bbe9ee2126e8b5)
rozwiązuje `MODEL_INSTALL_CONCURRENT_REGISTRY_COMMIT` w `MASTER-01-02`. Odtworzono
nadpisanie aktywnego wyboru, sukces po usunięciu pliku oraz skasowanie artefaktu
przejętego przez drugą instalację podczas wycofania pierwszej.

Instalacja, aktywacja i usuwanie tej samej wersji korzystają ze wspólnej przerywalnej
blokady, obejmującej także rollback i cleanup. Klucz zawiera kanoniczną ścieżkę
rejestru, model i wersję. Sieć i hashowanie nie trzymają blokady całego rejestru ani
zaufania. Ochrona dotyczy jednego procesu i właściwych API cyklu życia.

**Odbiór: 51/51 JVM**, sześć nowych metod regresyjnych, 13 plików produkcyjnych,
2 testowe, JUnit 10,043 s. Docelowy zestaw przed naprawą: 44 testy / 5 błędów nowych
scenariuszy. Weryfikacja obejmuje także przerwanie oczekiwania, pracę nad innym
modelem i odrzucenie ponownego wejścia. Nie uruchomiono Androida ani nowego APK.

[Raport, pochodzenie i ograniczenia](../audits/model-lifecycle-concurrency-2026-12-10.md)
oraz `progress.modelLifecycleRepairContinuation` zawierają dokładne bloby i wyniki.
Kolejny przebieg wraca do istniejącej kolejki AI i świeżego odczytu gałęzi; produkcyjne
podłączenie zarządzania modelami i integracja do main nadal wymagają osobnego odbioru.

### Ręczny rozwój: dezaktywacja modelu z istniejącego UI

**Stan: `implemented_on_branch_pending_main`.** [Commit `8a2e570406503ba0319ae7b7db77a8eaa4edffda`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/8a2e570406503ba0319ae7b7db77a8eaa4edffda)
usuwa blokadę `MODEL_ACTIVE_DEACTIVATION_MISSING` w `MASTER-01-02`.
Aktywnej wersji nie można było usunąć, a ekran bez skonfigurowanego katalogu
nie oferował wyboru zastępczej. Nowa akcja „Dezaktywuj model” działa w obu
rodzajach kart, wymaga potwierdzenia i zachowuje plik do osobnego usunięcia.

Operacja zmienia tylko wskazaną parę model/wersja. Nie zapisuje nic dla rekordu
brakującego lub już nieaktywnego, pozostawia później wybrany model aktywny
i zachowuje niezależny wybór ASR/TTS. Korzysta z blokady cyklu życia przed
monitorem rejestru; nie wymaga katalogu, gotowego silnika ani istniejącego artefaktu.

**Odbiór: 21/21 JVM**, pięć nowych metod w dwóch rozłącznych przebiegach:
dezaktywacja 4 + dotychczasowe utrzymanie 7, a źródło LLM 10. Potwierdzono
odrzucenie kolejnego użycia i utratę aktualności wcześniej wydanego modelu.
Nie jest to gwarancja natychmiastowego przerwania operacji natywnej.
UI oraz delegata testu Androida przejrzano statycznie; Androida ani APK nie budowano.

[Raport i zakres](../audits/model-deactivation-2026-12-10.md) oraz
`progress.modelDeactivationContinuation` wiążą wynik z dokładnymi źródłami.
Produkcyjna instalacja/aktywacja, rzeczywisty LLM w rozmowie i integracja do main
pozostają dalszą pracą. Statusy 36 zadań MASTER zachowano.

### Ręczny rozwój: odnajdywanie rozmów i ochrona kopii PDF

**Stan: `implemented_on_branch_pending_main`.** [Commit historii `af76878f03e575a9f6a08eb9a12516c49188cb18`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/af76878f03e575a9f6a08eb9a12516c49188cb18)
dostarcza połączony przepływ `MASTER-03-01`: historia i nowa rozmowa w zwykłym
asystencie i popupie, wyszukiwanie w tytułach oraz pytaniach i odpowiedziach,
fragment trafienia, ujawnienie starszej wiadomości oraz kolejne 12 wcześniejszych.
Powrót i otwarcie tego samego ID zachowują niewysłany tekst. Wybrany identyfikator
jest sprawdzany na aktualnym zapisie przed ustawieniem `lastId`.

**9/9 JVM**, pięć nowych metod, obejmuje wyłącznie domenę historii: 1 plik
produkcyjny, 2 testowe, JUnit 0,138 s. Implementacja szyfrowanego magazynu
i format zapisu są zachowane po wydzieleniu modeli. UI ma przegląd statyczny.

Osobny [commit PDF `aba5f7f984c8f5fe25640d7b7d6e6bff5e180bba`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/aba5f7f984c8f5fe25640d7b7d6e6bff5e180bba)
naprawia `PDF_EDITOR_REOPEN_OVERWRITES_WORKING_COPY` w `MASTER-03-02`.
Przycisk i callback nie uruchamiają ponownej ekstrakcji, gdy edytor ma już kopię.
Pierwsze otwarcie, ponowienie po błędzie, edycja i eksport pozostają dostępne.
Ta poprawka ma **odbiór statyczny**; nie przypisuje się jej testów JVM historii.

[Raport](../audits/assistant-history-and-pdf-working-copy-2026-12-10.md) i
`progress.assistantHistoryContinuation` wiążą oba commity z właściwym zakresem.
Rozmowa nadal używa `localAssistantHelp`; LLM, narzędzia i pełny przepływ szkicu
pozostają dalszą pracą. Zachowano wszystkie statusy MASTER i wcześniejsze dowody.

### Ręczne naprawy: użyteczne źródła uzupełniania formularza

**Stan: `implemented_on_branch_pending_main`.** [Commit `29611e2c07666b8953abfec0855d7ec39c0eadf2`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/29611e2c07666b8953abfec0855d7ec39c0eadf2)
naprawia `OFFICIAL_PREFILL_UNUSABLE_SOURCES` w `MASTER-03-02`. Obecność rekordu
z domyślnymi wskazówkami nie wystarcza już do pokazania dokumentu jako źródła.
Wspólna reguła listy i propozycji wymaga jednoznacznego, niepustego imienia lub
nazwiska, które mieści się w limicie pasującego pustego pola docelowego.

Metadane są przygotowywane w IO i pamiętane względem przekazanego zestawu
rekordów. Edycja lokalnych pól przelicza tylko kwalifikację, a wybór źródła
ponownie tworzy propozycję. Dodano komunikaty wczytywania, braku danych
oraz błędów; wadliwe pojedyncze źródło nie usuwa poprawnych pozycji.
Przegląd, ochrona istniejących danych i osobny zapis pozostają zachowane.

**10/10 JVM**, cztery nowe metody: adapter 6 dotychczasowych + kwalifikacja 4;
JUnit 0,112 s, 19 plików produkcyjnych z zależnościami i 2 testowe. Bazowa
diagnoza rzeczywistych zasobów potwierdziła rozbieżność menu i adaptera,
bez przypisywania jej nieudanego JUnit ani wykonania Androida. UI ma niezależny
przegląd statyczny. Istniejące wartości zastępcze repozytorium zachowano;
nowy stan błędu nie wykrywa każdej ukrytej awarii odczytu.

[Raport](../audits/official-form-source-eligibility-2026-12-10.md) i
`progress.officialFormSourceEligibilityContinuation` wiążą wynik z dokładnymi
blobami i zakresem. Statusy MASTER, wcześniejsze dowody i gałęzie PR zachowano.
Pełny przepływ dokumentu i integracja do main pozostają dalszą pracą.

### Ręczne naprawy: eksport DOCX i dopasowanie obrazu

**Stan: `implemented_on_branch_pending_main`.** [Commit `8deaee81e10c7a24e69cfd65935c7ee4c348828b`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/8deaee81e10c7a24e69cfd65935c7ee4c348828b)
naprawia `DOCX_EXPORT_PENDING_BYTES_OVERLAP` i `DOCX_IMAGE_FIT_ASPECT_RATIO`
w `MASTER-03-02`. Blokada ustawiana przed korutyną obejmuje generowanie,
wybór miejsca i zapis. Callback przejmuje jeden wynik i nie usuwa danych
innej operacji. Zmiana źródła jest sprawdzana przed otwarciem wyboru pliku
oraz przy jego wyniku; już rozpoczęty zapis może dokończyć swoją kopię.
Pozostałe działania edytora pozostają dostępne.

Dopasowanie obrazu do źródłowego pola ogranicza oba wymiary i zachowuje
wyśrodkowanie. Dla pola 200 × 200 pt obraz pionowy mieści się w 100 × 200 pt,
a poziomy w 200 × 100 pt. Wcześniej były to odpowiednio 200 × 400 i 100 × 50 pt.
Tryb swobodnej edycji zachowuje dotychczasową szerokość obrazu.

**8/8 JVM** po bazowym przebiegu z **3 niepowodzeniami**; cztery nowe metody,
dwa rzeczywiste pliki produkcyjne i dwa testowe, JUnit 0,237 s, bez ostrzeżeń.
Testy generują DOCX i sprawdzają literalne metryki XML po zastąpieniu obrazu.
W istniejącej asercji zachowano kontrolę X, poprawiając oczekiwanie centrowania.
Wynik nie obejmuje renderowania w Wordzie ani działania Androida.
Cykl UI i SAF ma niezależny przegląd statyczny.

[Raport](../audits/docx-export-session-and-image-fit-2026-12-10.md) oraz
`progress.docxExportContinuation` wiążą zakres z dokładnymi blobami i wynikami.
Pełny przepływ dokumentu, integracja do main i odbiór zmienionych ekranów
pozostają dalszą pracą. Zachowano wszystkie statusy MASTER i wcześniejsze dowody.

## Jak czytać i utrzymywać listę

- **Częściowo wykonane:** istnieje kod lub część pracy, ale cały zakres nie jest odebrany.
- **Do weryfikacji:** trzeba porównać kod lub zebrać wyniki; nie zakładać, że funkcji nie ma.
- **Zablokowane:** znany niespełniony warunek techniczny. **Wymaga urządzenia:** brak pomiarów fizycznych.
- **Zaplanowane / odłożone:** zakres zachowany do realizacji zgodnie z zależnościami i pierwszeństwem AI.
- **Ukończone:** implementacja scalona, właściwe kryteria spełnione i dowody przypięte do SHA. Po kontynuacji zamknięto MASTER-00-02 w jawnie rozliczonym zakresie wspólnej regresji; formularz #379 dostarczono później w #392, a szerszy MASTER-07-01 pozostaje częściowy.

`dependsOn` w zadaniu oznacza warunki jego odbioru, a nie zakaz wcześniejszej analizy. Relacje całych grup służą koordynacji. `reuseFromTasks` w JSON oznacza wspólny mechanizm, nie nową pozycję pracy. Szczegółowe kryteria i zależności AND/OM/AB/UI pozostają w źródłach. Przy podjęciu zadania przypisać konkretną osobę; obecnie nie ma uzgodnionych wykonawców ani terminów.


## Zadania z kryteriami odbioru

### MASTER-00 — Stabilizacja i odzyskanie prac (P0)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-00-01 — Rozliczyć aktualną kolejkę PR i wybrane pozostałości historyczne

**Stan:** Częściowo wykonane. **Warunki odbioru:** brak wcześniejszego zadania MASTER; obowiązują reguły priorytetu i źródła.

**Już istnieje / ustalono:** Audyt #386 scalono, #387 rozliczono jako skonsolidowany duplikat. #381/#383/#388 przyjęto przez #389, #390 zapisał odbiór. #392 dostarczył historie #379 i #391 oraz naprawy formularza i anulowania AI; wszystkie trzy PR są formalnie scalone. Naprawy instalatora przyjęto przez #396 do main; historie #394 i #395 zachowano. Szersza historia pozostaje częściowo rozliczona.

**Następny krok:** Zachować rejestr PR, SHA, różnicy, decyzji i dowodu; badać tylko nierozliczone różnice. Rozliczyć aktualizację planu i kolejne rzeczywiste braki, utrzymując dowody dostawy #396.

**Odbiór:** Każdy rozpatrywany PR ma porównanie z aktualnym main i rozstrzygnięcie: obecne, brak, zastąpione lub odłożone. Zamknięcie PR nie jest dowodem wdrożenia. Nie blokować naprawy P0 pełnym przeglądem całej historii.

#### MASTER-00-02 — Usunąć wspólny błąd zgodności zasobów blokujący instrumentację

**Stan:** Ukończone. **Warunki odbioru:** brak wcześniejszego zadania MASTER; obowiązują reguły priorytetu i źródła.

**Już istnieje / ustalono:** Naprawa #388 przyjęta przez #389 w 18f3c7de4be888f0391a7675eff5b02d6449efcb. Wzorzec 255 dokumentów ma przypięty SHA-256; wszystkie pola i indeks są porównywane. Pełne CI integracji i main zakończyło się sukcesem; treści produkcyjnych nie zmieniono.

**Następny krok:** Zachować pełny test zgodności zasobów przy kolejnych zmianach. Formularz #379 dostarczono później przez #392 i rozliczono odrębnie w MASTER-07-01.

**Odbiór:** Wyjaśnione wszystkie różnice i zachowane 255 historycznych dokumentów oraz kompletność indeksu. Pełne porównanie pól bez pomijania asercji. JVM, instrumentacja, build i REUSE przechodzą dla integracji oraz wynikowego main; odbiór formularza #379 ma odrębnego właściciela i dowód dostawy #392.

**Rozliczenie zakresu:** Zamknięcie wspólnej regresji w #389 nie przypisywało wyniku #379. Odrębną naprawę formularza dostarczono później w #392.

#### MASTER-00-03 — Potwierdzić sprawdzoną podstawę i pochodzenie APK

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Zbadana wersja main 131eb29fa719bcadd2bd0a3376a885081f47c83e: trzy kontrole push zakończone sukcesem, z 7/7 natywnych testów API 26 oraz pełnym GUI API 34: 322 app i 4 PAdES. Testowe debug-latest wskazuje ten sam commit; zgodność pochodzenia i SHA-256 APK potwierdzono przez API, log upload i pobrany plik checksum. Tryb podpisu: tymczasowy klucz debugowy GitHub Actions, bez stałych sekretów podpisujących. Zapisano oddzielnie dowody integracji, main i artefaktu. REUSE uruchamia się po push do main; nie potwierdzono aktualizacji/odtworzenia na fizycznym urządzeniu.

**Następny krok:** Skonfigurować istniejący stały klucz według security/android-signing/README.md, porównać certyfikat z zainstalowaną aplikacją i wykonać aktualizację/odtworzenie bez utraty danych na fizycznym urządzeniu. Zachować procedurę kopii z AUTOMATIC_ENCRYPTED_RECOVERY; nie usuwać instalacji bez potwierdzonego odtworzenia. Uzgodnić politykę wymaganych kontroli. Nie zmieniać ani nie ujawniać klucza bez uprawnionej decyzji; przed użyciem sprawdzić zgodność certyfikatu, kopię i możliwość odtworzenia.

**Odbiór:** Rejestr wskazuje dokładny commit, zakończone kontrole, artefakt i podpis. Udany test aktualizacji/odtworzenia bez utraty danych; brak kontroli nie jest sukcesem. Wyzwalacz REUSE obejmuje main, a polityka wymaganych kontroli jest jawnie ustalona.

### MASTER-01 — AI: modele i wspólny runtime (P1)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-01-01 — Podłączyć dostarczony adapter LLM do rozmowy i odebrać go na ARM64

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** PR #397 dostarczył do main 131eb29fa719bcadd2bd0a3376a885081f47c83e rzeczywisty LlamaCppProvider, własny JNI oraz przypięty llama.cpp v1.1.1 (1579b02545274244eb159d204218d8dfab37baf0). Adapter sprawdza aktualny podpisany katalog, aktywny rekord, SHA-256, ścieżkę, ABI/RAM, strumień, anulowanie, limity i zwolnienie zasobów. Trzy scenariusze rzeczywistej inferencji Qwen przeszły na hoście x86_64 w Release i Debug. Sześć kontroli PR i wszystkie trzy workflow push wynikowego main przeszły; potwierdzono oba ABI, 7/7 natywnych testów API 26 oraz pełne GUI API 34: 322 app i 4 PAdES. Testowe APK wskazuje ten sam commit. Ekran rozmowy nadal wywołuje localAssistantHelp(). Poprawka końca UTF-8 przy limicie tokenów jest zapisana w rozszerzonym kandydacie 3c257313391bde2b464704157969ea8a9ac485ba; ma lokalny odbiór JVM, bez scalenia do main. Kandydat a5918a0360cf3a87aec262e2bcac9d81e4e717b5 dodatkowo liczy limit wyłącznie dla publikowanego tekstu po rozpoznaniu STOP; celowany zestaw dostawcy przeszedł 23/23.

**Następny krok:** Dostarczyć produkcyjny katalog i dowody zaufania, profil urządzenia oraz podłączyć dostarczony adapter do rozmowy. Potwierdzić generację i anulowanie offline na fizycznym ARM64, z pomiarami RAM, opóźnienia i temperatury. Osobno odebrać poprawkę LLM_UTF8_TOKEN_BUDGET_SPLIT z progress.aiModelRepairContinuation; nie przypisywać jej historycznego odbioru #397. Uwzględnić także poprawkę LLM_STOP_OUTPUT_LIMIT_ACCOUNTING z progress.aiManualRepairContinuation przy odrębnym odbiorze kandydata.

**Odbiór:** Na ARM64 rzeczywisty model generuje strumień odpowiedzi; anulowanie kończy generację bez późniejszych zdarzeń. Zapisane wersje, urządzenie, RAM i opóźnienie. Ścieżka lokalna nie korzysta z sieci.

#### MASTER-01-02 — Uruchomić istniejące zarządzanie i instalację zweryfikowanych modeli

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Podpisy manifestów, SHA-256, instalator, wznowienie i rejestr oraz 23 regresje dostarczono przez #396, z historiami #394/#395. PR #397 dostarczył lokalną obsługę instalacji w UI: potwierdzenie usunięcia nieaktywnej wersji, ponowną kontrolę active, wspólny monitor rejestru, ochronę zarządzanej ścieżki i zachowanie innych instalacji. Publiczna lista Qwen zapisuje preferencję; usunięto niemożliwe dopasowanie identyfikatora z ukośnikiem do ID podpisanego manifestu. Pięć nowych testów UI przeszło w pełnej instrumentacji PR i wynikowego main; opublikowane testowe APK wskazuje odebrany main. Produkcyjna instalacja i aktywacja UI nadal wymagają VerifiedModelManagement z zaufanym katalogiem. Rozszerzony kandydat 3c257313391bde2b464704157969ea8a9ac485ba zachowuje P2 i #399 oraz dodaje przerywalne oczekiwanie na blokadę; 105/105 JVM dotyczy wspólnego drzewa i nie oznacza scalenia. Commit 0843cbba2bda29a934b9a6ed44bbe9ee2126e8b5 wprowadza współdzieloną przerywalną blokadę instalacji, aktywacji i usuwania tej samej wersji w jednym procesie; odtworzono trzy błędy nakładających się instalacji. Wspólny celowany odbiór: 51/51 JVM, sześć nowych regresji, bez integracji do main i bez nowego Android CI. Commit 8a2e570406503ba0319ae7b7db77a8eaa4edffda dodaje jawną dezaktywację dokładnej wersji także bez skonfigurowanego katalogu, z potwierdzeniem w istniejącym UI. Zachowuje inne modele i pliki, odblokowuje osobne usunięcie oraz unieważnia wybór LLM przy kolejnej kontroli. Odbiór: 21/21 w dwóch rozłącznych celowanych zestawach JVM, pięć nowych metod; UI przejrzane statycznie, bez kompilacji Androida i bez scalenia do main.

**Następny krok:** Dostarczyć produkcyjny podpisany katalog, aktualny dowód zaufania, profil urządzenia i runtimeReady dla instalacji/aktywacji UI; osobno odebrać aktualizację, rollback i użycie rzeczywistego LLM. Osobno odebrać integrację dwóch poprawek P2 opisanych w progress.modelInstallerResilience; nie są częścią odebranego main ani APK po #397. Aktualny rozszerzony kandydat, niezmienny dowód #399 i przerwanie oczekiwania na blokadę mają osobny zapis w progress.aiModelRepairContinuation; źródło #398 nadal wymaga uzgodnienia. Przy integracji uwzględnić blokadę cyklu życia i jej zakres z progress.modelLifecycleRepairContinuation. Uwzględnić dezaktywację z progress.modelDeactivationContinuation i jej oddzielny odbiór ekranu.

**Odbiór:** Instalacja i aktywacja przez UI działają; uszkodzony SHA, odwołany klucz i niezgodny runtime blokują aktywację. Sprawdzone wznowienie, aktualizacja, rollback i usunięcie modelu bez utraty innych instalacji.

#### MASTER-01-03 — Powiązać lokalność i zgodę z rzeczywistym wykonaniem

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-01-01`.

**Już istnieje / ustalono:** Preferencje trybu pracy i kontrakty LlmExecutionMode istnieją; nie dowodzą aktywnego routingu inferencji.

**Następny krok:** Użyć istniejącej polityki w adapterach i koordynatorze; oddzielić preferencję UI, dostępność silnika i zgodę na transfer.

**Odbiór:** Testy braku modelu, odmowy, awarii i cofnięcia zgody zachowują LOCAL_ONLY. Zdalne żądanie ma konkretny zakres i zgodę; brak cichego przełączenia do sieci.

### MASTER-02 — AI: ASR, TTS i rozmowa głosowa (P1)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-02-01 — Rozszerzyć istniejące dyktowanie o pełny kontrakt ASR

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-01-02`, `MASTER-01-03`.

**Już istnieje / ustalono:** Systemowe dyktowanie offline istnieje dla API 31+ z lokalną usługą. minSdk wynosi 26; to nie pełny ASR/VAD ani rozmowa.

**Następny krok:** Zachować adapter dyktowania, połączyć go z AsrEngine i opisać obsługę API/usług; potem wdrażać wymagany model, VAD i częściowe wyniki.

**Odbiór:** Macierz API 26/30/31+ obejmuje kontrolowaną niedostępność, brak polskiego modelu, odmowę mikrofonu i anulowanie. Dla obsługiwanej ścieżki zapisany test polskiego tekstu; brak cichego fallbacku do sieci.

#### MASTER-02-02 — Podłączyć polski silnik TTS i odtwarzanie

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-01-02`, `MASTER-01-03`.

**Już istnieje / ustalono:** Normalizacja, odmiana liczebników, planowanie, prozodia i interfejs WAV istnieją. TTS/Lektor w UI przygotowuje tylko tekst.

**Następny krok:** Podłączyć jeden silnik i porcjowane odtwarzanie z audio focus, przerwaniem i wznowieniem; zachować istniejące reguły językowe.

**Odbiór:** Urządzenie odtwarza polski tekst offline, także długi dokument z liczbami i pauzami; przerwanie zwalnia zasoby. Eksport WAV pochodzi z rzeczywistego PCM. Pozostałe głosy, benchmark i klonowanie zachowują pełne kryteria źródłowej listy.

#### MASTER-02-03 — Połączyć ASR, rozmowę i TTS w sesję głosową

**Stan:** Zaplanowane. **Warunki odbioru:** `MASTER-02-01`, `MASTER-02-02`, `MASTER-03-01`.

**Już istnieje / ustalono:** Istnieją odrębne kontrakty oraz węższa funkcja dyktowania; pełna sesja dwukierunkowa nie została potwierdzona.

**Następny krok:** Po odbiorze silników połączyć nasłuch, generację i audio; ustalić przerwania, stany oraz sterowanie dostępne z TalkBack.

**Odbiór:** Scenariusz mowa → odpowiedź → odczyt przechodzi na urządzeniu, z przerwaniem przez użytkownika, utratą audio focus, cofnięciem mikrofonu i przejściem aplikacji do tła. Raport zawiera opóźnienia i błędy.

### MASTER-03 — AI: asystent i narzędzia (P1)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-03-01 — Połączyć tekstową rozmowę, historię i koordynator narzędzi

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-01-01`, `MASTER-01-03`.

**Już istnieje / ustalono:** Historia, projekty, szyfrowany magazyn, AssistantTurnCoordinator i rejestr narzędzi istnieją; ekran nie używa ich do generowania. #392 dostarczył na main kontrolę późnego wykonania narzędzi po anulowaniu; sześć regresji ujawniło błąd przed poprawką, a pełne CI integracji zakończyło się sukcesem. Commit af76878f03e575a9f6a08eb9a12516c49188cb18 udostępnia historię i nową rozmowę w zwykłym asystencie i popupie, wyszukiwanie tytułów oraz wiadomości z fragmentem, ujawnianie starszych wpisów i walidację wybranego ID na aktualnym zapisie. Wydzielenie domeny zachowuje kod szyfrowanego magazynu. Odbiór domeny: 9/9 JVM, pięć nowych metod; UI przejrzane statycznie. Kandydat nie jest scalony do main.

**Następny krok:** Podłączyć tekstowy przepływ z LLM, zakresem kontekstu i autoryzacją; utrzymać regresje anulowania i rozwijać równolegle z głosem. Zachować dostarczony przepływ historii z progress.assistantHistoryContinuation i odebrać zmienione ekrany przy odrębnej integracji kandydata.

**Odbiór:** Pełny przepływ zachowuje historię/projekt po restarcie i respektuje zakres oraz cofnięcie zgody podczas potwierdzenia. Żadna operacja zewnętrzna nie wykonuje się bez autoryzacji; dane kliniczne są odseparowane. Anulowanie przed wykonaniem, podczas potwierdzenia lub autoryzacji oraz przed publikacją wyniku nie może prowadzić do kolejnych efektów ubocznych; operacje już zakończone nie są automatycznie cofane.

#### MASTER-03-02 — Domknąć jeden przepływ dokumentu przez asystenta

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-03-01`, `MASTER-01-02`.

**Już istnieje / ustalono:** DocumentDraftAssistantWorkflow, podgląd szkicu, OCR/PDF/DOCX i kontrola logowania istnieją jako komponenty. Commit 9011fb817453f99c726b074fc04720e3f4f100b6 naprawia anulowanie przy zmianach etapów i przed zwróceniem szkicu; 20/20 JVM. Jest częścią gałęzi napraw, bez podłączenia do UI i scalenia do main. Commit 99fd90c260b52bfc296f1e1f9bc0bfc9a51a7717 zachowuje limit pola ze szablonu podczas edycji i potwierdzania, także przy przenoszeniu danych między formularzami, oraz wymaga ścisłego obiektu JSON z propozycją. Celowany odbiór: 48/48 + 6/6 JVM; panel Compose oceniono statycznie. Commit aba5f7f984c8f5fe25640d7b7d6e6bff5e180bba chroni istniejącą kopię roboczą PDF przed zastąpieniem po ponownym naciśnięciu otwarcia edytora. Pierwsze otwarcie, ponowienie po błędzie, edycja i eksport zachowują dotychczasowy przepływ. Odbiór statyczny, bez wykonania Androida; wynik 9/9 testów historii nie dotyczy tej poprawki. Commit 29611e2c07666b8953abfec0855d7ec39c0eadf2 usuwa nieużyteczne źródła uzupełniania danych osobowych: lista i propozycja korzystają z tych samych reguł, metadane są odczytywane poza głównym wątkiem, a edycja pól przelicza kwalifikację bez ponownego odczytu katalogu. Dodano stany wczytywania, braku danych i niepowodzenia. Odbiór domeny: 10/10 JVM, cztery nowe metody; UI przejrzane statycznie, bez kompilacji Androida i bez scalenia do main. Commit 8deaee81e10c7a24e69cfd65935c7ee4c348828b wiąże generowanie DOCX, wybór miejsca i zapis w jedną operację oraz poprawia dopasowanie i wyśrodkowanie zastąpionego obrazu. Bazowe testy odtworzyły trzy niepowodzenia geometrii; po naprawie 8/8 JVM obejmuje rzeczywisty pakiet DOCX i XML. Ochrona cyklu eksportu ma niezależny przegląd statyczny; bez Androida i scalenia do main.

**Następny krok:** Połączyć wybrany dokument → analiza → szkic → podgląd → zatwierdzenie; korzystać ze wspólnego silnika dokumentów. Zachować granice anulowania z progress.aiManualRepairContinuation i odebrać je w pełnym przepływie przy integracji. Uwzględnić limity i ścisły parser z progress.documentDraftRepairContinuation. Uwzględnić ochronę kopii PDF z progress.assistantHistoryContinuation.pdfEditorRepair przy odbiorze edytora. Zachować kwalifikację źródeł i osobny zapis z progress.officialFormSourceEligibilityContinuation przy dalszym łączeniu przepływu. Przy odbiorze eksportu uwzględnić własność oczekujących bajtów i geometrię z progress.docxExportContinuation; wynik 8/8 nie obejmuje działającego SAF.

**Odbiór:** Scenariusze tekstu, skanu i wielostronicowego PDF zachowują pochodzenie i wskazują niepewne pola. Zmiana źródła, cofnięcie uprawnień i anulowanie nie zapisują wyniku. Zapis lub wysyłka wymagają osobnego potwierdzenia.

#### MASTER-03-03 — Wdrożyć brakujący przepływ AI Graphic Studio

**Stan:** Do weryfikacji. **Warunki odbioru:** `MASTER-03-01`, `MASTER-04-01`.

**Już istnieje / ustalono:** Istnieje odrębny szczegółowy plan grafiki; sam plan nie dowodzi wykonania wszystkich funkcji studia.

**Następny krok:** Rozliczyć aktualny kod względem źródłowych zadań, wybrać pierwszy brakujący przepływ logo/animacji/znaku wodnego i użyć wspólnych modeli oraz edytora.

**Odbiór:** Każda podjęta funkcja ma mapowanie do źródła, pochodzenie zasobów, podgląd, zapis/eksport i wynik regresji. Generowane materiały nie sugerują urzędowej autentyczności; pozostałych pozycji nie zamykać zbiorczo.

#### MASTER-03-04 — Domknąć most AutoPilot/Julia według AB-01–36

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-03-01`, `MASTER-01-03`.

**Już istnieje / ustalono:** Kontrakty i model lokalnej sesji istnieją; UI wskazuje brak bezpośredniego kanału. AB-01/25 są historycznie zaznaczonymi audytami.

**Następny krok:** Porównać każdy AB z kodem, podłączyć autoryzowany transport i kolejkę, zachowując istniejące stany i reguły sesji.

**Odbiór:** Testy sesji, replay, zakresu zgód, ponowień, utraty łączności, statusu i anulowania przechodzą. Brak transportu nigdy nie jest komunikowany jako sukces; źródłowe AB pozostają pojedynczą listą.

### MASTER-04 — Wspólny nowoczesny wygląd (P1)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-04-01 — Odebrać i wykorzystać minimalne wspólne komponenty UI

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** UI-01–03 i informacyjne strony #383 są na main przez #389, z zielonym CI. Nie aktywują planowanych operacji; pełny odbiór motywów/dostępności pozostaje otwarty.

**Następny krok:** Wykorzystać potrzebne karty, statusy i strony w bieżącym przepływie AI; odbierać ich motywy i dostępność na konkretnym ekranie.

**Odbiór:** Odebrane komponenty są w scalonym kodzie z aktualnym CI i obsługują jasny/ciemny motyw oraz dostępność. Nie aktywują odłożonych integracji systemowych ani nie przebudowują głównego okna.

#### MASTER-04-02 — Potwierdzić dostępność i spójność zmienianych ekranów

**Stan:** Do weryfikacji. **Warunki odbioru:** `MASTER-04-01`.

**Już istnieje / ustalono:** Zmiany motywów i ustawień są w main; brak kompletnego odbioru wszystkich ekranów i urządzeń.

**Następny krok:** Badać konkretny ekran przy każdej funkcji: TalkBack, kontrast, duża czcionka, telefon/tablet, nawigacja i zachowanie preferencji.

**Odbiór:** Dla zakresu wydania zapisane wyniki TalkBack, 200% czcionki, obrotu i obu motywów. Brak utraty preferencji i niedostępnych kontrolek; udokumentowane wyjątki nie są oznaczane jako ukończenie całości.

#### MASTER-04-03 — Prowadzić jedną kolejkę UI-01–12

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-04-01`.

**Już istnieje / ustalono:** Zachowano wszystkie 12 ID. UI-01–03 są na main przez #389; UI-04–12 pozostają otwarte w źródle. Scalenie szkieletu nie zamyka pełnej migracji wyglądu.

**Następny krok:** Aktualizować stan źródła i odbioru osobno; UI-09 towarzyszy AI, pozostałe migracje następują przy właściwych modułach.

**Odbiór:** Wszystkie 12 ID ma odniesienie do źródła, status integracji i dowód odbioru. Zaznaczenie w otwartym PR nie jest stanem main; nie powstaje druga lista tych samych zadań.

### MASTER-05 — OpenMed: fundament i lokalny MVP (P1)

Stan grupy: **Zaplanowane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-05-01 — Zweryfikować artefakty i kontrakty OpenMed równolegle z AI

**Stan:** Zaplanowane. **Warunki odbioru:** brak wcześniejszego zadania MASTER; obowiązują reguły priorytetu i źródła.

**Już istnieje / ustalono:** Scalone są dokumenty audytu/architektury. Nie potwierdzono wpiętego SDK ani działającego Centrum medycznego.

**Następny krok:** Wykonać kryteria OM-001/002/019/022/024: wersja i źródło artefaktu, licencje, kontrakty, walidacja PL oraz odseparowanie danych. Kontrakt/mock REST można przygotować bez uruchamiania serwera.

**Odbiór:** Przypięte artefakty i licencje, zgodność Gradle/ABI/ARM64 oraz testy kontraktów i izolacji. Przygotowania używają danych syntetycznych; bramka OM-024 obowiązuje przed danymi rzeczywistymi.

#### MASTER-05-02 — Przygotować Centrum medyczne na odebranych komponentach

**Stan:** Zaplanowane. **Warunki odbioru:** `MASTER-05-01`, `MASTER-04-01`.

**Już istnieje / ustalono:** 12 kafelków Centrum medycznego jest zakresem planu, nie potwierdzonym ekranem main.

**Następny krok:** Utworzyć strony statusu i nawigację dla 12 kafelków, używając minimalnych komponentów UI i wspólnych kontraktów OCR/modeli.

**Odbiór:** Każdy kafelek ma prawdziwy stan dostępności, poprawny powrót i dostępność; brak pozornie działających analiz. Odbiór minimalnego UI nie wymaga zakończenia całej migracji UI-01–12.

#### MASTER-05-03 — Uruchomić lokalny przepływ OpenMed na danych syntetycznych

**Stan:** Zaplanowane. **Warunki odbioru:** `MASTER-05-01`, `MASTER-05-02`, `MASTER-01-02`, `MASTER-01-03`.

**Już istnieje / ustalono:** Źródłowe OM-010/012 i lokalna część OM-020 są planowane. OM-011 jest klientem REST i należy do etapu serwerowego.

**Następny krok:** Zbudować jeden przepływ syntetyczny tekst → lokalna ekstrakcja/anonimizacja → podgląd encji i pochodzenia; wykorzystać wspólny rejestr modeli oraz OCR.

**Odbiór:** Raport ARM64 potwierdza lokalność, offsety/pochodzenie, anulowanie i izolację magazynu. Ukończenie części OFFLINE nie zamyka OM-020 obejmującego także tryby zdalne/hybrydowe; brak automatycznej diagnozy.

### MASTER-06 — OpenMed: serwer i specjalizacje (P2)

Stan grupy: **Odłożone**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-06-01 — Dostarczyć gateway, autoryzację i klienta REST OpenMed

**Stan:** Odłożone. **Warunki odbioru:** `MASTER-05-01`, `MASTER-05-03`.

**Już istnieje / ustalono:** Gateway, ACL, 18 rejestrów i adaptery są opisane w planie. Pełny OM-011 wymaga OM-003/004.

**Następny krok:** Po lokalnym odbiorze wdrożyć gateway i autoryzację, następnie Tables/Files z izolowanym magazynem, klienta Android REST oraz tryby zdalne i ExApp/MCP według zależności; współdzielić wcześniejsze mechanizmy transportu.

**Odbiór:** OM-003/004 → OM-007/008 (Tables/Files i izolowany magazyn) → OM-011: testy mock oraz rzeczywistego testowego gateway, osobne poświadczenia, ACL, błędy, anulowanie i status. Następnie tryby NEXTCLOUD/CHATGPT/HYBRID OM-020 oraz MCP/ExApp zgodnie z zależnościami. Odbiór offline nie zamyka całego OM-020; dane rzeczywiste wymagają spełnienia bramek źródłowych.

#### MASTER-06-02 — Rozwijać specjalizacje OpenMed według źródłowych OM

**Stan:** Odłożone. **Warunki odbioru:** `MASTER-06-01`.

**Już istnieje / ustalono:** Zakres specjalizacji, FHIR/OMOP, MMM i Book Parser X jest dokumentacyjny.

**Następny krok:** Wybierać po jednym przepływie specjalistycznym i rozliczać własne dane, kontrakty, licencje oraz kryteria walidacji.

**Odbiór:** Każdy realizowany OM ma test przepływu, źródło wiedzy/danych i odbiór właściwego specjalisty. Gotowość jednego modułu nie zamyka pozostałych ani nie daje automatycznej zgody na użycie kliniczne.

#### MASTER-06-03 — Odebrać techniczne wydanie OpenMed i rollback

**Stan:** Odłożone. **Warunki odbioru:** `MASTER-06-01`.

**Już istnieje / ustalono:** Nie potwierdzono działającego wydania OpenMed ani pomiarów jego runtime.

**Następny krok:** Dla wybranego zakresu wykonać ARM64/x86, regresję danych i trybów, walidację specjalistyczną, migrację i odtworzenie.

**Odbiór:** Zapisane SHA, wersje modeli, urządzenia, wyniki, ograniczenia zastosowań i skuteczny rollback. Odbiór obejmuje tylko specjalizacje wybrane do wydania z MASTER-06-02; pozostałe nie blokują wydania i pozostają niewłączone. Niespełniona bramka konkretnej funkcji wyłącza ją z zakresu wydania.

### MASTER-07 — Dokumenty, rachunki, podpisy i OWD (P2)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-07-01 — Uzgodnić katalog i widoczność istniejących dokumentów

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Katalog i rozdzielone JSON istnieją. #381 dostarczył przez #389 cztery domyślne kafelki, z zachowaniem wcześniej zapisanych preferencji. #392 dostarczył pełny formularz #379/#391: 27 pól, siedem paragrafów, oba podpisy, notę, podgląd/PDF, puste wartości i wielostronicowy opis. Wszystkie trzy PR są formalnie scalone; odbiór techniczny nie jest oceną prawną.

**Następny krok:** Utrzymać regresje pełnego wzoru i rozliczać pozostałe dokumenty oraz widoczność katalogu według kryteriów; nie odtwarzać odebranej naprawy #392. Odbiór treści prawnej/kościelnej pozostaje odrębny.

**Odbiór:** Brak utraconych ID/pól, domyślność testowana osobno od preferencji istniejącej instalacji, renderowanie i eksport wzorów sprawdzone. Odbiór treści prawnej/kościelnej jest odrębny od CI i nie wynika z samego scalenia.

#### MASTER-07-02 — Domknąć istniejące PDF/OCR/DOCX i PAdES

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-03-02`.

**Już istnieje / ustalono:** Silnik dokumentów, adapter OCR, rachunki oraz moduły DSS/PAdES istnieją. PAdES Android jest oznaczony jako eksperymentalna integracja.

**Następny krok:** Weryfikować brakujące przepływy importu, edycji, podpisu, eksportu i druku; przeprowadzić rzeczywisty test PAdES na Androidzie zamiast ponownie budować wspólne moduły.

**Odbiór:** Syntetyczne wielostronicowe PDF/DOCX przechodzą import/edycję/eksport bez utraty pól. Urządzenie wykonuje prepare/sign/complete i walidację ważnych/błędnych próbek PAdES, z jawnym stanem brakujących dowodów zaufania.

#### MASTER-07-03 — Zweryfikować brakujący zakres OWD i wielokanałowego QR

**Stan:** Do weryfikacji. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** OWD, schematy, transport, QR i weryfikatory mają kod; zakres 1x2/2x2/FEC wymaga porównania z implementacją.

**Następny krok:** Rozliczyć bieżący transport i dekoder, następnie realizować tylko brakujące warianty i integralność.

**Odbiór:** Testy syntetyczne obejmują utracone/powtórzone/przestawione ramki, przerwanie transferu, integralność i rozdzielenie kontaktów od OWD. Każdy deklarowany wariant ma dowód na urządzeniu.

### MASTER-08 — Animacje 3D, gesty i czujniki (P2)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-08-01 — Rozliczyć odzyskane 24 zadania ruchu i oddzielną kolejkę VIS

**Stan:** Częściowo wykonane. **Warunki odbioru:** brak wcześniejszego zadania MASTER; obowiązują reguły priorytetu i źródła.

**Już istnieje / ustalono:** Odnaleziono 24 pozycje w scalonym #288 oraz odrębne 25 VIS z #285. Zachowano oryginalne numery i historyczne statusy.

**Następny krok:** Porównać odzyskane pozycje z bieżącym kodem/testami; odnotować odpowiedniki odzyskane z #285 i pozostałe pomiary.

**Odbiór:** Każda z 24 pozycji ma stan na aktualnym main i wskazany dowód lub brak dowodu. Osobne 25 VIS nie zwiększa liczby zadań #288 i nie powoduje odtwarzania już odzyskanych zmian.

#### MASTER-08-02 — Uzupełnić potwierdzone braki gestów i lokalnego podglądu

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-08-01`, `MASTER-04-01`.

**Już istnieje / ustalono:** Istnieją mechanizmy ruchu, ograniczenia animacji i testy; scalenie #288 nie dowodzi wszystkich pomiarów urządzeń.

**Następny krok:** Realizować tylko różnice wskazane przez MASTER-08-01; zachować cykl życia, osie, czujniki, ograniczenie ruchu i preferencje.

**Odbiór:** Regresje odtworzone przed zmianą i zweryfikowane po zmianie; tryb bez czujnika, tło/powrót i wyłączone animacje działają. Oznaczenie lokalnego podglądu pozostaje czytelne.

#### MASTER-08-03 — Zebrać brakujące pomiary i odbiór na urządzeniu

**Stan:** Wymaga urządzenia. **Warunki odbioru:** `MASTER-08-02`.

**Już istnieje / ustalono:** Procedura pomiarów istnieje i jawnie wskazuje brak wyników fizycznego sprzętu.

**Następny krok:** Wykonać scenariusze obrotu, czujnika, długiej sesji, CPU/GPU, TalkBack, dużej czcionki i rozmiaru okna na autoryzowanym urządzeniu testowym.

**Odbiór:** Raport zawiera SHA, urządzenie i surowe wyniki zgodnie z procedurą. Brak czujnika/narzędzia oznacza brak pomiaru, nie wynik zero; test JVM/emulatora nie zastępuje pomiarów fizycznych.

### MASTER-09 — Nextcloud, poczta i kopie (P2)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-09-01 — Domknąć częściowo wdrożone usługi Nextcloud

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Istnieje klient ustawień, listowanie WebDAV/CalDAV, część Notes/Tables i odrębne mechanizmy CardDAV. Dokumentacja wskazuje konkretne luki.

**Następny krok:** Na testowej instancji odebrać bezpieczne ścieżki plików, strumieniowanie, ETag/konflikty, REPORT i uprawnienia dla wybranego modułu.

**Odbiór:** Każda włączana usługa ma test poprawnej operacji, konfliktu, cofnięcia hasła aplikacji, nieprawidłowego TLS i zbyt dużej odpowiedzi. Nie deklarować natywnej synchronizacji sejfu ani pełnego kalendarza na podstawie listowania.

#### MASTER-09-02 — Odebrać istniejącą pocztę i podłączyć monitor powiadomień urzędowych

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** IMAP/POP3/SMTP, szkice, DW/UDW, kontakty/vCard/CardDAV i synchronizacja w tle są zaimplementowane. OfficialMailNotificationScreen nadal wskazuje niepodłączony monitor.

**Następny krok:** Przeprowadzić interoperacyjność na koncie testowym; uzupełnić monitor kandydatów i brakujące przypadki powiadomień/kontaktów bez przepisywania klienta.

**Odbiór:** Odbiór/wysyłka po potwierdzeniu, odpowiedz wszystkim, załączniki, UIDVALIDITY, tryb offline, konflikty kontaktów i praca w tle mają wyniki testów. Monitor ma realne źródło i deduplikację; e-mail nie jest oznaczany jako dowód urzędowego doręczenia.

#### MASTER-09-03 — Domknąć zakres kopii i rzeczywiste odtworzenie

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Szyfrowane generacje, SAF, preflight i dziennik odtwarzania istnieją. Dokumentacja wskazuje niepełną inwentaryzację magazynów i brak testu reinstalacji.

**Następny krok:** Spisać pokrycie danych i załączników, sprawdzić spójność zapisu oraz odtworzenie po reinstalacji. Ujednolicić opis polityki PIN/sekretu z istniejącym kodem i decyzjami użytkownika.

**Odbiór:** Macierz magazynów ma pokrycie/wyłączenia i testy. Poprawnie rozpoznawane błędny sekret, uszkodzona najnowsza kopia i przerwanie; reinstalacja odtwarza zadeklarowany zakres. Opis siły ochrony i wyłączeń nie przeczy rzeczywistemu trybowi PIN.

### MASTER-10 — Android: pozostałe integracje systemowe (P3)

Stan grupy: **Odłożone**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-10-01 — Rozszerzyć integrację plików Androida po odbiorze AI

**Stan:** Odłożone. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Podstawowe mechanizmy dokumentów już istnieją; źródłowe AND-01–06 opisują ich dalszą ekspozycję w systemie.

**Następny krok:** Po bramce AI realizować źródłowe rozszerzenia udostępniania, przyjmowania plików, SAF/DocumentProvider i druku, korzystając z wcześniejszych modułów.

**Odbiór:** Każda capability ma tylko jeden owner i zachowane cztery podzadania. Testy URI/uprawnień, MIME, wielkości, anulowania i wywołania z innej aplikacji przechodzą; istniejących mechanizmów nie implementuje się drugi raz.

#### MASTER-10-02 — Rozszerzyć pozostałe możliwości systemowe Androida

**Stan:** Odłożone. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Część kontaktów, bezpieczeństwa i zadań w tle jest już używana przez aplikację; całe AND-07–16 nie są przez to zamknięte.

**Następny krok:** Po AI rozliczyć każdą capability wobec kodu, następnie uruchamiać skróty, widżety, kafelki systemowe, autofill, BLE/NFC i pozostałe rozszerzenia zgodnie ze źródłem.

**Odbiór:** Odbiór każdej włączanej integracji obejmuje wersje Androida, odmowę/cofnięcie uprawnień, cykl życia i brak funkcji na urządzeniu. Brak uprawnienia nie powoduje awarii ani pozornego sukcesu.

#### MASTER-10-03 — Dodać ekspozycję zewnętrzną i IPC bez dublowania transportów

**Stan:** Odłożone. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** AND-18–20 obejmują rozszerzenia systemowe; autopilot ma już osobnego właściciela MASTER-03-04, a Nextcloud mechanizmy w MASTER-09.

**Następny krok:** Po AI wdrażać wyłącznie brakujące adaptery zewnętrzne, IPC/AIDL i automatyzację z ponownym użyciem istniejących domen.

**Odbiór:** Źródłowe zależności AND zachowane; testy wywołującego, zakresu uprawnień, odmowy, replay i anulowania przechodzą. reuseFromTasks nie staje się zależnością ukończenia całego wcześniejszego modułu.

### MASTER-11 — Wydanie i optymalizacja (P0)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-11-01 — Stosować bramkę jakości przy każdym wybranym wydaniu

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Wspólną regresję instrumentacji usunięto w #389, a formularz i anulowanie AI dostarczono przez #392. Poprzednia w pełni zweryfikowana baza aplikacji to 13c98bfe2b5216a865142add27126b8f74cf3065. PR #397 przeszedł sześć kontroli, w tym 7/7 natywnych testów API 26 oraz pełne GUI API 34: 322 testy app i 4 PAdES. Nowy job API 26 jest zależnością GUI i publikacji APK. Wynikowy main 131eb29fa719bcadd2bd0a3376a885081f47c83e przeszedł wszystkie trzy workflow push, z 7/7 testów API 26 i pełnym GUI 322 app + 4 PAdES; debug-latest wskazuje ten sam commit. Brak wymuszonej ochrony main oraz pełny odbiór dostępności, wydajności, bezpieczeństwa i fizycznych urządzeń pozostają ograniczeniami.

**Następny krok:** Dla wybranego wydania zebrać dostępność, wydajność, bezpieczeństwo, SBOM, migrację i rollback. Uzgodnić ochronę main z wymaganymi kontrolami odpowiednimi do zmienianych ścieżek (w tym dokumentacyjnych); do czasu konfiguracji ręcznie weryfikować dokładną głowę i nie uznawać nieobecnej kontroli za sukces. Trzy wyspecjalizowane workflow przeglądarki, mostu i ruchu podglądu mają wyłącznie trigger pull_request.

**Odbiór:** Bramka ma konkretny zakres i SHA; brak wyników oznacza stan otwarty. Wydanie AI nie wymaga wszystkich przyszłych specjalizacji OpenMed ani 93 integracji Androida, lecz wymaga odbioru faktycznie włączonych funkcji.

#### MASTER-11-02 — Wydać APK odpowiadające odebranemu zakresowi

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-03`, `MASTER-11-01`.

**Już istnieje / ustalono:** Testowe debug-latest wskazuje 131eb29fa719bcadd2bd0a3376a885081f47c83e; potwierdzono zasób APK 857442429 (417767692 bajtów), zgodność SHA-256 z API, logiem upload i pobranym plikiem checksum oraz pochodzenie z udanego GUI main. Tryb podpisu: tymczasowy klucz debugowy GitHub Actions, bez stałych sekretów podpisujących. Nie potwierdzono aktualizacji istniejącej instalacji bez utraty danych. Status publikacji i wynik main są zapisane oddzielnie; dalsze poprawki instalatora na osobnej gałęzi nie są częścią tego APK.

**Następny krok:** Sprawdzić podpis i aktualizację/odtworzenie na docelowym urządzeniu, zebrać pozostałe dowody wybranego wydania oraz instrukcję instalacji i powrotu do wcześniejszej wersji.

**Odbiór:** Wydanie wskazuje commit, sumę kontrolną, rodzaj podpisu, urządzenia i znane ograniczenia. Instrukcja aktualizacji zachowuje dane; tag i artefakt są spójne. Publikacja następuje dopiero po odrębnej decyzji wykonawczej.

## Zachowane identyfikatory i odpowiedzialność

| Zbiór | Liczba | Zasada |
|---|---:|---|
| MASTER | 12 grup / 36 zadań | Wszystkie istniejące ID zachowane; każdy ma własny stan, krok i kryterium. |
| Android | 20 AND / 93 funkcje / 372 podzadania | Dokładne ID i kolejność podzadań zachowane. 372 to dzieci 93 funkcji, nie dodatkowy niezależny zakres. |
| OpenMed | 26 OM | Jeden ID na zadanie; OM-011 przypisany do serwera MASTER-06. |
| Most AutoPilot | 36 AB | Historyczne zaznaczenia AB-01/25 nie potwierdzają działającego transportu. |
| UI | 12 UI | UI-01–03 na main przez #389; pełny odbiór UI i UI-04–12 pozostają otwarte. |
| Ruch podglądu #288 | 24 pozycje | Odtworzono źródło; oryginalne numery 1.–4. zapisano również jako 01–04 z jawną normalizacją. |
| Wizualne #285 | 25 VIS | Odrębny zbiór; `adaptation.target=24` nie jest liczbą zadań. |
| Blueprint AI | 26 ID | Jawne mapowania i priorytety w JSON; QA-01/02 obowiązują w każdym właściwym etapie. |
| Odłożony audyt V2 | 18 G + 2 wyłączone | G-03–G-20 pozostają odłożone, G-01/02 wyłączone; bez niejawnego wznowienia. |

W Androidzie zachowano właścicieli: 90 rozszerzeń w `MASTER-10`, ASR/TTS w `MASTER-02`, AutoPilot w `MASTER-03`. Wszystkie 93 wpisy otrzymały konkretne `ownerTask` i relacje ponownego użycia. Przykładowo rozszerzenie systemowego podpisywania PDF używa `MASTER-07-02`, a rozszerzenie Nextcloud używa `MASTER-09`; nie powstaje drugi silnik PDF ani drugi klient.

**OpenMed:** OM-011 jest klientem REST wymagającym gateway i autoryzacji OM-003/004. Kontrakt/mock może powstać wcześniej, pełny odbiór należy do `MASTER-06-01`. OM-020 zachowuje jeden ID i osobne bramki OFFLINE oraz NEXTCLOUD/CHATGPT/HYBRID; ukończenie offline nie zamyka wszystkich trybów.

**Animacje:** [#288](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/288) jest scalony, ale pomiary fizyczne wymagają dowodów. Oddzielny [rejestr rozliczenia #285](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285#issuecomment-7521936231) wskazuje odzyskane zmiany. Dokładne pozycje i historyczne statusy są w JSON; nie odtwarzać całych starych gałęzi.

**Platforma AI:** zachowano 26 źródłowych ID PLAT/TTS/READ/ASR/VOICE/AI/ICF/WHODAS/GRAPH/QA. Priorytety źródłowe pozostają wiążące; zwłaszcza GRAPH-02–04 mają P3. ICF/WHODAS są zakresem dokumentów MASTER-07 skoordynowanym z OpenMed, a nie automatycznie nową implementacją kliniczną. QA-01/02 obowiązują w każdym właściwym etapie; odpowiedzialność MASTER-11 nie odracza ich do końca.

**V2:** [odłożony plan](../PLAN_WDROZENIA_AUDYTU_V2.md) zachowuje 18 pozycji G-03–G-20 oraz wyłączenia G-01/G-02. Ten audyt nie wznawia V2. Przy porównywaniu istniejących kopii i ochrony danych uwzględnić checkpointy z 5 grudnia, aby nie odtwarzać wykonanych części.

## Bramka wydania

`MASTER-11` obowiązuje dla konkretnego zakresu: stabilizacja, tekstowe AI, lokalny OpenMed lub późniejszy moduł. Nie wymaga ukończenia wszystkich przyszłych specjalizacji i integracji przed każdym pośrednim wydaniem. Każde wydanie wymaga własnego SHA, kontroli, dowodów urządzeń adekwatnych do deklaracji, zgodnego artefaktu i sprawdzonej aktualizacji/odtworzenia. Plan nie uruchamia automatycznego scalenia, harmonogramu ani publikacji.

## Źródła

- [obywatel-android/app/src/main/assets/content/android_integration_backlog.json](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/18f3c7de4be888f0391a7675eff5b02d6449efcb/obywatel-android/app/src/main/assets/content/android_integration_backlog.json) — na main przez #389; zachowane planistyczne statusy.
- [docs/openmed/ANDROID_AI_CONVERGENCE_MATRIX.json](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/openmed/ANDROID_AI_CONVERGENCE_MATRIX.json) — na bazie main.
- [docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md) — na bazie main.
- [docs/architecture/ai-platform-implementation-blueprint.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/ai-platform-implementation-blueprint.md) — na bazie main.
- [docs/roadmaps/local-preview-motion-validation.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/roadmaps/local-preview-motion-validation.md) — na bazie main.
- [docs/roadmaps/document-processing-engine-test-plan.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/roadmaps/document-processing-engine-test-plan.md) — na bazie main.
- [docs/architecture/mail-imap-client.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/mail-imap-client.md) — na bazie main.
- [docs/architecture/nextcloud-integration.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/nextcloud-integration.md) — na bazie main.
- [docs/AUTOMATIC_ENCRYPTED_RECOVERY.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/AUTOMATIC_ENCRYPTED_RECOVERY.md) — na bazie main.
- [docs/roadmaps/android-system-integration.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/18f3c7de4be888f0391a7675eff5b02d6449efcb/docs/roadmaps/android-system-integration.md) — na main przez #389; zachowane planistyczne statusy.
- [docs/openmed/ROADMAP.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/18f3c7de4be888f0391a7675eff5b02d6449efcb/docs/openmed/ROADMAP.md) — na bazie main.
- [docs/tasks/polski-silnik-tts-offline-android.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/tasks/polski-silnik-tts-offline-android.md) — na bazie main.
- [docs/tasks/ai-graphic-studio-logo-animation-watermarks.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/tasks/ai-graphic-studio-logo-animation-watermarks.md) — na bazie main.

- [docs/PLAN_WDROZENIA_AUDYTU_V2.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/PLAN_WDROZENIA_AUDYTU_V2.md) — na bazie main; wykonanie V2 odłożone.

Dowody CI, ustalenia kodu i granice audytu opisuje [raport](../audits/work-plan-audit-2026-12-09.md). Liczby i mapowania są zapisem zweryfikowanego zakresu, nie procentem ukończenia aplikacji.
