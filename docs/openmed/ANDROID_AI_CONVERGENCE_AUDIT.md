<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# OpenMed × mObywatelska 2.0 — audyt konsolidacji

Data: 2026-12-09. Status: audyt kodu i plan, nie wdrożenie. Baza mObywatelskiej: `2bf48a980269c2d967fff423f487018d66875ecd`. Projekt OpenMed już istnieje na main w docs/openmed/ARCHITECTURE_AUDIT.md i ROADMAP.md. PR #383: `65a52c99196d591c80ece5a45c73cf15ca7f9727`, 93 funkcje/372 podzadania/20 grup i 12 zadań UI. Kompilacja i REUSE ostatniego commitu PR #383 pozytywne, testy Androida negatywne. Nie scalać mechanicznie; ponownie sprawdzić aktualną bazę i przyczynę CI. Wcześniejszy log #383 wskazał różnicę SplitOfficialAssetsTest dla common_rights_nonparliamentary_mandate_act; nie zakładać, że to jedyna przyczyna obecnego błędu. PR #378–382 pozostają osobnym zakresem. Audyt nie zmienia Android UI, manifestu, zależności ani danych użytkownika.

## 1. Upstream — przypięty kandydat

GitHub release maziyarpanahi/openmed v4.0.0, opublikowany 2026-11-27, commit `5b79cae5df6bc22b0fcdc799be480ee4ffc23c57`. Odczytano drzewo, docs/feature-map.md, android/openmedkit/build.gradle.kts i README. Potwierdzono obecność Android/Kotlin OpenMedKit (minSdk 26, compileSdk 35), ONNX, model catalog/cache, document intake, deidentification, REST, MCP, FHIR i OMOP. Aplikacja klienta minSdk 26/compileSdk 37 (zgodność minSdk nie dowodzi zgodności ABI/Gradle). README upstream zawiera niejednoznaczne informacje o publikacji kandydata; zweryfikować konkretne współrzędne i artefakt Maven, nie zakładać dostępności na podstawie tagu. Apache-2.0 SDK; osobna kontrola licencji wag, tokenizerów, słowników i zależności; brak testu wykonania i walidacji klinicznej w tym audycie. Język polski (pl) wymieniony w macierzy PII, nie oznacza potwierdzonej jakości klinicznej. Używać przypiętego SDK/API po testach, nie kopiować całego upstream. Źródła: https://github.com/maziyarpanahi/openmed/tree/5b79cae5df6bc22b0fcdc799be480ee4ffc23c57 ; https://github.com/maziyarpanahi/openmed/releases/tag/v4.0.0 .

## 2. Architektura docelowa — współdzielenie infrastruktury, izolacja kliniczna

- Jedna infrastruktura AI: LlmProvider.kt, AssistantToolRegistry.kt, AssistantTurnCoordinator.kt, istniejące ASR/TTS, ai/catalog/VerifiedAiModelCatalog.kt i ModelInstallationCoordinator.kt. OpenMed jako specjalistyczny adapter, nie drugi asystent ani automatyczny lekarz. Rozróżnić ekstrakcję/anonimizację od generowania LLM.
- Wspólny documentprocessing/DocumentProcessingEngine.kt i DocumentProcessingContracts.kt: OCR, warstwa PDF, pochodzenie; do OpenMed przekazywać tekst i pozycje, unikać podwójnego OCR. Zachować źródło, offsety Unicode, wersję, status zatwierdzenia.
- ClinicalVault osobno od MedicalHistoryRecords.kt (osobiste archiwum), FamilyHealthRecords.kt i InternationalMedicalCertificateStore.kt (odrębne zaszyfrowane magazyny). Nie utożsamiać prywatnej ewidencji z dokumentacją pacjentów. Nie automigrować; jawny import i kontrola uprawnień.
- NextcloudIntegration.kt zawiera klienta i kodowanie Tables, zaszyfrowane konto; reużyć transport/codec po sprawdzeniu wersji, NIE uprawnień automatycznie. Gateway egzekwuje ACL rekordów; 18 rejestrów to projekcje/indeksy, nie źródło pełnej dokumentacji bez weryfikacji. W razie braku ACL rekordów nie udostępniać bezpośrednio tabel pacjentów.
- BridgeConsentRegistry.kt i BridgeLocalEndpoint.kt dają wzorzec zgód, nie gotową zdalną usługę kliniczną. MCP i REST przez oddzielny autoryzowany gateway; nie rozszerzać generic Bridge o domyślny dostęp do pacjentów.
- AssistantHistoryStore.kt i AutomaticRecoveryStore.kt: nie kopiować treści klinicznej do zwykłej historii, logów, kopii, eksportów vCard, systemowego DocumentsProvider, widgetów, poczty, AutoPilot ani ChatGPT. Osobna polityka retencji i kopii. Domyślna odmowa; realne dane dopiero po ocenie prawnej i bezpieczeństwa.
- OFFLINE: wyłącznie lokalny zweryfikowany model, brak sieci. NEXTCLOUD: jawnie wybrany prywatny gateway. CHATGPT: osobna zgoda i weryfikacja uprawnień/warunków; początkowo tylko syntetyczne lub skutecznie zanonimizowane dane. HYBRID: jawne reguły i zakaz cichego fallbacku. Brak silnika = niedostępny, nie wynik symulowany.

```mermaid
flowchart TD
 A[Istniejący asystent AI] --> P[Polityka kliniczna i adapter OpenMed]
 B[Centrum medyczne Android] --> P
 O[Wspólny OCR i PDF] --> P
 P --> L[OpenMedKit offline]
 P --> G[Autoryzowany OpenMed Gateway]
 G --> E[Upstream REST i engine]
 G --> V[Wydzielony magazyn kliniczny]
 G --> T[Nextcloud Tables / Files z ACL]
 C[ChatGPT / MCP] --> G
 D[Nextcloud ExApp] --> G
 R[Wspólna infrastruktura rejestru modeli] --> L
```

## 3. Macierz 26 zadań OM

Strategia adapt/extend/new dotyczy proponowanego ponownego użycia, nie gotowego wdrożenia. Źródła upstream powyżej przypięte; ścieżki lokalne względem app/src/main/java/pl/gov/obywatel/android/. Dokładne modele, licencje per artefakt i testy pozostają w OM-001. Nie dublować kolejki AND, AI ani UI.

| ID | Strategia | Upstream / lokalny komponent | Powiązanie | Kryterium |
|---|---|---|---|---|
| OM-001 | adapt | docs/feature-map.md; android/openmedkit; openmed/service; openmed/mcp / AI catalog, OCR, Bridge, Nextcloud, local medical archives | — | Pin v4.0.0; verify artifact, model licenses and environment; build and record remaining gaps. |
| OM-002 | adapt | openmed/core/schemas/; openmed/service/ / LlmProvider.kt; DocumentProcessingContracts.kt; Bridge wire contracts | AND-20 | Clinical DTO and error/provenance contract; isolate from generic document and LLM contracts. |
| OM-003 | adapt | openmed/service/app.py; openmed/core/pipeline.py; Dockerfile / Existing Bridge is NOT a medical backend | AND-20 | Reuse upstream REST and engine; thin clinical policy gateway, no second inference backend. |
| OM-004 | adapt | openmed/service/auth.py; openmed/mcp/authorization_conformance.py / BridgeConsentRegistry.kt; encrypted stores | AND-12,16,20 | Clinical record ACL, role/tenant isolation, separate tokens and deny-by-default; negative tests. |
| OM-005 | adapt | skills/ask-openmed/SKILL.md; openmed/mcp/server.py / AssistantToolRegistry.kt; AutoPilot contract | AND-18,20 | Adapt upstream skills; verify private connector access; synthetic data only initially. |
| OM-006 | adapt | openmed/mcp/server.py; openmed/mcp/authorization_conformance.py / AssistantToolRegistry.kt; AssistantTurnCoordinator.kt | AND-20 | Read/write scopes separate; reject unapproved writes, PHI and prompt injection. |
| OM-007 | adapt | openmed/core/schemas/ / NextcloudIntegration.kt; NextcloudSettingsScreen.kt; NextcloudTablesCodecTest.kt | AND-18 | 18 logical registries through gateway, idempotent migrations, no direct uncontrolled table access. |
| OM-008 | new | openmed/core/pii.py (supporting component) / MedicalHistoryRecords.kt; FamilyHealthRecords.kt; InternationalMedicalCertificateStore.kt; encrypted stores | AND-03,12 | Separate clinical vault, ACL, retention, recovery; existing personal archives not automatically migrated. |
| OM-009 | adapt | Dockerfile; openmed/service/ / Nextcloud existing client; no verified ExApp | AND-18 | Separate ExApp panel; no fork of Tables; test deployment. |
| OM-010 | adapt | android/openmedkit / Existing settings/health navigation; PR #383 IntegrationFeatureStyle.kt | UI-02,03 | 12 tiles in secondary Centre; reuse style after #383 passes; no dashboard edits. |
| OM-011 | adapt | openmed/service/app.py; service client contract / Existing HTTPS and token handling in NextcloudIntegration.kt | AND-12,20 | Separate clinical API client, explicit modes; no reused Nextcloud credentials for unrelated service. |
| OM-012 | adapt | android/openmedkit/; ModelCatalog.kt; DocumentIntake.kt; ONNX runtime / documentprocessing/DocumentProcessingEngine.kt; contracts; OCR adapters | AND-06,17 | OCR once; map offsets/provenance; test ARM64, RAM, ABI conflicts and offline operation. |
| OM-013 | extend | openmed/clinical/ (extraction support only) / Biofeedback external project (not audited) | AND-15,18 | Measurement contract with units and provenance; no diagnosis; synthetic test. |
| OM-014 | extend | openmed/clinical/; clinical NER / Existing medical certificate/history screens | AND-05,06 | Drafts and rehab documentation, clinician review; validated contraindication sources. |
| OM-015 | extend | openmed/clinical/; NER (terminology only) / No verified dedicated module | — | Separate evidence levels, risks and conventional/complementary/traditional knowledge. |
| OM-016 | extend | openmed/clinical/relations/; clinical NER / ForeignPrescription.kt (document handling only) | AND-17 | Independent licensed drug/interaction evidence; unknown != safe. |
| OM-017 | adapt | openmed/core/pipeline.py; skills/ / MMM external project (not audited) | AND-18 | Education-only scope; no patient records, sources and citations. |
| OM-018 | adapt | openmed document intake and multimodal components / DocumentProcessingEngine.kt; Book Parser X external project (not audited) | AND-06,18 | Publication-only scope; preserve license and provenance. |
| OM-019 | adapt | docs/clinical/language-matrix.md; openmed/core/pii_i18n.py; openmed/eval/ / MlKitMedicalTranslationProvider.kt; MedicalTranslationLanguagesSettingsScreen.kt | AND-06,17 | Polish PII support is not clinical validation; synthetic gold corpus, predefined recall/precision gates. |
| OM-020 | adapt | android/openmedkit; openmed/service/ / LlmProvider execution modes; Bridge; Nextcloud client | AND-13,17,18,20 | Explicit local/remote modes; OFFLINE fail closed, no silent fallback, conflict and queue tests. |
| OM-021 | adapt | openmed/clinical/exporters/fhir/; openmed/clinical/exporters/omop/; openmed/interop/omop/ / Existing document JSON catalogs (not FHIR records) | AND-20 | Reuse upstream exporters, Polish profiles/terminologies and license validation; separate from generic documents. |
| OM-022 | adapt | models.jsonl; openmed/core/model_registry.py; Android ModelCatalog.kt / ai/catalog/AiModelCatalog.kt; VerifiedAiModelCatalog.kt; ModelInstallationCoordinator.kt | AND-17 | One artifact integrity/installation infrastructure; medical manifest namespace, separate clinical validation. |
| OM-023 | adapt | Dockerfile; Dockerfile.mcp; android/openmedkit/build.gradle.kts / Android build minSdk 26; existing CI | — | ARM64/x86 smoke and memory/energy benchmark, no automatic model download. |
| OM-024 | new | openmed/core/pii.py; openmed/core/policy.py (partial controls) / Existing personal medical stores, AssistantHistoryStore.kt and AutomaticRecoveryStore.kt | AND-01,02,03,12,20 | Separate clinical data governance, backups and history; scope DPIA, MDR/AI Act review, before real patient data. |
| OM-025 | adapt | openmed/eval/; upstream tests / DocumentProcessingEngineTest.kt; AssistantToolRegistryTest.kt; BridgeConsentRegistryTest.kt; Nextcloud tests | All relevant AND / UI | Clinical benchmark, redaction leakage, ACL, e2e synthetic, UI regression. |
| OM-026 | new | LICENSE; release and supply-chain docs / Existing CI and APK release process | UI-11,12 | Separate technical release from clinical authorization; SBOM, rollback, migration rehearsal. |

## 4. Integracja z roadmapą Androida i UI

- AND-01–06: dokumenty, SAF, PDF, druk, OCR; wykorzystać wspólne mechanizmy dopiero po kontroli dostępu. AND-03: provider_medical domyślnie odłączony od ClinicalVault; oddzielna polityka i zgoda na konkretny eksport.
- AND-07–11: kontakty, kalendarz, skróty, widżety i szybkie ustawienia; brak danych pacjenta na ekranie blokady i w systemowych metadanych. AND-12–16: uwierzytelnianie, klucze, zadania, credential/autofill, BLE i deep links; kliniczne operacje mają dodatkową kontrolę. AND-17: ASR/TTS w głównej kolejce AI, nie dublować. AND-18–20: Nextcloud, komunikacja, MCP/IPC; wspólne kontrakty transportu, osobna autoryzacja kliniczna.
- UI-02/03 z #383: IntegrationFeatureStyle.kt, karty, ilustracje i schematy; po pozytywnych testach wyodrębnić komponenty neutralne domenowo (bez stałego statusu AndroidIntegrationPlan.status). Reużyć w OpenMed bez kopiowania. UI-05–12: migracja starszych ekranów, motywy, TalkBack, testy; ekran główny i podglądy legitymacji poza zakresem.
- Centrum medyczne: istniejąca nawigacja Więcej → Centrum medyczne lub pod istniejącym działem zdrowia po audycie tras. 12 osobnych kafelków: analiza kliniczna, pacjenci, skanowanie/OCR, farmakologia, fizjoterapia, biofeedback, medycyna integracyjna, wiedza medyczna, dokumentacja, Tables, prywatność, modele AI. Każdy prowadzi do własnej strony „W przygotowaniu” do czasu aktywacji; dotychczasowe funkcje medyczne bez zmian. Nie dodawać kafelków do domyślnego dashboardu. 12 kafelków nie oznacza 12 gotowych silników.

## 5. Kolejność wdrażania / minimalny pionowy przepływ

1. **AI nadal pierwsze:** wspólne modele, ASR/TTS, asystent, bezpieczeństwo narzędzi. OM-001/002/019/022/024 planować wraz z AI jako audyt i kontrakty, bez instalowania modelu w ciemno. P0 prywatności od początku (nie czekać do wersji 0.17).
2. Osobny PR naprawy #383: ustalić rzeczywiste błędy testów, zachować testy referencyjne bez osłabiania, scalić po CI. Rozdzielić opcjonalny UI od funkcji Android odłożonych po AI. Audyt OpenMed niezależny od #383.
3. OM-003/004/008: upstream engine + gateway + polityka i magazyn, wyłącznie dane syntetyczne. Pierwszy przepływ: syntetyczny tekst → lokalna ekstrakcja/anonimizacja → podgląd encji z pochodzeniem → zatwierdzenie. Bez diagnozy, ordynacji, automatycznego zapisu lub integracji pacjentów.
4. OM-010/011/012/020: moduł Android, 12 ekranów, OFFLINE jako pierwszy tryb; sprawdzenie urządzenia i jakości PL. Zastosować wspólne UI po #383; nie opóźniać AI przez AND-01–20.
5. OM-007/009/005/006: prywatny gateway/Nextcloud Tables/ExApp, potem MCP. Nie wymagać pełnych 18 rejestrów do pierwszej analizy syntetycznej.
6. OM-013–018/021: rozszerzenia domenowe po walidacji, niezależne adaptery Biofeedback, MMM, Book Parser X. OM-023/025/026: benchmark ARM64/x86, CI, przegląd kliniczny, prawny i wydanie techniczne.

## 6. Krytyczne bramki i ryzyka

- Licencje artefaktów/modeli, dostępność publikacji OpenMedKit, konflikty ONNX/NDK i rozmiar APK; benchmark fizycznego telefonu/tabletu; rollback i SBOM. Nie dodawać wag do APK na zapas.
- Zgoda na transfer, szyfrowanie, odseparowanie kluczy, audyt bez PHI, ACL per rekord, usuwanie i retencja; test prompt injection, SSRF, IDOR, wycieku przez OCR/obraz/metadata, błąd anonimizacji. Nie mylić pseudonimizacji z anonimizacją.
- NER/NLI nie zastępują diagnozy ani bazy interakcji. Farmakologia: wiarygodne źródła z licencją, datą i kontekstem; brak danych = niezweryfikowane. Weryfikacja specjalisty i walidacja PL przed zastosowaniem klinicznym.
- Ocena prawna: podstawa i role RODO, ewentualna DPIA, MDR/AI Act w zależności od przeznaczenia; brak twierdzenia o certyfikacji. Nie udostępniać danych rzeczywistych bez przejścia bramek.
- Nie tworzyć osobnego repozytorium, Issues, harmonogramu ani wdrożenia w ramach tego audytu. Zachować istniejące 26 OM, 20 AND i 372 podzadania bez mnożenia duplikatów.

## 7. Decyzje do realizacji

Zatwierdzić ten dokument jako ADR konsolidacji. Pierwszy techniczny PR po audycie: kontrakty bez danych rzeczywistych, neutralny komponent UI, testy izolacji, sprawdzenie dystrybucji OpenMedKit i modelu PL na urządzeniu. Nie scalać funkcji bez CI; nie włączać niezweryfikowanego silnika. Ten PR zawiera tylko audyt i maszynową macierz, nie implementację.
