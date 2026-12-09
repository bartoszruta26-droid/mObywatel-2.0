<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# OpenMed Clinical AI — audyt architektury i założenia integracji
Data: 2026-12-09 | Status: projekt, nie wdrożenie | ADR: OPENMED-001

## Cel i zakres
Jeden wspólny silnik medyczny dla aplikacji mObywatel-2.0 (niezależny projekt, nie oficjalna aplikacja państwowa), prywatnej wtyczki ChatGPT/Codex i panelu Nextcloud. Integracja opcjonalna z Biofeedback, Magic Moodle Course Maker i Book Parser X. Nie zmieniać wyglądu głównego ekranu aplikacji; nowy moduł umieścić w istniejącej nawigacji, zachowując styl. Funkcje niewdrożone oznaczyć „W przygotowaniu”; nie symulować działającej analizy.

## Audyt wykonalności
- Upstream: https://github.com/maziyarpanahi/openmed — deklarowane API, MCP, modele NLP/NER i komponenty mobilne; przed implementacją przypiąć konkretny commit, sprawdzić dostępne operacje, licencję kodu (deklarowana Apache 2.0), osobne licencje modeli, zależności, zgodność z EUPL-1.2 repozytorium klienta. Nie kopiować całej biblioteki do klienta.
- Nextcloud AppAPI/ExApps pozwala na wydzieloną aplikację kontenerową; Tables ma API i nadaje się do rejestrów i widoków, nie jest automatycznie zgodnym prawnie systemem dokumentacji medycznej. Nie forkować Tables.
- Android: zbadać OpenMedKit/Kotlin/ONNX i OCR, dostępność odpowiednich modeli ARM64, polską terminologię, RAM, czas i energię. Nie deklarować obsługi konkretnego modelu przed testami.
- ChatGPT: prywatny pakiet skills i opcjonalne zdalne MCP. Dostępność połączenia na konkretnym koncie i transportu/uwierzytelniania wymaga testu. Sam manifest nie uruchamia silnika ani nie gwarantuje dostępu do MCP. Codex/local executor to osobny wariant. ChatGPT nie jest lokalnym środowiskiem prywatnym.
- NER identyfikuje pojęcia, nie potwierdza rozpoznania ani interakcji. Farmakologia, rehabilitacja, FHIR, OMOP, klasyfikacje i medycyna integracyjna to rozszerzenia wymagające osobnych źródeł i walidacji.
- Stan: analiza projektowa, brak potwierdzonego działającego wdrożenia, brak testów modeli i infrastruktury; audyt konkretnego kodu Android, wersji Nextcloud i uprawnień jest pierwszym zadaniem.

## Zasada nadrzędna: upstream-first — maksymalne wykorzystanie OpenMed
Podstawą techniczną projektu jest **[maziyarpanahi/openmed](https://github.com/maziyarpanahi/openmed)**, a nie samodzielna implementacja analogicznego silnika. Dla każdej funkcji najpierw sprawdzić kod, dokumentację, przykłady, testy i licencję konkretnej wersji upstream; preferować gotową bibliotekę lub API, następnie cienki adapter, dopiero potem rozszerzenie lub utrzymywany fork, jeśli inne możliwości są niewystarczające. Nie zakładać, że wszystkie opisane niżej funkcje już istnieją.
 
| Obszar | Preferowana podstawa z OpenMed (po weryfikacji) | Własna warstwa |
|---|---|---|
| Silnik serwerowy | Biblioteka Python, pipeline NLP/NER, gotowe modele, przetwarzanie wsadowe | Adapter, kolejka, reguły dostępu |
| REST API | Istniejące API, schematy, przykłady klienta | Wersjonowana fasada, autoryzacja, limity |
| MCP i ChatGPT/Codex | Istniejący serwer MCP, definicje narzędzi i skills, jeśli dostępne | Bezpieczny transport, manifest, integracja konta |
| Android | OpenMedKit, przykłady Kotlin, modele ONNX, lokalna inferencja i OCR, jeśli dostępne | Centrum medyczne, nawigacja, integracja z istniejącym klientem Tables |
| Nextcloud ExApp | Serwer OpenMed i dostępne konfiguracje kontenerów | AppAPI, panel, tożsamość użytkownika |
| Nextcloud Tables/Files | Ustrukturyzowane wyniki ekstrakcji i metadane OpenMed | Mapowania rejestrów, synchronizacja, uprawnienia, magazyn kliniczny |
| Anonimizacja i dokumenty | Dostępne modele PII/NER, mechanizmy ekstrakcji, przykłady | Walidacja języka polskiego, kontrola wycieku, obsługa dokumentacji |
| Farmakologia, anatomia i choroby | Dostępne modele rozpoznawania encji i relacji medycznych | Wiarygodne źródła lekowe i weryfikacja kliniczna; NER nie potwierdza interakcji |
| Rehabilitacja, masaż, biofeedback, medycyna integracyjna | Ekstrakcja terminologii i inne zweryfikowane modele ogólne/specjalistyczne | Domenowe adaptery, pomiary, źródła, walidacja specjalisty |
| MMM i Book Parser X | Pipeline ekstrakcji pojęć, dokumentów i metadanych | Integracje dydaktyczne, cytowania, eksport |
| FHIR, OMOP, klasyfikacje | Istniejące mapowania lub struktury wyjściowe, o ile potwierdzone | Walidowane mapowania standardów i licencje słowników |
| Modele, język polski, ARM64/x86 | Katalog modeli, mechanizmy ładowania, testy i przykłady wdrożenia | Rejestr licencji, benchmarki, walidacja PL, bezpieczeństwo aktualizacji |

W OM-001 utworzyć macierz ponownego użycia per zadanie OM-001–OM-026: ścieżka upstream, SHA/tag, komponent/API, licencja kodu i modelu, kompatybilność, status (reuse/adapt/extend/new/blocked), uzasadnienie oraz test akceptacyjny. Brak potwierdzonego komponentu oznaczyć jako brak, nie jako wdrożenie. Przypiąć wersje i sumy kontrolne; zachować informacje o autorach, LICENSE/NOTICE i SBOM. Zmiany własne utrzymywać poza upstream, a ewentualny fork uzasadnić, opisać strategię aktualizacji i testy regresji. Nie kopiować modeli do publicznego repo bez sprawdzenia licencji. Aktualizacje upstream podlegają testom, przeglądowi bezpieczeństwa i możliwości wycofania. W każdym PR odnotować, co wykorzystano z OpenMed i dlaczego ewentualnie napisano nowy kod. 

## Decyzja architektoniczna
Wybrać osobną aplikację Nextcloud z integracją Tables przez oficjalne API oraz niezależną usługę OpenMed. Alternatywy: wyłącznie Tables (niewystarczające obliczenia), fork Tables (koszt aktualizacji), niezależny backend bez panelu (opcja awaryjna). Serwer obliczeniowy może początkowo działać na hoście Nextcloud, a następnie na osobnym urządzeniu. Żaden klient nie łączy się bezpośrednio z bazą danych ani z niezabezpieczonym MCP.

```mermaid
flowchart TD
  A[Android mObywatel] --> G[OpenMed Gateway REST]
  B[ChatGPT / Codex] --> M[MCP z autoryzacją]
  M --> G
  C[Nextcloud ExApp] --> G
  G --> E[OpenMed Engine]
  G --> T[Nextcloud Tables API]
  G --> F[Nextcloud Files]
  G --> D[Wydzielony magazyn danych klinicznych]
  E --> R[Rejestr modeli]
  A --> L[Opcjonalny lokalny ONNX]
```

## Komponenty i granice
- Android: moduł Centrum medyczne, klient REST, repozytoria danych, lokalna kolejka offline, adapter Tables, opcjonalny lokalny ONNX. Nie umieszczać sekretów w APK. Android Keystore dla tokenów, szyfrowanie danych lokalnych, jawny wybór trybu i zgody na transfer.
- Gateway: wersjonowane REST /v1, MCP, autoryzacja per użytkownik/zakres/rekord, TLS, limity, walidacja wejścia, identyfikatory żądań, kolejka zadań, idempotencja, jawne błędy; nie logować treści klinicznej ani tokenów.
- Engine: przede wszystkim oryginalny silnik maziyarpanahi/openmed jako przypięta zależność, adapter modeli OpenMed, NER, anonimizacja, metadane modelu i wersji, kontrola limitów, wyjście strukturalne. Brak automatycznego rozpoznania/ordynacji.
- Nextcloud ExApp: panel, konfiguracja, uwierzytelnianie, zarządzanie analizami i integracja Files/Tables. Nie modyfikować upstream Tables ani bazy Nextcloud bezpośrednio.
- ChatGPT: prywatny plugin, skills, zdalny MCP wyłącznie po zweryfikowaniu dostępności i bezpieczeństwa. Domyślnie odczyt danych syntetycznych lub skutecznie zanonimizowanych; zapis wyłącznie zatwierdzonych wyników. Bez sekretów w manifestach.
- Integracje zewnętrzne: Biofeedback (pomiary), MMM (edukacja), Book Parser X (publikacje). Oddzielić zakresy dostępu od dokumentacji klinicznej.

## Interfejs Android i Nextcloud
Android: 12 kafelków w Centrum medycznym — analiza kliniczna, pacjenci, skanowanie/OCR, farmakologia, fizjoterapia, biofeedback, medycyna integracyjna, wiedza medyczna, dokumentacja, Tables, prywatność, modele AI. Ustawienia: adres serwera w konfiguracji użytkownika, test połączenia, wybór trybu OFFLINE/NEXTCLOUD/CHATGPT/HYBRID. Brak cichego przełączenia do chmury. Zachować istniejące okno główne, stylistykę, dostępność i nawigację. Panel Nextcloud: pulpit, pacjenci, dokumenty, analizy, leki, rehabilitacja, tabele, modele, ustawienia.
Tryb OFFLINE — tylko dostępne i zweryfikowane modele lokalne; NEXTCLOUD — prywatny gateway; CHATGPT — wyłącznie po odrębnej autoryzacji i sprawdzeniu możliwości; HYBRID — jawna polityka wyboru i zakaz nieautoryzowanego wysyłania danych.

## Rejestry Tables (proponowane, nie utworzone)
openmed_patients (pseudonimowy identyfikator), openmed_visits, openmed_conditions, openmed_symptoms, openmed_medications, openmed_interactions (tylko zweryfikowane źródła), openmed_procedures, openmed_rehabilitation, openmed_massage, openmed_biofeedback, openmed_prevention, openmed_integrative, openmed_measurements, openmed_documents (odnośniki), openmed_analyses, openmed_models, openmed_jobs, openmed_audit (bez treści wrażliwej).
Minimalne wspólne pola: UUID, wersja schematu, właściciel/zakres dostępu, czas utworzenia i aktualizacji, źródło, status walidacji; dla analiz wersja modelu, ograniczenia i status zatwierdzenia. Schematy migracji idempotentne, synchronizacja z kontrolą wersji i konfliktem, usuwanie/retencja zgodnie z prawem. Pełne dane identyfikacyjne i dokumenty źródłowe w wydzielonym magazynie z odrębnymi ACL. Pseudonimizacja nie oznacza anonimizacji; sprawdzić możliwości kontroli rekordów w konkretnej wersji Tables, w razie braku egzekwować w gateway i nie udostępniać tabel bezpośrednio.

## Kontrakt funkcji MCP (propozycje nazw, nie istniejące gwarantowane narzędzia)
analyze_clinical_text, extract_medical_entities, deidentify_document, analyze_medication, check_interactions, search_medical_knowledge, search_nextcloud_tables, create_clinical_draft, create_rehabilitation_draft, analyze_biofeedback, list_models, select_model, server_status, get_analysis_result, save_approved_result. Rozdzielić odczyt/zapis; walidować schematy; zapis wymaga zatwierdzenia i uprawnień. Wynik zawiera źródło, wersję, status, niepewność (jeśli miara jest zwalidowana), ograniczenia i identyfikator analizy. Brak wiarygodnego źródła interakcji oznacza „niezweryfikowane”, nie „brak interakcji”.

## Repozytoria i wdrożenie
Dokumentacja i moduł klienta w mObywatel-2.0. Proponowane przyszłe repo openmed-clinical-ai: upstream/, engine/, gateway/, chatgpt-plugin/, nextcloud-app/, nextcloud-tables/, android-sdk/, models/, medical-knowledge/, biofeedback/, deployment/, tests/, docs/. Kontrakty OpenAPI/JSON Schema wersjonowane wspólnie; nie duplikować modeli. Docker x86-64/ARM64; Pi 4/5 jako gateway lub lekkie modele po benchmarku; Android lekkie modele; 16–32 GB RAM x86 jako orientacyjny punkt wyjścia, GPU opcjonalnie zależnie od modelu. Bez publicznego niezabezpieczonego portu MCP. Kopie zapasowe i test odtworzenia.

## Bezpieczeństwo i bramki wydania
Dane zdrowotne szczególnej kategorii: określić podstawę prawną, administratora/podmioty przetwarzające, minimalizację, retencję, prawa osób, potrzebę DPIA, umowy i lokalizację przetwarzania; nie wysyłać realnych danych do ChatGPT bez odrębnej weryfikacji. Testy wyłącznie syntetyczne przed zgodą na pilotaż. Threat model: wyciek, IDOR, prompt injection w dokumentach, SSRF, nadużycie narzędzi, błędna anonimizacja, złośliwe modele, zależności, nieuprawniony zapis. Role, izolacja, audyt, szyfrowanie, rotacja sekretów, SBOM, skan licencji i CVE, limity. Ustalić przeznaczenie kliniczne oraz potencjalne wymogi MDR/AI Act przed zastosowaniem medycznym. Nie nazywać prototypu certyfikowanym wyrobem medycznym; obowiązkowa kontrola człowieka i źródła. Nie publikować danych, tokenów ani prywatnych adresów w publicznym repo.

## Źródła do weryfikacji przed wdrożeniem
- https://github.com/maziyarpanahi/openmed
- https://github.com/nextcloud/tables
- https://docs.nextcloud.com/server/latest/admin_manual/exapps_management/index.html
- https://platform.openai.com/docs/mcp
- https://modelcontextprotocol.io/
Źródła są punktami odniesienia; aktualne wersje i kompatybilność sprawdzić w zadaniu OM-001.
## Kolejność
Lista wykonawcza: [ROADMAP.md](ROADMAP.md). Priorytet: audyt rzeczywistego kodu i infrastruktury → kontrakt → bezpieczny gateway → pionowy przepływ z danymi syntetycznymi → klient Android/Nextcloud/MCP → walidacja i rozszerzenia. Nie zmieniać istniejących integracji, nie uruchamiać produkcji bez bramek.
