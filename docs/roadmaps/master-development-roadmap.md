<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# mObywatelska 2.0 — uporządkowana lista prac

**Audyt: 9 grudnia 2026; ponowny odczyt kolejki: 20:38 Europe/Warsaw. Głowa repozytorium:** `73b2bc936ee8c32da60203758a0543ad9869d93b` (#390, dokumentacja). **Ostatnia w pełni zweryfikowana baza aplikacji:** `18f3c7de4be888f0391a7675eff5b02d6449efcb`. Pierwotne dowody pozostają w raporcie.

[Pełny raport audytu](../audits/work-plan-audit-2026-12-09.md) · [Lista i mapowania JSON](master-development-roadmap.json)

## Najbliższa kolejka

**35 otwartych MASTER, 1 ukończone.** Priorytet P0 działa stale; odbiór wydania jest warunkowy i nie wstrzymuje niezależnego AI. P1 formularza i anulowania AI mają jeden kandydat #392, ale osobne kryteria. Kolejka obejmuje wszystkie nieukończone zadania, także odłożone.

| Kolejność | Priorytet | Zadania | Wynik do odebrania |
|---|---|---|---|
| 1 | P0 | `MASTER-00-01`, `MASTER-00-03`, `MASTER-11-01`, `MASTER-11-02` | Rozliczyć aktywną kolejkę PR; utrzymać bramkę jakości stale, potwierdzić podpis i bezstratne odtworzenie na urządzeniu, a wydanie dopuścić dopiero po spełnieniu zależności. Nie wstrzymywać niezależnego rozwoju AI. |
| 2 | P1 | `MASTER-07-01` | Odebrać jeden pakiet #392 (formularz #379/#391 oraz anulowanie AI); po kompletnym CI, przeglądzie i potwierdzeniu scalenia rozliczyć oba ustalenia oddzielnie. P1 dotyczy konkretnego braku, nie całego katalogu P2. |
| 3 | P1 | `MASTER-01-01`, `MASTER-01-02`; równolegle `MASTER-04-01`, `MASTER-05-01` | Rzeczywisty LLM i podłączone bezpieczne zarządzanie modelami. |
| 4 | P1 | `MASTER-01-03`, `MASTER-03-01`, `MASTER-03-02`, `MASTER-04-02`, `MASTER-04-03` | Tekstowa rozmowa i jeden pełny przepływ dokumentu; dostępność i wspólną kolejkę UI odbierać przy zmienianych ekranach, bez czekania na całą ścieżkę głosową. |
| 5 | P1 | `MASTER-02-01`, `MASTER-02-02`, `MASTER-02-03`, `MASTER-03-04`, `MASTER-03-03` | Rzeczywiste audio, rozmowa, most oraz zweryfikowane braki studia; odrębne dowody odbioru. |
| 6 | P1 | `MASTER-05-02`, `MASTER-05-03` | Lokalny przepływ OpenMed na danych syntetycznych, z minimalnym odebranym UI. |
| 7 | P2 | `MASTER-07-02`, `MASTER-07-03`, `MASTER-08-01`, `MASTER-08-02`, `MASTER-08-03`, `MASTER-09-01`, `MASTER-09-02`, `MASTER-09-03` | Domknąć istniejące moduły dokumentów, OWD/QR, ruchu, Nextcloud, poczty i kopii. Niezbędny test odtworzenia dla P0 realizować wcześniej bez zamykania całego MASTER-09-03. |
| 8 | P2 | `MASTER-06-01`, `MASTER-06-02`, `MASTER-06-03` | Odłożony serwer i specjalizacje OpenMed po odbiorze lokalnego zakresu i właściwych bramkach. |
| 9 | P3 | `MASTER-10-01`, `MASTER-10-02`, `MASTER-10-03` | Odłożone rozszerzenia Androida po bramce AI albo jawnej decyzji właściciela. |

P0 wymaga ręcznego sprawdzania aktualnych kontroli, dopóki main nie ma wymuszonych bramek. MASTER-09-03 może dostarczyć potrzebny dowód odtworzenia wcześniej, bez automatycznego zamykania całego zakresu P2. Zachować pierwszeństwo AI, zależności odbioru i limit jednej nowej ścieżki funkcjonalnej.

## Potwierdzony stan repozytorium

| Element | Stan po kontynuacji |
|---|---|
| Lista prac | #386 scalony; #387 zamknięty jako skonsolidowany duplikat. Zachowano 12 grup / 36 MASTER. |
| Integracja | #389 scala przejrzane #381, #383 i #388; main `18f3c7de4be888f0391a7675eff5b02d6449efcb`. |
| Wspólna regresja | MASTER-00-02 ukończony: osobny zamrożony wzorzec 255 dokumentów; pełne porównanie pól i indeksu, bez zmiany treści produkcyjnych. |
| CI | JVM, instrumentacja Androida, build i REUSE zakończone sukcesem dla integracji oraz wynikowego main. Dokładne SHA i odsyłacze poniżej oraz w JSON. |
| APK | debug-latest wskazuje `18f3c7de4be888f0391a7675eff5b02d6449efcb`; tryb podpisu: tymczasowy klucz debugowy GitHub Actions. Aktualizacja istniejącej instalacji wymaga osobnego odbioru. |
| #379/#391/#392 | Wszystkie formalnie otwarte; #392 jest kandydatem obejmującym oba wcześniejsze PR i poprawkę anulowania AI. Końcowe CI pozostaje w toku. |
| Ochrona main | Brak wymuszonych kontroli i rulesetów; P0 w MASTER-00-03/MASTER-11-01. |
| Android | 93 możliwości / 372 podzadania nadal planning_only. Na main są informacyjne strony i plan, nie 93 aktywne integracje. |
| OpenMed | Audyt i plan są scalone; nie potwierdzono działającego SDK ani Centrum medycznego. |

### Rozstrzygnięcia PR i dowody CI

| PR | Formalny stan | Dostawa / dalszy krok |
|---|---|---|
| [#386](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/386) | scalony | Audyt i uporządkowana lista na main. |
| [#387](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/387) | zamknięty bez scalenia | Wybrane uzupełnienia w #386; bez utrzymywania drugiej konkurencyjnej listy. |
| [#388](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/388) | scalony | Pełna naprawa wspólnej migracji, dostarczona przez #389. |
| [#381](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/381) | scalony | Domyślne Rachunki, dostarczone przez #389; zapisane preferencje zachowane. |
| [#383](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/383) | scalony | Planistyczny szkielet Androida, dostarczony przez #389. |
| [#389](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/389) | scalony | Zielone CI integracji oraz main; historia źródłowych PR zachowana. |
| [#379](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/379) | otwarty | Źródło formularza; kandydat przyjęcia #392. |
| [#390](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/390) | scalony | Dokumentacyjny zapis odbioru #389; REUSE na aktualnym main success. |
| [#391](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/391) | otwarty | Zawarty w #392; GUI failure, build i REUSE success. |
| [#392](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/392) | otwarty | Jeden kandydat integracji formularza i anulowania AI; REUSE success, build i GUI in progress. |

| Weryfikacja | Testowany commit | Wyniki |
|---|---|---|
| Integracja #389 | `4ebfa43edc453b4dd5236622c61fb5ceaffd1514` | [reuse-compliance-check](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48375343426/job/148558424204) — success; [assemble-debug](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48375343473/job/148558423764) — success; [Android tests and debug APK](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48375343333/job/148558423648) — success |
| Push do main | `18f3c7de4be888f0391a7675eff5b02d6449efcb` | [reuse-compliance-check](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48378332464/job/148569116668) — success; [assemble-debug](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48378332268/job/148569115644) — success; [Android tests and debug APK](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48378332399/job/148569115123) — success |

Historyczne czerwone przebiegi #379/#381/#383 zachowano w JSON i pierwotnym raporcie. Zielony wynik #389 dotyczy jego zintegrowanej głowy, nie starego kodu #379. Stan scalenia, wynik testów, aktywacja funkcji i publikacja APK pozostają oddzielnymi informacjami.

### P1: pełny wzór porozumienia i anulowanie narzędzi AI

[Szczegółowy przegląd techniczny](../audits/civic-agreement-rendering-review-2026-12-09.md) pozostaje opisem błędu źródłowego #379. Kandydat [#392](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/392) zawiera historie #379 (0 commitów za / 21 przed) i #391 (0 za / 2 przed), według porównania GitHub. Nie są to trzy niezależne zadania; formalne statusy pozostają otwarte.

| Ustalenie | Właściciel | Odbiór |
|---|---|---|
| PR379_TEMPLATE_MARKDOWN | MASTER-07-01 | 27 pól, § 1–7, nota, podpisy, puste pola, wielostronicowy PDF, podgląd. |
| AI_CANCEL_LATE_TOOL_EXECUTION | MASTER-03-01 | Sześć regresji, brak późniejszego wykonania po anulowaniu, utrzymane autoryzacja, zakres i limity; nie oznacza podłączenia LLM ani wycofania już zakończonej operacji. |

Głowa #392: `de5e88847892b8d4e847a870881a659174e06edf`. Migawka workflow: [REUSE](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388245829) — success; [build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388246054) i [GUI](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48388245560) — w toku. Własna głowa #391 miała [GUI failure](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48384046148). Opis #392 wskazuje sześć nieudanych regresji na wcześniejszym kodzie ([przebieg](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48385879364/job/148596100302)); nie jest to dowód sukcesu poprawki.

Przed scaleniem sprawdzić końcowy diff, aktualną bazę i komplet wymaganych kontroli. Po przyjęciu oddzielnie rozliczyć ustalenia i status wcześniejszych PR, dowody main oraz APK. Brak oceny prawnej treści formularza. 

## Jak czytać i utrzymywać listę

- **Częściowo wykonane:** istnieje kod lub część pracy, ale cały zakres nie jest odebrany.
- **Do weryfikacji:** trzeba porównać kod lub zebrać wyniki; nie zakładać, że funkcji nie ma.
- **Zablokowane:** znany niespełniony warunek techniczny. **Wymaga urządzenia:** brak pomiarów fizycznych.
- **Zaplanowane / odłożone:** zakres zachowany do realizacji zgodnie z zależnościami i pierwszeństwem AI.
- **Ukończone:** implementacja scalona, właściwe kryteria spełnione i dowody przypięte do SHA. Po kontynuacji zamknięto MASTER-00-02 w jawnie rozliczonym zakresie wspólnej regresji; nieukończony formularz #379 ma osobny P1 w MASTER-07-01.

`dependsOn` w zadaniu oznacza warunki jego odbioru, a nie zakaz wcześniejszej analizy. Relacje całych grup służą koordynacji. `reuseFromTasks` w JSON oznacza wspólny mechanizm, nie nową pozycję pracy. Szczegółowe kryteria i zależności AND/OM/AB/UI pozostają w źródłach. Przy podjęciu zadania przypisać konkretną osobę; obecnie nie ma uzgodnionych wykonawców ani terminów.


## Zadania z kryteriami odbioru

### MASTER-00 — Stabilizacja i odzyskanie prac (P0)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-00-01 — Rozliczyć aktualną kolejkę PR i wybrane pozostałości historyczne

**Stan:** Częściowo wykonane. **Warunki odbioru:** brak wcześniejszego zadania MASTER; obowiązują reguły priorytetu i źródła.

**Już istnieje / ustalono:** Audyt #386 scalono, #387 rozliczono jako skonsolidowany duplikat. Przejrzano #379/#381/#383; #381/#383/#388 przyjęto przez #389. #379 ma niezależny P1; szersza historia pozostaje częściowo rozliczona. #390 scalono jako aktualizację dokumentacji. #392 zawiera historie #379 i #391; porównania wskazują odpowiednio 0 commitów za / 21 przed oraz 0 za / 2 przed. Trzy PR nadal formalnie otwarte.

**Następny krok:** Rozliczać #392 jako jeden kandydat integracji; #379/#391 pozostawić do formalnego rozliczenia po potwierdzonym przyjęciu i zgodności historii. Zachować rejestr: PR, SHA, różnica, decyzja i dowód; badać tylko nierozliczone różnice.

**Odbiór:** Każdy rozpatrywany PR ma porównanie z aktualnym main i rozstrzygnięcie: obecne, brak, zastąpione lub odłożone. Zamknięcie PR nie jest dowodem wdrożenia. Nie blokować naprawy P0 pełnym przeglądem całej historii.

#### MASTER-00-02 — Usunąć wspólny błąd zgodności zasobów blokujący instrumentację

**Stan:** Ukończone. **Warunki odbioru:** brak wcześniejszego zadania MASTER; obowiązują reguły priorytetu i źródła.

**Już istnieje / ustalono:** Naprawa #388 przyjęta przez #389 w 18f3c7de4be888f0391a7675eff5b02d6449efcb. Wzorzec 255 dokumentów ma przypięty SHA-256; wszystkie pola i indeks są porównywane. Pełne CI integracji i main zakończyło się sukcesem; treści produkcyjnych nie zmieniono.

**Następny krok:** Zachować test przy kolejnych zmianach. Formularz #379 zweryfikować w kandydacie #392 w MASTER-07-01; nie blokuje on już wspólnej bramki dla AI.

**Odbiór:** Wyjaśnione wszystkie różnice i zachowane 255 historycznych dokumentów oraz kompletność indeksu. Pełne porównanie pól bez pomijania asercji. JVM, instrumentacja, build i REUSE przechodzą dla integracji oraz wynikowego main; pozostały PR #379 ma jawny niezależny bloker i właściciela.

**Rozliczenie zakresu:** Zamknięto wspólną regresję i odbiór przyjętej integracji. Nie uznano #379 za ukończony ani nie przypisano mu wyniku CI #389.

#### MASTER-00-03 — Potwierdzić sprawdzoną podstawę i pochodzenie APK

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Pełne CI main 18f3c7de4be888f0391a7675eff5b02d6449efcb zakończone sukcesem; tag debug-latest i APK wskazują ten commit. Zapisano hash i tryb podpisu: tymczasowy klucz debugowy GitHub Actions. REUSE uruchamia się po push do main. Na aktualnym main 73b2bc936ee8c32da60203758a0543ad9869d93b (#390, wyłącznie dokumentacja) zakończył się REUSE; nie uruchamiano Android CI na tej głowie. debug-latest nadal dotyczy 18f3c7d.

**Następny krok:** Skonfigurować istniejący stały klucz według security/android-signing/README.md, porównać certyfikat z zainstalowaną aplikacją i wykonać aktualizację/odtworzenie bez utraty danych na fizycznym urządzeniu. Zachować procedurę kopii z AUTOMATIC_ENCRYPTED_RECOVERY; nie usuwać instalacji bez potwierdzonego odtworzenia. Uzgodnić politykę wymaganych kontroli. Nie zmieniać ani nie ujawniać klucza bez uprawnionej decyzji; przed użyciem sprawdzić zgodność certyfikatu, kopię i możliwość odtworzenia.

**Odbiór:** Rejestr wskazuje dokładny commit, zakończone kontrole, artefakt i podpis. Udany test aktualizacji/odtworzenia bez utraty danych; brak kontroli nie jest sukcesem. Wyzwalacz REUSE obejmuje main, a polityka wymaganych kontroli jest jawnie ustalona.

### MASTER-01 — AI: modele i wspólny runtime (P1)

Stan grupy: **Częściowo wykonane**. Poniższe kryteria dotyczą właściwego zakresu; sprawdzony fragment nie zamyka całej grupy.

#### MASTER-01-01 — Podłączyć rzeczywisty LLM do istniejącego kontraktu i rozmowy

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** LlmProvider i testy kontraktowe istnieją. submit() na ekranie rozmowy wywołuje localAssistantHelp(), bez inferencji.

**Następny krok:** Przypiąć artefakt silnika, dodać adapter i wstrzyknąć go do rozmowy; objąć strumień, anulowanie, limity i pamięć.

**Odbiór:** Na ARM64 rzeczywisty model generuje strumień odpowiedzi; anulowanie kończy generację bez późniejszych zdarzeń. Zapisane wersje, urządzenie, RAM i opóźnienie. Ścieżka lokalna nie korzysta z sieci.

#### MASTER-01-02 — Uruchomić istniejące zarządzanie i instalację zweryfikowanych modeli

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-02`.

**Już istnieje / ustalono:** Istnieją podpisy manifestów, SHA-256, instalator, wznowienie i rejestr. Główna ścieżka AiSettingsScreen nie otrzymuje VerifiedModelManagement.

**Następny krok:** Dostarczyć zaufany katalog, aktualny dowód zaufania, profil urządzenia i runtimeReady; podłączyć istniejący serwis do UI.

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

**Już istnieje / ustalono:** Historia, projekty, szyfrowany magazyn, AssistantTurnCoordinator i rejestr narzędzi istnieją; ekran nie używa ich do generowania. W #392 (poza main) znajduje się naprawa późnego wykonania narzędzi po anulowaniu; sześć regresji ujawniło błąd przed poprawką. Końcowe CI i scalenie nie są jeszcze potwierdzone.

**Następny krok:** Najpierw odebrać AI_CANCEL_LATE_TOOL_EXECUTION niezależnie od integracji LLM: sprawdzić końcową głowę #392 i pełne CI. Następnie podłączyć tekstowy przepływ z LLM, zakresem kontekstu i autoryzacją; rozwijać równolegle z głosem.

**Odbiór:** Pełny przepływ zachowuje historię/projekt po restarcie i respektuje zakres oraz cofnięcie zgody podczas potwierdzenia. Żadna operacja zewnętrzna nie wykonuje się bez autoryzacji; dane kliniczne są odseparowane. Anulowanie przed wykonaniem, podczas potwierdzenia lub autoryzacji oraz przed publikacją wyniku nie może prowadzić do kolejnych efektów ubocznych; operacje już zakończone nie są automatycznie cofane.

#### MASTER-03-02 — Domknąć jeden przepływ dokumentu przez asystenta

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-03-01`, `MASTER-01-02`.

**Już istnieje / ustalono:** DocumentDraftAssistantWorkflow, podgląd szkicu, OCR/PDF/DOCX i kontrola logowania istnieją jako komponenty.

**Następny krok:** Połączyć wybrany dokument → analiza → szkic → podgląd → zatwierdzenie; korzystać ze wspólnego silnika dokumentów.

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

**Już istnieje / ustalono:** Katalog i rozdzielone JSON istnieją. #381 dostarczył przez #389 cztery domyślne kafelki, z zachowaniem wcześniej zapisanych preferencji. #379/#391/#392 pozostają otwarte. #392 zawiera kandydat naprawy pełnego wzoru; nie jest to wdrożenie na main.

**Następny krok:** P1 PR379_TEMPLATE_MARKDOWN: zweryfikować jeden pakiet #392, nie powielać implementacji. Odbiór obejmuje wszystkie 27 pól, siedem paragrafów, oba podpisy, notę, podgląd/PDF oraz puste pola i wielostronicowy opis; wymagane końcowe CI, przegląd, scalenie i rozliczenie na main.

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

**Już istnieje / ustalono:** Wspólna regresja instrumentacji usunięta; pełne CI integracji i main jest zielone. Komplet odbioru dostępności, wydajności, bezpieczeństwa oraz urządzeń dla kolejnych zakresów pozostaje otwarty. Potwierdzono brak ochrony main i rulesetów; kontrole nie są wymuszane przez GitHub.

**Następny krok:** Zdefiniować zakres danego wydania i zebrać odpowiadające mu regresje, dostępność, wydajność, bezpieczeństwo, SBOM, migrację oraz rollback. Uzgodnić ochronę main z wymaganymi kontrolami odpowiednimi do zmienianych ścieżek (w tym dla PR dokumentacyjnych); do czasu konfiguracji ręcznie weryfikować dokładną głowę i nie uznawać nieobecnej kontroli za sukces.

**Odbiór:** Bramka ma konkretny zakres i SHA; brak wyników oznacza stan otwarty. Wydanie AI nie wymaga wszystkich przyszłych specjalizacji OpenMed ani 93 integracji Androida, lecz wymaga odbioru faktycznie włączonych funkcji.

#### MASTER-11-02 — Wydać APK odpowiadające odebranemu zakresowi

**Stan:** Częściowo wykonane. **Warunki odbioru:** `MASTER-00-03`, `MASTER-11-01`.

**Już istnieje / ustalono:** Opublikowano testowe debug-latest z 18f3c7de4be888f0391a7675eff5b02d6449efcb, zgodne z zakończonym przebiegiem main. Zapisano hash i tryb podpisu; nie potwierdzono aktualizacji istniejącej instalacji bez utraty danych.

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
