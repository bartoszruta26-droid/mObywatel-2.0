<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Integracje międzynarodowe — niezależna kolejka prac

Data audytu: 2026-12-14. Repozytorium: mObywatel-2.0. Status: plan, nie zaimplementowano ani nie uruchomiono integracji. Issues wyłączone (HTTP 410), dlatego kolejka jest zapisana w repozytorium.

## Stan techniczny

- main: app/build.gradle.kts: minSdk 26, targetSdk 35, compileSdk 37, Java/Kotlin JVM 17, Compose; moduły app, pades-validator, pades-android, ppocr-sdk.
- LICENSE: EUPL-1.2, poszczególne pliki posiadają odrębne SPDX; istnieją LICENSES/ i REUSE.toml. Nie rel licencjonować cudzego kodu bez podstawy.
- Istniejące komponenty: OwdCredentialVerifier.kt, OwdSchemaRegistry.kt, OwdTransport.kt, OwdQrFrames.kt, FamilyHealthRecords.kt, InternationalMedicalCertificateStore.kt, ai/assistant/domain/LlmProvider.kt, AssistantTurnCoordinator.kt, LlamaCppProvider.kt, NextcloudIntegration.kt, OfficialDocumentCatalog.kt, InternationalDocumentWorkflow.kt, DocumentCatalogUpdates.kt. Istnieją JSON un_credentials_dossier, who_public_health_report i ohchr_special_procedures_submission; nie tworzyć duplikatów.
- Otwarty PR #882: EUDI/Multipaz — koordynować prace portfela. Odczyt otwartych pozycji: 5; przeszukanie ostatnich 100 zamkniętych tytułów nie znalazło dokładnych pokryć. Nie jest to pełny audyt wszystkich historycznych PR.

## Architektura i zasady

Proponowane niezależne pakiety robocze pod `pl.gov.obywatel.android.integration.international` (ścieżki poniżej to logiczne zakresy, nie istniejące pliki). Każdy adapter rozwijać w oddzielnym PR, bez równoległej edycji wspólnych ekranów lub katalogu; podczas integracji UI przeprowadzić odrębny przegląd. Interfejsy zastępować mockami, nie uzależniać testów od wdrożenia innych adapterów. P0 = audyt/blokada, P1 = pierwsza implementacja, P2 = rozszerzenie. Zadanie gotowe do analizy nie oznacza uprawnienia do produkcji.

Wspólne kryteria akceptacji: przypięte wersje i licencje przechodnie (SPDX/NOTICE/SBOM); brak sekretów, danych rzeczywistych i wrażliwych logów; funkcje sieciowe wyłączone domyślnie; jawne pochodzenie i zgoda na transfer; testy jednostkowe/JVM oraz kompilacja Android; brak modyfikacji istniejących testów w celu obejścia błędów; bez niepotwierdzonej afiliacji instytucjonalnej. Weryfikacja odróżnia podpis od zaufania wystawcy. Dokumenty urzędowe tylko od uprawnionych wystawców. Prawo użycia API nie oznacza prawa redystrybucji danych.

## Kolejka zadań [CODE]

### [CODE] UN01 — Inji — biblioteki i zgodność

- [ ] Status: do wykonania; priorytet P0.
- Zakres: `inji/audit`.
- Źródła: https://github.com/inji ; https://github.com/inji/vc-verifier ; https://github.com/inji/secure-keystore ; https://github.com/inji/tuvali.
- Zadanie: Sprawdzić tagi, POM, Gradle, ABI, minSdk 26, JVM17, transitive licenses, konflikt kryptografii i relację z PR #882; nie dodawać całego React Native. MPL-2.0 w głównych modułach, Tuvali MIT; potwierdzić licencję każdego artefaktu.
- Akceptacja: Raport wersji i SBOM, kompilacja izolowanego spike, decyzja o każdej bibliotece; brak zmian w głównym portfelu.

### [CODE] UN02 — Inji — import i weryfikacja VC

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `inji/verification`.
- Źródła: https://github.com/inji/vc-verifier.
- Zadanie: Adapter autentycznych poświadczeń VC i mapowanie pochodzenia do istniejącego OwdCredentialVerifier.kt/OwdSchemaRegistry.kt; koordynacja z PR #882. Oddzielić wynik kryptograficzny od zaufania instytucjonalnego.
- Akceptacja: Syntetyczne próbki: prawidłowy podpis wystawcy testowego, nieznany wystawca, wygaśnięcie, zmieniona treść; fail closed; nie promować lokalnych deklaracji do urzędowych.

### [CODE] UN03 — Inji — ocena interoperacyjności transportu

- [ ] Status: do wykonania; priorytet P2.
- Zakres: `inji/transport`.
- Źródła: https://github.com/inji/tuvali ; https://github.com/inji/inji-wallet.
- Zadanie: Izolowany prototyp odbioru danych VC z autoryzowanego testowego portfela, bez zmiany OwdTransport.kt i OwdQrFrames.kt; przeanalizować BLE i uprawnienia API 26/31+.
- Akceptacja: Testy odmowy uprawnień, anulowania, limitu rozmiaru, błędnej ramki, braku sieci; zgoda przed udostępnieniem; żadnych danych rzeczywistych.

### [CODE] UN04 — GENIE.AI — klient RAG

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `genie/client`.
- Źródła: https://opensource.unicc.org/un/itu/genie-ai ; https://genie-ai-7e342b.opensource.unicc.org/docs/core/project-overview/.
- Zadanie: Apache-2.0 kodu. Adapter do udokumentowanego endpointu własnego serwera; LlmProvider.kt i AssistantTurnCoordinator.kt jako punkty integracji. OIDC według dokumentacji; domyślnie wyłączony.
- Akceptacja: Testy kontraktowe na mocku: timeout, 401, anulowanie, źródła odpowiedzi; lokalny Qwen bez regresji; brak sekretów w APK.

### [CODE] UN05 — GENIE.AI — kontrola prywatności i źródeł

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `genie/policy`.
- Źródła: https://genie-ai-7e342b.opensource.unicc.org/docs/get-started/welcome/.
- Zadanie: Niezależna polityka przed wysłaniem zapytań/dokumentów; osobne licencje modeli, embeddingów i danych; źródła RAG jako niezaufane dane. Nextcloud tylko przez świadomy wybór użytkownika.
- Akceptacja: Testy: brak zgody blokuje transfer, redakcja logów, treść źródła nie uruchamia narzędzi, błędne cytowania oznaczone; brak wysyłania danych medycznych domyślnie.

### [CODE] UN06 — GovStack — katalog usług

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `govstack/catalog`.
- Źródła: https://specs.govstack.global/ ; https://govstack.global/software/.
- Zadanie: Apache-2.0 opublikowanych specyfikacji, licencje konkretnych implementacji oddzielnie. Niezależny model metadanych usług oraz ich dostępności; wykorzystać OfficialDocumentCatalog.kt/InternationalDocumentWorkflow.kt po przeglądzie.
- Akceptacja: Mock usług, walidacja wersji i pól, informacja o operatorze; brak sugerowania autoryzacji lub automatycznego składania wniosków.

### [CODE] UN07 — GovStack — klient kontraktów OpenAPI

- [ ] Status: do wykonania; priorytet P2.
- Zakres: `govstack/contracts`.
- Źródła: https://github.com/GovStackWorkingGroup/specifications.
- Zadanie: Wybrać stabilne wydanie OpenAPI jednego bloku, przygotować adapter odczytu do sandboxa; nie kopiować kodu niezweryfikowanej licencji.
- Akceptacja: Test 401/403/429, błędnego kontraktu, timeout, anulowania; brak aktywacji produkcyjnej bez konfiguracji uprawnionego operatora.

### [CODE] UN08 — OpenSRP — ocena Android FHIR SDK

- [ ] Status: do wykonania; priorytet P0.
- Zakres: `fhir/audit`.
- Źródła: https://github.com/OpenSRP/fhircore ; https://github.com/google/android-fhir.
- Zadanie: OpenSRP Apache-2.0, minSdk 26. Sprawdzić Android FHIR SDK, HAPI, Room, JVM17, Kotlin/AGP, FHIR R4 i zależności przechodnie; nie klonować aplikacji FHIR Core w całości.
- Akceptacja: Izolowany build spike i SBOM, zestawienie rozmiaru APK i zgodności z API 26, decyzja o minimalnym SDK bez podwyższania minSdk.

### [CODE] UN09 — OpenSRP — prywatne archiwum FHIR R4

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `fhir/archive`.
- Źródła: https://github.com/OpenSRP/fhircore.
- Zadanie: Adapter import/eksport Patient, Immunization, Observation na danych syntetycznych. Punkty integracji FamilyHealthRecords.kt i InternationalMedicalCertificateStore.kt. Lokalna dokumentacja pozostaje zaszyfrowana.
- Akceptacja: Round-trip, niepoprawne zasoby, brak utraty pól, brak automatycznej synchronizacji; oznaczenie źródła; brak automatycznej diagnozy.

### [CODE] UN10 — WHO SMART Trust — walidacja profili zdrowotnych

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `smarttrust/profiles`.
- Źródła: https://smart.who.int/trust/ ; https://smart.who.int/trust/license.html.
- Zadanie: Przewodnik CC BY 3.0 IGO, oparty na FHIR R5 (nie utożsamiać z archiwum R4). Adapter walidacji schematu i odczytu podpisanych certyfikatów wyłącznie na syntetycznych lub dopuszczonych próbkach.
- Akceptacja: Testy zgodności profilu, niepoprawnego formatu, wersji i nieznanego typu; brak wystawiania dokumentów WHO lub kopiowania ich wzorów.

### [CODE] UN11 — WHO GDHCN — kwalifikowalność i weryfikacja zaufania

- [ ] Status: do wykonania; priorytet P0.
- Zakres: `smarttrust/access`.
- Źródła: https://smart.who.int/trust/concepts.html ; https://smart.who.int/trust/concepts_onboarding.html.
- Zadanie: Przygotować dokumentację formalnego onboardingu uczestnika i izolowany test weryfikacji z wykorzystaniem testowych kluczy; ustalić warunki uprawnionego dostępu. Żadnego kontaktu z produkcją.
- Akceptacja: Próbki zaufane i niezaufane, certyfikat wygasły, brak statusu zaufania, fail closed. Produkcja zablokowana do formalnej akceptacji; dane pacjentów nie trafiają do sieci.

### [CODE] UN12 — WHO ICD-11 — wyszukiwarka kodów

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `classifications/icd11`.
- Źródła: https://icd.who.int/icdapi/ ; https://icd.who.int/docs/icd-api/license/.
- Zadanie: CC BY-ND 3.0 IGO; klient wyszukiwania z wersją wydania, URI, kodem, oficjalną etykietą i źródłem. Dostęp po rejestracji, sekret wyłącznie na zatwierdzonym backendzie; bez danych pacjenta.
- Akceptacja: Mock 401/429, offline, brak wyników, zmiana wersji; zachowanie oryginalnej treści, atrybucji. Brak własnych tłumaczeń/mapowań bez właściwej zgody.

### [CODE] UN13 — WHO ICF — wyszukiwarka funkcjonowania

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `classifications/icf`.
- Źródła: https://www.who.int/standards/classifications/icf ; https://www.who.int/standards/classifications/who-fic-interoperability-hub.
- Zadanie: Sprawdzić bieżącą dostępność oficjalnych danych/API ICF i licencję klasyfikacji. Oddzielny model kodu i kwalifikatora funkcjonowania; wykorzystanie w rehabilitacji.
- Akceptacja: Mock i oficjalnie dopuszczone próbki, wersja, źródło, brak nieuprawnionego tłumaczenia; brak automatycznego wnioskowania klinicznego lub danych identyfikujących w zapytaniach.

### [CODE] UN14 — UN Digital Library — katalog odsyłaczy i źródeł

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `unlibrary/catalog`.
- Źródła: https://digitallibrary.un.org/ ; https://digitallibrary.un.org/pages/?ln=en&page=tos.
- Zadanie: Warunki zabraniają automatycznego pobierania i scrapingu bez zgody biblioteki. Model lokalnych zakładek i ręcznego importu dozwolonych metadanych, odsyłacze do oficjalnych źródeł; bez indeksowania zbioru.
- Akceptacja: Test błędnych i poprawnych metadanych, duplikatu, języka, źródła i daty; brak automatycznego pobierania; dozwolone API/import dopiero po uzyskaniu zgody.

### [CODE] UN15 — ODS — odsyłacze do aktów ONZ

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `ods/links`.
- Źródła: https://documents.un.org/ ; https://docs.un.org/en/.
- Zadanie: Obsługa symbolu dokumentu i oficjalnych odsyłaczy UNDOCS/EZ-Link, lokalne zakładki, wersja językowa. Bez masowego pobierania lub przejmowania wzorów dokumentów.
- Akceptacja: Test poprawnego symbolu, nieprawidłowego wejścia, języka, bezpiecznego otwarcia w przeglądarce; brak zapytań o dostęp zastrzeżony.

### [CODE] UN16 — UNTERM — terminologia wielojęzyczna

- [ ] Status: do wykonania; priorytet P2.
- Zakres: `unterm/glossary`.
- Źródła: https://unterm.un.org/unterm2/about.
- Zadanie: Sześć oficjalnych języków ONZ; warunki ONZ, brak potwierdzonego publicznego API do integracji. Lokalny model zakładek terminologicznych i odsyłacze do portalu, adapter mock do ewentualnego zatwierdzonego API.
- Akceptacja: Test wielojęzyczności, źródła i odnośnika; polskie terminy użytkownika nie są przedstawiane jako oficjalne tłumaczenia ONZ. Brak masowego kopiowania.

### [CODE] UN17 — UNHCR HELP — informacje migracyjne

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `unhcr/help`.
- Źródła: https://help.unhcr.org/poland/pl/ ; https://www.unhcr.org/contact-us/terms-and-conditions-use/.
- Zadanie: Katalog oficjalnych odsyłaczy i języków dla migrantów, uchodźców i osób bezpaństwowych. Treści chronione, bez kopiowania całej bazy; nie używać emblematu jako własnego.
- Akceptacja: Test lokalizacji/języka, bezpiecznego otwarcia, braku sieci i daty aktualizacji. Nie sugerować, że aplikacja jest UNHCR lub sama nadaje status.

### [CODE] UN18 — UNHCR Refugee Data — statystyki

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `unhcr/statistics`.
- Źródła: https://refugeedata.unhcr.org/en/documentation/technical-reference/api/ ; https://www.unhcr.org/terms-use-datasets.
- Zadanie: CC BY 4.0 z dodatkowymi warunkami; klient publicznego API v0 z agregatami, filtrami kraju/roku oraz atrybucją UNHCR i źródłem.
- Akceptacja: Testy mock: paginacja, limit, brak wyników, schemat, data aktualizacji; żadnych rekordów indywidualnych, profilowania lub danych identyfikacyjnych.

### [CODE] UN19 — OHCHR UHRI — zalecenia praw człowieka

- [ ] Status: do wykonania; priorytet P1.
- Zakres: `ohchr/uhri`.
- Źródła: https://uhri.ohchr.org/_next/our-data-api ; https://uhri.ohchr.org/en/terms-of-usage.
- Zadanie: Dataset JSON/Excel publicznie udostępniany; API po kontakcie uhrisupport@ohchr.org. Import dozwolonego pliku lokalnego i filtrowanie kraju, mechanizmu, tematu, daty; zachować oryginał i źródło.
- Akceptacja: Test nieznanego schematu, wersji, filtrowania, duplikatów, cytowań; aktualizacja API dopiero po uzyskaniu dokumentacji i warunków; nie przedstawiać rekomendacji jako wyroków.

### [CODE] UN20 — UN Digital ID — dostęp i interoperacyjność

- [ ] Status: do wykonania; priorytet P0.
- Zakres: `undigitalid/access`.
- Źródła: https://www.unicc.org/un-digital-id/ ; https://un-two-zero.network/contents/un-digital-id-a-unique-staff-identifier-to-reduce-data-fragmentation/.
- Zadanie: System przeznaczony dla uprawnionego personelu ONZ. Brak potwierdzonej licencji publicznego kodu i publicznego API. Przygotować ADR z pytaniami do UNICC, katalog oficjalnych odsyłaczy oraz wyłączony adapter kontraktowy na syntetycznych danych (bez naśladowania dokumentu, emblematu lub protokołu, którego nie udokumentowano).
- Akceptacja: Test braku konfiguracji, niedostępności i braku autoryzacji. Nie wydawać UN Digital ID, nie generować jego wzorów ani nie sugerować uznania przez ONZ; integracja produkcyjna wyłącznie po formalnym uprawnieniu i dostępie do oficjalnej dokumentacji.

## Plan integracji

Uruchomić równolegle niezależne audyty UN01, UN08, UN11, UN20 i prace publicznych odsyłaczy UN14–UN17. Pozostałe adaptery można opracować na mockach równolegle; dobór realnej biblioteki i włączenie produkcji po właściwych bramkach. Wersje zależności i uprawnienia pozostają do potwierdzenia przed wdrożeniem. Nie obniżać zabezpieczeń ani nie zmieniać ustawień repozytorium.
