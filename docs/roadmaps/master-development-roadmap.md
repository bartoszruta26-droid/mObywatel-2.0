<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# mObywatelska 2.0 — uporządkowana lista prac

Audyt: **2026-12-09 19:15:33 CET**. Baza kodu: [`e44ec4300dbc4c54419b333b421b80a1b2e9a3d4`](https://github.com/bartoszruta26-droid/mObywatel-2.0/tree/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4). Stan planistyczny; aktualizacja tej listy nie uruchamia implementacji ani wdrożenia.

Pełny [raport audytu](../audits/work-plan-audit-2026-12-09.md) zawiera źródła, bieżące PR/CI i granice weryfikacji. [Macierz JSON](master-development-roadmap.json) zachowuje identyfikatory, właścicieli zakresów, zależności i przypięte źródła. Wersja schematu: 2; 36 istniejących ID MASTER pozostaje bez zmian.

## Najbliższa kolejność

1. **MASTER-00-02 — usunąć wspólną regresję katalogu.** Jeden test blokuje #379, #381 i #383. Rozliczyć zamierzone różnice względem historycznego wzorca, zachować aktualną treść i ponownie zweryfikować PR na bieżącej bazie.
2. **MASTER-00-03 — potwierdzić stabilną bazę.** Wymagane wyniki dla konkretnego main oraz powiązany artefakt APK. Bieżące e44ec430 nie ma osobnego przebiegu Actions.
3. **MASTER-01-01/02/03 — uruchomić jeden kompletny przepływ AI.** Istniejący instalator + podpisany katalog + rzeczywisty runtime + polityka lokalności + odpowiedź w aktualnym UI. Katalog i runtime integrować równolegle.
4. **MASTER-03-01/02 oraz MASTER-02 — asystent dokumentowy i głos.** Tekstowy asystent nie czeka na pełny głos, Graphic Studio ani cały Bridge. Rozmowa głosowa wymaga obu silników i asystenta.
5. **MASTER-05 — lokalny OpenMed, następnie MASTER-06 — serwer.** Audyt upstream i kontraktów może biec równolegle. Pozostałe rozszerzenia Androida zachowują kolejność po AI.

Zadania MASTER-00-01 i MASTER-08-01 rozliczają historię równolegle. Nie blokują naprawy CI czekaniem na pełny przegląd każdej historycznej gałęzi. Wdrożenie i zamknięcie zadań wymagają dowodów; nie przydzielono osób ani fikcyjnych terminów.

Podstawowy zakres AI oznacza odbiór MASTER-01-01/02/03, MASTER-03-01/02 oraz MASTER-02-01/02/03. Późniejsze funkcje Androida i OpenMed uruchamiać po tej bramce albo po jawnej decyzji właściciela o zmianie kolejności. Audyt OpenMed, porządkowanie historii i niezbędne P0 mogą biec wcześniej. Graphic Studio oraz komplet 36 AB nie stanowią warunku tego podstawowego odbioru.

## Jak czytać statusy i zależności

| Status | Znaczenie |
|---|---|
| Planowane | Zakres nie ma potwierdzonego odbioru. |
| Częściowo wykonane | Sprawdzono implementację lub kontrakt, ale brakuje pełnej integracji albo odbioru. |
| Do weryfikacji | W źródłach jest kod lub deklaracja; audyt nie potwierdził całego zakresu. |
| W toku | Rozliczenie rozpoczęto; pozostały jawne braki. |
| Ukończone z dowodem | Wymaga pełnego kryterium, SHA i wyników. Żadne MASTER nie otrzymało tego statusu w tym audycie. |

Zależności wykonawcze są zapisane przy konkretnych zadaniach. Powiązania grup i `reuseFrom` oznaczają współdzielenie, nie obowiązek ukończenia całej grupy. P0 i QA-01 obowiązują stale. UI rozwija się przy właściwych ekranach, z zachowaniem głównego okna i preferencji. Priorytety źródłowe GRAPH/AB/OM pozostają zachowane; grupa P1 nie zamienia wszystkich rozszerzeń w pierwszy etap.

## Stan trzech otwartych PR

| PR | Głowa PR | Kompilacja / REUSE | GUI aplikacji | Decyzja |
|---|---|---|---|---|
| [#379](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/379) | `4d0e610fbd6b` | zaliczone | [292/293, błąd katalogu](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366823602) | wstrzymać integrację do naprawy i odbioru |
| [#381](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/381) | `f0528b9e88fa` | zaliczone | [292/293, błąd katalogu](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366503186) | wstrzymać integrację do naprawy i odbioru |
| [#383](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/383) | `51174103cf98` | zaliczone | [294/295, błąd katalogu](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366324198) | wstrzymać integrację do naprawy i odbioru |

Wszystkie trzy PR były technicznie scalalne (`mergeable=true`); historyczna informacja o konflikcie #379 jest nieaktualna. Wyniki GUI dotyczą testowych połączeń PR z bazą. Nie są wynikami czystego main. #378/#382/#384/#385 są scalone; źródłowy plan Android/UI z #383 nadal pozostaje poza main.

## Kolejka z kryteriami odbioru

### MASTER-00 — Stabilizacja i odzyskanie prac (P0)

Rola odpowiedzialna: Utrzymanie / integracja / QA; osoba do wyznaczenia. Stan grupy: **W toku**.

#### MASTER-00-01 — Rozliczenie bieżących i historycznych PR

**W toku · P0**. Zależności: brak; możliwe prace przygotowawcze równoległe.

**Warunek odbioru:** Prowadzić rejestr wszystkich otwartych i zamkniętych niescalonych PR, z SHA i decyzją o pozostałym zakresie. #13/#76/#87 oraz VIS to priorytetowe pozostałości, nie kompletny spis. Porównać ich fragmenty z main i oznaczyć każdy jako obecny, zastąpiony, brakujący albo niezweryfikowany; zamknięcie PR nie jest dowodem wdrożenia.

#### MASTER-00-02 — Wspólna regresja katalogu blokująca trzy PR

**Planowane · P0**. Zależności: brak; możliwe prace przygotowawcze równoległe.

**Warunek odbioru:** Zidentyfikować wszystkie rozbieżności starego zbiorczego wzorca i katalogu rozdzielonego, udokumentować zamierzoną migrację oraz zachować aktualne treści i ograniczenia. SplitOfficialAssetsTest i pełne GUI muszą przejść na aktualnej bazie #379/#381/#383; nie usuwać testu ani masowo nadpisywać wzorca dla zielonego wyniku.

#### MASTER-00-03 — Potwierdzenie stabilnej bazy i artefaktu

**Planowane · P0**. Zależności: MASTER-00-02.

**Warunek odbioru:** Dla dokładnego SHA przyjętej bazy zapisać wyniki kompilacji, JVM, emulatora i REUSE, adresy przebiegów oraz SHA-256 APK. Sprawdzić zachowanie preferencji, cztery domyślne kafelki po przyjęciu #381 i nazwę po #382. Wynik PR merge ref lub starszego main nie zastępuje testu tej bazy.

### MASTER-01 — AI: modele i wspólny runtime (P1)

Rola odpowiedzialna: AI / runtime / modele; osoba do wyznaczenia. Stan grupy: **Częściowo wykonane**.

#### MASTER-01-01 — Działający LLM w istniejącym ekranie rozmowy

**Częściowo wykonane · P1**. Zależności: MASTER-00-03.

**Warunek odbioru:** Połączyć konkretny lokalny provider z LlmProvider, koordynatorem i ekranem. Wykazać instalacja → odpowiedź strumieniowa → anulowanie → zwolnienie pamięci; zapisać model, ABI/API, SHA, czas pierwszego tokenu i RAM. Zdalny provider ma osobny test zgody. localAssistantHelp i FakeProvider nie spełniają odbioru runtime.

#### MASTER-01-02 — Podłączenie zaufanego katalogu i cyklu życia modeli

**Częściowo wykonane · P1**. Zależności: MASTER-00-03.

**Warunek odbioru:** Wykorzystać VerifiedAiModelCatalog i ModelInstallationCoordinator; podać źródło podpisanego manifestu oraz kotwice zaufania i świeżości, wstrzyknąć VerifiedModelManagement do UI. Odrzucić złą sumę, cofnięty manifest, odwołany klucz i zmianę pliku po instalacji. Pokazać instalację, odmowę aktywacji bez runtime i bezpieczną zmianę modelu; działającą aktywację odebrać wspólnie z MASTER-01-01.

#### MASTER-01-03 — Jedna polityka lokalności i zgód AI

**Częściowo wykonane · P1**. Zależności: MASTER-00-03.

**Warunek odbioru:** Powiązać UI z polityką sesji LLM/ASR/TTS i narzędzi. W teście LOCAL_ONLY klient sieciowy nie otrzymuje danych; wycofana zgoda i utrata sieci blokują transfer bez cichej zmiany trybu. Przetestować osobno jawnie zatwierdzony tryb zdalny i hybrydowy, zachowując istniejące guardy.

### MASTER-02 — AI: ASR, TTS i rozmowa głosowa (P1)

Rola odpowiedzialna: AI / głos / dostępność; osoba do wyznaczenia. Stan grupy: **Częściowo wykonane**.

#### MASTER-02-01 — Rozpoznawanie polskiej mowy i dyktowanie

**Częściowo wykonane · P1**. Zależności: MASTER-01-02, MASTER-01-03.

**Warunek odbioru:** Wykorzystać OnDeviceDictation i AsrEngine. Sprawdzić API 26 oraz 31+, obecny/brakujący polski model, zgodę i odmowę mikrofonu, anulowanie, VAD i utratę audio focus. Zmierzyć WER oraz opóźnienie na zapisanym korpusie; dostępność systemowego dyktowania na jednym telefonie nie zamyka całego ASR.

#### MASTER-02-02 — Rzeczywista synteza polskiego głosu

**Częściowo wykonane · P1**. Zależności: MASTER-01-02.

**Warunek odbioru:** Podłączyć silnik i głos do istniejącej normalizacji, planera i eksportu WAV. Dostarczyć odsłuchiwalny wynik offline, raport polskiego korpusu, mapowanie do źródła, anulowanie i pomiar pamięci. Osobno potwierdzić zgodę na profil/klonowanie; silnik synthetic z testu WAV nie jest odbiorem syntezy.

#### MASTER-02-03 — Pełna rozmowa głosowa i dostępność

**Częściowo wykonane · P1**. Zależności: MASTER-02-01, MASTER-02-02, MASTER-03-01.

**Warunek odbioru:** Wykonać mikrofon → transkrypcja → rzeczywisty LLM → głos na urządzeniu, z przerwaniem wypowiedzi, zmianą audio focus, anulowaniem i obsługą błędów. Raport opóźnienia oraz test TalkBack; dyktowanie nie wykonuje niepotwierdzonych komend.

### MASTER-03 — AI: asystent i narzędzia (P1)

Rola odpowiedzialna: AI / asystent / narzędzia; osoba do wyznaczenia. Stan grupy: **Częściowo wykonane**.

#### MASTER-03-01 — Asystent tekstowy z historią i kontrolą narzędzi

**Częściowo wykonane · P1**. Zależności: MASTER-01-01, MASTER-01-02, MASTER-01-03.

**Warunek odbioru:** Zastąpić w ścieżce rozmowy pomoc deterministyczną podłączonym koordynatorem. Sprawdzić historię, projekt i wybrany kontekst, limit danych, ponowną autoryzację, odmowę niewybranego dokumentu i brak podwójnego skutku. Oddzielić dane kliniczne; nie czekać na pełne Graphic Studio, Bridge ani rozmowę głosową.

#### MASTER-03-02 — Szkic dokumentu i korespondencji z kontrolą użytkownika

**Częściowo wykonane · P1**. Zależności: MASTER-03-01.

**Warunek odbioru:** Test syntetyczny UI → wskazane źródło OCR/PDF/DOCX → provider → podgląd szkicu → jawny zapis, z zachowaniem pochodzenia i anulowaniem bez zapisu. Sprawdzić tłumaczenie i odmowę po cofnięciu zgody. GovernmentLoginGate nie zastępuje implementacji logowania do usługi ani sesji dostawcy.

#### MASTER-03-03 — AI Graphic Studio jako rozszerzenie

**Do weryfikacji · P2**. Zależności: MASTER-03-01, MASTER-04-01.

**Warunek odbioru:** Najpierw porównać istniejący kod z GRAPH-01–04 i źródłową specyfikacją. Odebrać zapis/odczyt edytowalnego projektu, SVG/PNG, klatki GIF/APNG oraz znak wodny w nowym pliku. Zachować źródłowe priorytety GRAPH; nie odtwarzać wykonanych funkcji ani nie blokować podstawowej rozmowy tym rozszerzeniem.

#### MASTER-03-04 — AutoPilot/Julia: od lokalnego kontraktu do transportu

**Częściowo wykonane · P1**. Zależności: MASTER-03-01.

**Warunek odbioru:** Wykorzystać AB-01–36 i lokalny model. Osobno odebrać rzeczywiste uwierzytelnione połączenie, kolejkę, idempotencję, status, anulowanie, odwołanie zgody i odzyskanie. Dowód musi obejmować oba końce połączenia; LOCAL_MODEL/transport NONE oznacza brak odbioru transportu.

### MASTER-04 — Wspólny nowoczesny wygląd (P1)

Rola odpowiedzialna: UI / dostępność; osoba do wyznaczenia. Stan grupy: **Do weryfikacji**.

#### MASTER-04-01 — Wspólne komponenty ekranów z zachowaniem głównego okna

**Do weryfikacji · P1**. Zależności: MASTER-00-03.

**Warunek odbioru:** Rozliczyć UI-01–03 z #383 po przeglądzie i CI; są oznaczone jako wykonane jedynie w otwartym PR. Wykorzystać komponenty kart, statusów i stron szczegółów w jednym przepływie AI; test nawigacji, zachowania danych i preferencji bez przebudowy głównego okna.

#### MASTER-04-02 — Dostępność i układ na urządzeniach

**Do weryfikacji · P1**. Zależności: MASTER-04-01.

**Warunek odbioru:** Sprawdzić aktualnie zmieniane ekrany z TalkBack, 200% fontScale, kontrastem, motywami, orientacją i telefonem/tabletem. Zachować fokus, stan formularza i dostęp do akcji; dostarczyć wyniki, a nie sam zapis testów.

#### MASTER-04-03 — Rozliczenie 12 źródłowych zadań UI

**Do weryfikacji · P1**. Zależności: MASTER-04-01.

**Warunek odbioru:** Zachować UI-01–12 i dla każdego wskazać ekran, źródłowy PR/SHA oraz dowód odbioru. UI-04–12 realizować wraz z właściwymi modułami; ukończenie wszystkich 12 nie jest warunkiem uruchomienia asystenta ani audytu OpenMed.

### MASTER-05 — OpenMed: fundament i lokalny MVP (P1)

Rola odpowiedzialna: OpenMed / Android / prywatność; osoba do wyznaczenia. Stan grupy: **Planowane**.

#### MASTER-05-01 — OpenMed: audyt upstream, kontrakty i warunki użycia

**Planowane · P1**. Zależności: brak; możliwe prace przygotowawcze równoległe.

**Warunek odbioru:** Zweryfikować przypięty upstream, rzeczywiste artefakty i licencje oraz macierz reuse/adapt/extend/new/blocked. Określić izolację, wersjonowane kontrakty i progi polskiej walidacji przed pomiarem. OM-024 pozostaje bramką użycia danych rzeczywistych. To audyt planowany równolegle z AI, bez automatycznego uruchomienia usług.

#### MASTER-05-02 — Lokalny szkielet Centrum medycznego

**Planowane · P1**. Zależności: MASTER-05-01, MASTER-03-02, MASTER-04-01.

**Warunek odbioru:** Dostarczyć 12 tras/kafelków OM-010 z jawnym stanem W przygotowaniu i wspólnymi komponentami. Test każdej trasy, izolacji kontekstu i regresji głównego ekranu; nie przedstawiać nieaktywnej funkcji jako działającej analizy.

#### MASTER-05-03 — OpenMed: pionowy przepływ wyłącznie offline

**Planowane · P1**. Zależności: MASTER-05-02, MASTER-01-02, MASTER-01-03.

**Warunek odbioru:** Na danych syntetycznych wykonać lokalną ekstrakcję i anonimizację OM-012, podgląd źródła oraz test w trybie samolotowym z raportem pamięci/czasu. Odbiór obejmuje tylko OFFLINE z OM-020. Nie wymaga OM-011 ani gateway; nie zamyka całego OM-020, OM-022 ani OM-024.

### MASTER-06 — OpenMed: serwer i specjalizacje (P2)

Rola odpowiedzialna: OpenMed / backend / walidacja; osoba do wyznaczenia. Stan grupy: **Planowane**.

#### MASTER-06-01 — OpenMed: gateway, izolacja, klient REST i tryby zdalne

**Planowane · P2**. Zależności: MASTER-05-03.

**Warunek odbioru:** Odebrać OM-003/004 → OM-007/008 (Tables/Files i izolowany magazyn) → OM-011 → zdalne tryby OM-020, następnie MCP/ExApp zgodnie z zależnościami. Wymagane syntetyczne żądanie, status, anulowanie, idempotencja, 401/403/IDOR i test izolacji; dla NEXTCLOUD/CHATGPT/HYBRID również zgody i utrata sieci. Całe OM-020 zamknąć po dowodach wszystkich czterech trybów.

#### MASTER-06-02 — OpenMed: specjalizacje i wymiana danych

**Planowane · P2**. Zależności: MASTER-06-01.

**Warunek odbioru:** Dla OM-013–018/021 wykazać źródła, licencje, wersje, granice zastosowania i zatwierdzenie przez właściwego specjalistę. Test syntetyczny każdego wdrażanego adaptera i eksportu; NER nie stanowi bazy interakcji lekowych ani decyzji klinicznej.

#### MASTER-06-03 — OpenMed: walidacja i wydanie techniczne

**Planowane · P2**. Zależności: MASTER-06-01, MASTER-06-02.

**Warunek odbioru:** Raport OM-023/025/026 z testów ARM64/x86, jakości PL, anonimizacji, E2E i odtworzenia. Jawne braki i decyzja o wydaniu; nie utożsamiać wydania technicznego z dopuszczeniem klinicznym. Zamknięcie wymaga udokumentowanych bramek OM-024.

### MASTER-07 — Dokumenty, rachunki, podpisy i OWD (P2)

Rola odpowiedzialna: Dokumenty / podpisy / OWD; osoba do wyznaczenia. Stan grupy: **Do weryfikacji**.

#### MASTER-07-01 — Katalog dokumentów i zweryfikowane wzory

**Do weryfikacji · P2**. Zależności: MASTER-00-03, MASTER-04-01.

**Warunek odbioru:** Najpierw rozliczyć istniejący katalog i przyjęte PR, następnie tylko braki. Sprawdzić unikalność ID, indeks, migrację, widoczność i nieutracone preferencje; zachować pochodzenie oraz rozróżnienie wzoru i poświadczenia. Test nie usuwa aktualnych ograniczeń w treści.

#### MASTER-07-02 — Wspólny przepływ PDF, OCR, rachunków i podpisów

**Do weryfikacji · P2**. Zależności: MASTER-03-02, MASTER-07-01.

**Warunek odbioru:** Wykorzystać istniejące PAdES, ekstraktory i edytory. Sprawdzić import → korekta → podgląd → eksport/druk oraz walidację podpisu, uszkodzony plik i limity. Rozliczyć test paginacji z #364; nie tworzyć drugiego silnika dla integracji AND.

#### MASTER-07-03 — OWD i wielokanałowy QR

**Do weryfikacji · P2**. Zależności: MASTER-07-01.

**Warunek odbioru:** Porównać bieżące implementacje ze źródłową listą; testy round-trip 1x2/2x2, FEC, rotacji, brakujących fragmentów, równoległego dekodowania, integralności i prywatności. Podać urządzenie i zmierzone limity.

### MASTER-08 — Animacje 3D, gesty i czujniki (P2)

Rola odpowiedzialna: UI / urządzenia / wydajność; osoba do wyznaczenia. Stan grupy: **W toku**.

#### MASTER-08-01 — Uzgodnienie odnalezionych rejestrów wizualnych

**W toku · P2**. Zależności: brak; możliwe prace przygotowawcze równoległe.

**Warunek odbioru:** Rozliczyć 25 identyfikatorów VIS-* z checkpointu #285 i osobną kolejkę pozycji 05–24 w #288 względem main. Uwzględnić odzyskanie przez #339/#348/#353/#357/#359/#360/#361; każda pozycja ma decyzję i dowód. Parametr adaptation.target=24 nie jest liczbą zadań.

#### MASTER-08-02 — Gesty, czujniki i płynność: wyłącznie potwierdzone braki

**Do weryfikacji · P2**. Zależności: MASTER-08-01, MASTER-04-01.

**Warunek odbioru:** Zachować aktualne gesty i odzyskane testy; odebrać rzeczywiste gesty dotykowe, dostępność czujnika, obrót, cykl życia, ograniczenie ruchu oraz porównanie rendererów. Wyniki CPU/GPU/klatek pochodzą z urządzenia; stare optyczne zmiany wymagają osobnego przeglądu.

#### MASTER-08-03 — Odbiór wizualny i regresje na urządzeniu

**Do weryfikacji · P2**. Zależności: MASTER-08-02.

**Warunek odbioru:** Wypełnić scenariusze local-preview-motion-validation.md z modelem telefonu, SHA, próbami, pomiarami i błędami. Osobno TalkBack, 200% tekstu, zmiana okna i długa sesja. Brak sprzętu zapisać NOT_RUN; nie zamykać zadania testem czystej reguły Kotlin.

### MASTER-09 — Nextcloud, poczta i kopie (P2)

Rola odpowiedzialna: Synchronizacja / poczta / kopie; osoba do wyznaczenia. Stan grupy: **Do weryfikacji**.

#### MASTER-09-01 — Nextcloud i wspólna synchronizacja

**Do weryfikacji · P2**. Zależności: MASTER-03-02, MASTER-07-01.

**Warunek odbioru:** Rozliczyć istniejące Files/Tables i klientów kontaktów/kalendarza. Test na instancji testowej: odczyt, uprawnienia, konflikt, brak sieci, ponowienie i odwołanie dostępu; wprowadzać zapis dopiero po jego odrębnym odbiorze. Integracje AND wykorzystują te same klienty.

#### MASTER-09-02 — Poczta i kontakty: uzupełnienie istniejących przepływów

**Do weryfikacji · P2**. Zależności: MASTER-09-01.

**Warunek odbioru:** Sprawdzić już scalone #375/#377 przed planowaniem implementacji. Odebrać IMAP/SMTP, szkice, odpowiedz wszystkim, przekazanie, DW/UDW, przeczytane i prywatne powiadomienia na koncie testowym; vCard 2.1/3/4, duplikaty, grupy, QR i historię bez podwójnego magazynu.

#### MASTER-09-03 — Kopie szyfrowane i odtwarzanie

**Do weryfikacji · P2**. Zależności: MASTER-00-03.

**Warunek odbioru:** Porównać kod z checkpointami audytu V2 z 2026-12-05 i AUTOMATIC_ENCRYPTED_RECOVERY. Test czystej instalacji, uszkodzenia, limitów, przerwania i integralności po odtworzeniu; osobna polityka kliniczna. Nie wznawiać całego odłożonego V2 tym zadaniem.

### MASTER-10 — Android: pozostałe integracje systemowe (P3)

Rola odpowiedzialna: Integracje Androida; osoba do wyznaczenia. Stan grupy: **Planowane**.

#### MASTER-10-01 — Integracje Androida: pliki, import, eksport i druk

**Planowane · P3**. Zależności: MASTER-03-02, MASTER-07-02.

**Warunek odbioru:** Dla AND-01–06 zweryfikować zakres obecnego kodu, minimalne URI/uprawnienia, brakującego odbiorcę, rozmiar i MIME oraz cofnięcie dostępu. Odwołać się do jednego wspólnego silnika dokumentów; aktywować wyłącznie po testach i zakończeniu priorytetowej ścieżki AI.

#### MASTER-10-02 — Pozostałe funkcje systemowe Androida

**Planowane · P3**. Zależności: MASTER-10-01, MASTER-09-01.

**Warunek odbioru:** Dla AND-07–16 zastosować źródłowy graf zależności i test dostępności API, odmowy uprawnień, restartu i oszczędzania baterii. Kontakty/Nextcloud współdzielą MASTER-09, podpisy MASTER-07; istniejących zabezpieczeń nie odraczać do tej fazy.

#### MASTER-10-03 — Integracje zewnętrzne i IPC

**Planowane · P3**. Zależności: MASTER-10-02, MASTER-03-04.

**Warunek odbioru:** Dla AND-18–20 sprawdzić rzeczywiste API/Intents, tożsamość klienta, niedostępną aplikację, cofniętą zgodę i anulowanie. AND-17 wykonuje MASTER-02. Powiązanie z AND-20 nie zmusza OpenMed ani Bridge do czekania na całą fazę 10.

### MASTER-11 — Wydanie i optymalizacja (P0)

Rola odpowiedzialna: Wydanie / QA; osoba do wyznaczenia. Stan grupy: **Planowane**.

#### MASTER-11-01 — Bramka jakości, bezpieczeństwa i odtwarzalności wydania

**Planowane · P0**. Zależności: MASTER-00-01, MASTER-06-03, MASTER-07-02, MASTER-07-03, MASTER-08-03, MASTER-09-02, MASTER-09-03, MASTER-10-03.

**Warunek odbioru:** Dla jawnego zakresu wydania zebrać regresje, wydajność, dostępność, SBOM, migracje, brak wycieku i test odtworzenia. Wszystkie wymagane P0 mają dowody; wyjątki i odłożone elementy są jawne. QA-01 i podstawowe kontrole działają w każdym etapie, nie dopiero tutaj.

#### MASTER-11-02 — Końcowy APK i instrukcja zgodne ze stanem kodu

**Planowane · P0**. Zależności: MASTER-11-01.

**Warunek odbioru:** Zbudować zatwierdzone main, powiązać APK i SHA-256 z pełnym SHA oraz wynikami urządzeń, dołączyć instrukcję, ograniczenia i procedurę powrotu. Publikacja i scalenie wymagają właściwej decyzji; sam plan nie uruchamia wydania ani harmonogramu.

## Zachowane rejestry i odpowiedzialność

| Rejestr | Zakres | Właściciel / zasada |
|---|---|---|
| MASTER | 12 grup, 36 zadań | Koordynacja, zależności i odbiór; istniejące ID bez zmian. |
| Android | 20 AND, 93 funkcje, 372 podzadania | Mapowanie 1:1 zachowane; źródło w otwartym #383. |
| UI | UI-01–12 | MASTER-04; UI-01–03 zaznaczone tylko w #383, 04–12 otwarte. |
| OpenMed | OM-001–026 | MASTER-05/06; OM-011 i końcowy OM-020 w 06, OFFLINE jako część w 05. |
| AutoPilot | AB-01–36 | MASTER-03; AB-01/25 to oznaczone audyty, nie gotowy transport. |
| Platforma AI | 26 PLAT/TTS/READ/ASR/VOICE/AI/ICF/WHODAS/GRAPH/QA | Jawne mapowania w JSON; zachowane priorytety źródłowe. |
| Historia grafiki | 25 VIS-* w #285 | Do rozliczenia przez MASTER-08-01; 24 oznaczało target partii. |
| Ruch podglądu | pozycje 05–24 w #288 | Osobny rejestr; nie łączyć z ID VIS. |
| Audyt V2 | G-03–G-20; G-01/02 wyłączone | Nadal odłożony; uwzględnić checkpointy wykonania przed wznowieniem. |

Nie sumować tych rejestrów jako liczby niezależnych funkcji: podzadania i odsyłacze współdzielą zakresy. PAdES/OCR/QR należą do wspólnych mechanizmów MASTER-03/07, Nextcloud/poczta/kontakty do MASTER-09; MASTER-10 dostarcza brakujące integracje Androida.

## Źródła przypięte do rewizji

- [obywatel-android/app/src/main/assets/content/android_integration_backlog.json](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/51174103cf98c9afbbf242574a3882c80faf9206/obywatel-android/app/src/main/assets/content/android_integration_backlog.json) — otwarty PR #383, poza main.
- [docs/openmed/ANDROID_AI_CONVERGENCE_MATRIX.json](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/openmed/ANDROID_AI_CONVERGENCE_MATRIX.json) — main.
- [docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md) — main.
- [docs/architecture/ai-platform-implementation-blueprint.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/ai-platform-implementation-blueprint.md) — main.
- [docs/roadmaps/local-preview-motion-validation.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/roadmaps/local-preview-motion-validation.md) — main.
- [docs/roadmaps/document-processing-engine-test-plan.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/roadmaps/document-processing-engine-test-plan.md) — main.
- [docs/architecture/mail-imap-client.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/mail-imap-client.md) — main.
- [docs/architecture/nextcloud-integration.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/nextcloud-integration.md) — main.
- [docs/AUTOMATIC_ENCRYPTED_RECOVERY.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/AUTOMATIC_ENCRYPTED_RECOVERY.md) — main.
- [docs/roadmaps/android-system-integration.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/51174103cf98c9afbbf242574a3882c80faf9206/docs/roadmaps/android-system-integration.md) — otwarty PR #383, poza main.
- [docs/openmed/ROADMAP.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/openmed/ROADMAP.md) — main.
- [docs/PLAN_WDROZENIA_AUDYTU_V2.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/PLAN_WDROZENIA_AUDYTU_V2.md) — main; kolejka odłożona.
- [docs/tasks/ai-graphic-studio-logo-animation-watermarks.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/tasks/ai-graphic-studio-logo-animation-watermarks.md) — main.
- [Historyczny checkpoint 25 VIS-*](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285#issuecomment-7360773440) oraz [rozliczenie zamknięcia #285](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285#issuecomment-7521936231).

## Aktualizacja listy

Po zmianie PR lub main odświeżyć SHA, faktycznie testowany commit i link do wyników. Status podnosić dopiero po spełnieniu kryterium; częściowy odbiór zapisywać jako zakres, bez zamykania całego ID. Osobno odnotować integrację kodu, testy, urządzenie i aktywację funkcji. Odłożonych prac nie uruchamiać samym odświeżeniem dokumentacji.
