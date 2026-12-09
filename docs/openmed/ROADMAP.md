<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# OpenMed Clinical AI — lista prac

Data: 2026-12-09. Wszystkie zadania: **planowane**. P0 = bramka bezpieczeństwa/niezbędna zależność, P1 = podstawowa funkcja, P2 = rozszerzenie. Numeracja wersji dotyczy projektu OpenMed, nie wersji APK.

Architektura i granice: [ARCHITECTURE_AUDIT.md](ARCHITECTURE_AUDIT.md). Kolejność między modułami i bieżące blokady: [nadrzędna lista prac](../roadmaps/master-development-roadmap.md). Audyt spójności z 2026-12-09: [raport](../audits/work-plan-audit-2026-12-09.md).

Przed implementacją sprawdzić istniejące PR i zadania, nie dublować prac. P0 bezpieczeństwa obowiązują również w fazach wcześniejszych. Każde zadanie realizować w małych PR z testami; nie scalać niezweryfikowanego kodu. Nie uruchamiać harmonogramu ani wdrożenia bez osobnego polecenia. Nie zapisywać danych medycznych i sekretów w repozytorium publicznym.

| ID | Wersja | Priorytet | Zadanie | Status |
|---|---|---|---|---|
| OM-001 | 0.1 | P0 | Audyt kodu, upstream i infrastruktury | Planowane |
| OM-002 | 0.1 | P0 | Kontrakty i granice | Planowane |
| OM-003 | 0.2 | P0 | Gateway i silnik | Planowane |
| OM-004 | 0.2 | P0 | Uwierzytelnianie i izolacja | Planowane |
| OM-005 | 0.3 | P1 | Wtyczka ChatGPT/Codex | Planowane |
| OM-006 | 0.3 | P0 | Bezpieczne narzędzia MCP | Planowane |
| OM-007 | 0.4 | P1 | Adapter Nextcloud Tables | Planowane |
| OM-008 | 0.4 | P0 | Magazyn kliniczny i Files | Planowane |
| OM-009 | 0.5 | P1 | Nextcloud ExApp | Planowane |
| OM-010 | 0.6 | P1 | Centrum medyczne Android | Planowane |
| OM-011 | 0.6 | P1 | Klient Android REST | Planowane |
| OM-012 | 0.7 | P1 | ONNX i OCR offline | Planowane |
| OM-013 | 0.8 | P2 | Biofeedback | Planowane |
| OM-014 | 0.9 | P2 | Fizjoterapia i masaż | Planowane |
| OM-015 | 0.10 | P2 | Medycyna integracyjna | Planowane |
| OM-016 | 0.10 | P1 | Farmakologia i wiedza | Planowane |
| OM-017 | 0.11 | P2 | Magic Moodle Course Maker | Planowane |
| OM-018 | 0.12 | P2 | Book Parser X | Planowane |
| OM-019 | 0.13 | P1 | Język polski | Planowane |
| OM-020 | 0.14 | P1 | Tryby OFFLINE/NEXTCLOUD/CHATGPT/HYBRID | Planowane |
| OM-021 | 0.15 | P2 | FHIR, OMOP, klasyfikacje | Planowane |
| OM-022 | 0.16 | P1 | Rejestr modeli i aktualizacje | Planowane |
| OM-023 | 0.16 | P1 | Wdrożenie ARM64/x86 | Planowane |
| OM-024 | 0.17 | P0 | Prywatność i zgodność | Planowane |
| OM-025 | 0.18 | P0 | Testy integracyjne i walidacja | Planowane |
| OM-026 | 1.0 | P0 | Stabilne wydanie techniczne | Planowane |

## Zasada wykonawcza upstream-first

Dla wszystkich OM-001–OM-026 obowiązuje pierwszeństwo wykorzystania [maziyarpanahi/openmed](https://github.com/maziyarpanahi/openmed). Przed rozpoczęciem zadania sprawdzić dostępność komponentu w przypiętej wersji, kod, testy, licencje i zgodność; wybrać reuse → adapt → extend → new, a brak dostępu lub kompatybilności oznaczyć blocked. Każdy PR musi dokumentować źródło, SHA/tag, sposób wykorzystania, powody odstępstw i wynik testów. Szczegóły w audycie architektury. Wymogi bezpieczeństwa i kryteria akceptacji pozostają bez zmian.

## Kryteria akceptacji

### OM-001 — Audyt kodu, upstream i infrastruktury
- [ ] Upstream-first: Zidentyfikować rzeczywiste pliki, moduły i API upstream; macierz reuse/adapt/extend/new/blocked dla wszystkich 26 zadań.
- [ ] Zlokalizować moduły Android/Nextcloud Tables, sprawdzić wersje API, licencje i dostępność MCP, zinwentaryzować istniejące PR.
- [ ] Kryterium: Raport ze ścieżkami, przypiętym SHA OpenMed, wersjami, macierzą licencji i listą braków.

### OM-002 — Kontrakty i granice
- [ ] Upstream-first: Porównać schematy OpenMed i istniejące API przed definiowaniem własnych kontraktów.
- [ ] ADR, OpenAPI v1, JSON Schema, statusy jobów, model błędów, identyfikatory i polityka dostępu.
- [ ] Kryterium: Walidacja schematów i testy kontraktowe; brak danych rzeczywistych.

### OM-003 — Gateway i silnik
- [ ] Upstream-first: Użyć biblioteki i pipeline OpenMed zamiast budować drugi silnik; adapter dla braków.
- [ ] Utworzyć osobny backend, adapter OpenMed, health/readiness, kolejkę, limity, idempotencję.
- [ ] Kryterium: Test syntetyczny od zgłoszenia do wyniku; brak udawanych wyników.

### OM-004 — Uwierzytelnianie i izolacja
- [ ] Upstream-first: Sprawdzić zabezpieczenia upstream; brakujące kontrole wdrożyć w gateway.
- [ ] TLS, tokeny ograniczone zakresem, ACL rekordów, deny-by-default, bezpieczne logi.
- [ ] Kryterium: Testy 401/403, IDOR, limitów i braku treści klinicznej w logach.

### OM-005 — Wtyczka ChatGPT/Codex
- [ ] Upstream-first: Adaptować istniejące skills, przykłady i serwer MCP OpenMed, jeśli zgodne.
- [ ] Manifest, skills, obsługa statusu i ekstrakcji; sprawdzić rzeczywiste uprawnienia konta i transport MCP.
- [ ] Kryterium: Prywatna instalacja testowa; jawny status dostępności narzędzi; syntetyczny test end-to-end.

### OM-006 — Bezpieczne narzędzia MCP
- [ ] Upstream-first: Ponownie wykorzystać zweryfikowane definicje narzędzi MCP, dodać brakujące kontrole.
- [ ] Odczyt i zapis oddzielnie; walidacja argumentów, potwierdzanie zapisu, obrona przed prompt injection.
- [ ] Kryterium: Nieautoryzowany zapis odrzucony; brak przekazywania identyfikowalnych danych.

### OM-007 — Adapter Nextcloud Tables
- [ ] Upstream-first: Mapować struktury wyników OpenMed do Tables; korzystać z istniejącego klienta Tables.
- [ ] Wykorzystać istniejącego klienta, sprawdzić API i ACL, tworzyć 18 rejestrów z dokumentu audytu migracjami.
- [ ] Kryterium: Idempotentna migracja, test na środowisku testowym i rollback.

### OM-008 — Magazyn kliniczny i Files
- [ ] Upstream-first: Użyć zweryfikowanej ekstrakcji/anonimizacji OpenMed, nie zastępować nią ACL.
- [ ] Oddzielić dokumenty oraz identyfikację pacjentów; uprawnienia, szyfrowanie i retencja.
- [ ] Kryterium: Brak wycieku pomiędzy użytkownikami; test dostępu i retencji.

### OM-009 — Nextcloud ExApp
- [ ] Upstream-first: Uruchamiać oryginalny silnik w ExApp lub osobnej usłudze; adaptować konfigurację wdrożeniową.
- [ ] Panel OpenMed, rejestracja AppAPI, konfiguracja gateway, widoki i kolejka.
- [ ] Kryterium: Instalacja/odinstalowanie w testowym Nextcloud; bez modyfikacji Tables.

### OM-010 — Centrum medyczne Android
- [ ] Upstream-first: Wykorzystać przykłady mobilne i OpenMedKit, zachować istniejący styl klienta.
- [ ] 12 kafelków według audytu; zachować główny ekran, nawigację, styl i dostępność; nieaktywne funkcje oznaczyć W przygotowaniu.
- [ ] Kryterium: Test nawigacji każdego kafelka; regresja ekranu głównego.

### OM-011 — Klient Android REST
- [ ] Upstream-first: Adaptować zweryfikowany kontrakt API OpenMed za fasadą gateway.
- [ ] Status, analizy, błędy, anulowanie, Android Keystore i jawny wybór serwera.
- [ ] Kryterium: Testy klienta na mocku i gateway; brak sekretów w APK.

### OM-012 — ONNX i OCR offline
- [ ] Upstream-first: Preferować gotowe biblioteki, modele i przykłady Android/ONNX/OpenMedKit.
- [ ] Sprawdzić OpenMedKit, ARM64, ekstrakcję i anonimizację lokalną; rejestr licencji modeli.
- [ ] Kryterium: Benchmark pamięci/czasu/baterii i test w trybie samolotowym.

### OM-013 — Biofeedback
- [ ] Upstream-first: Wykorzystać dostępne modele ekstrakcji terminologii, stworzyć adapter pomiarów.
- [ ] Adapter pomiarów, jednostek, metadanych i pochodzenia; ograniczenie uprawnień.
- [ ] Kryterium: Test syntetyczny importu; bez automatycznego rozpoznania.

### OM-014 — Fizjoterapia i masaż
- [ ] Upstream-first: Wykorzystać zweryfikowane modele NLP/NER i dodać domenowe źródła.
- [ ] Szablony rehabilitacji, przeciwwskazania, szkice dokumentacji; źródła i zatwierdzenie.
- [ ] Kryterium: Przegląd specjalisty; oznaczenie niepewności i ograniczeń.

### OM-015 — Medycyna integracyjna
- [ ] Upstream-first: Sprawdzić przydatność modeli upstream, rozszerzyć jedynie po walidacji.
- [ ] Rozdzielić metody konwencjonalne, tradycyjne, komplementarne; dowody i ryzyko.
- [ ] Kryterium: Każdy wpis ma źródło, poziom dowodów, ostrzeżenia; brak niezweryfikowanych zaleceń.

### OM-016 — Farmakologia i wiedza
- [ ] Upstream-first: Wykorzystać modele encji lekowych, nie traktować NER jako bazy interakcji.
- [ ] Dane o lekach/interakcjach z licencjonowanych wiarygodnych źródeł; wersjonowanie.
- [ ] Kryterium: Testy znanych interakcji i nieznanych danych; brak fałszywego zapewnienia bezpieczeństwa.

### OM-017 — Magic Moodle Course Maker
- [ ] Upstream-first: Współdzielić pipeline OpenMed; dodać adapter edukacyjny.
- [ ] Wspólny silnik do materiałów dydaktycznych, niezależne uprawnienia.
- [ ] Kryterium: Eksport materiału z cytowaniami bez danych pacjentów.

### OM-018 — Book Parser X
- [ ] Upstream-first: Wykorzystać istniejącą ekstrakcję dokumentów i encji, jeśli dostępna.
- [ ] Ekstrakcja pojęć i źródeł z publikacji z poszanowaniem licencji.
- [ ] Kryterium: Test na dozwolonych dokumentach; zachowanie pochodzenia.

### OM-019 — Język polski
- [ ] Upstream-first: Przetestować dostępne modele wielojęzyczne OpenMed przed trenowaniem nowych.
- [ ] Korpus syntetyczny lub legalnie udostępniony, polskie jednostki i skróty; NER i anonimizacja.
- [ ] Kryterium: Raport precision/recall/F1 per typ encji; progi ustalone przed testem; analiza błędów.

### OM-020 — Tryby OFFLINE/NEXTCLOUD/CHATGPT/HYBRID
- [ ] Upstream-first: Wspólny backend OpenMed i zweryfikowane lokalne modele; brak cichego fallbacku.
- [ ] Jawna polityka wyboru silnika, kolejka offline, synchronizacja, konflikty i zgody.
- [ ] Kryterium: Test utraty sieci, konfliktu i zakazu cichego transferu do chmury.

### OM-021 — FHIR, OMOP, klasyfikacje
- [ ] Upstream-first: Sprawdzić istniejące mapowania/formaty upstream; brakujące walidować osobno.
- [ ] Mapowania wersjonowane, warunki licencji, rozróżnienie kodu sugerowanego i zatwierdzonego.
- [ ] Kryterium: Walidacja na syntetycznych zasobach i testy mapowania.

### OM-022 — Rejestr modeli i aktualizacje
- [ ] Upstream-first: Wykorzystać katalog modeli i mechanizmy ładowania, jeśli dostępne; pinning i licencje.
- [ ] Pinning, sumy kontrolne, licencje, wersje, rollback, SBOM.
- [ ] Kryterium: Test odrzucenia modelu o błędnej sumie i przywrócenia wersji.

### OM-023 — Wdrożenie ARM64/x86
- [ ] Upstream-first: Adaptować gotowe konfiguracje kontenerów i wdrożeń upstream, testować architektury.
- [ ] Docker/ExApp, konfiguracja bez sekretów, benchmark Pi i x86, kopie zapasowe.
- [ ] Kryterium: Smoke test obu architektur w miarę dostępności; raport zasobów i odtworzenia.

### OM-024 — Prywatność i zgodność
- [ ] Upstream-first: Sprawdzić mechanizmy prywatności upstream i dołożyć własne zabezpieczenia; nie zakładać zgodności.
- [ ] DPIA jeśli wymagana, podstawa prawna, model zagrożeń, analiza MDR/AI Act, retencja, uprawnienia i dokumentacja.
- [ ] Kryterium: Przegląd prawny i bezpieczeństwa przed użyciem rzeczywistych danych; brak automatycznego dopuszczenia klinicznego.

### OM-025 — Testy integracyjne i walidacja
- [ ] Upstream-first: Ponownie wykorzystać testy i przykłady upstream, dodać integracyjne i polskojęzyczne.
- [ ] E2E Android/Nextcloud/MCP, testy wydajności, jakości, anonimizacji, regresji i bezpieczeństwa.
- [ ] Kryterium: Raport CI i ocena specjalisty; jawne braki, kryteria go/no-go.

### OM-026 — Stabilne wydanie techniczne
- [ ] Upstream-first: Udokumentować wersję upstream, zmiany, licencje, aktualizacje i rollback.
- [ ] Dokumentacja instalacji i użytkowania, migracje, rollback, release notes, lista ograniczeń.
- [ ] Kryterium: Wszystkie P0 zamknięte po dowodach; wydanie techniczne nie oznacza dopuszczenia medycznego.

## Pierwszy pionowy przepływ MVP

### Najpierw lokalny przepływ — MASTER-05

OM-001/002 oraz niezbędne części OM-019/022/024 → lokalny interfejs OM-010 → offline OM-012 → podzakres OFFLINE OM-020. Współdzielić katalog modeli, OCR i mechanizmy prywatności. Pierwszy test wykorzystuje wyłącznie tekst syntetyczny i potwierdzony lokalny model.

Ten odbiór nie wymaga gateway ani OM-011. Nie zamyka całych OM-020, OM-022 lub OM-024: zakres odebrany lokalnie należy odnotować osobno. Kryteria wszystkich źródłowych zadań pozostają w mocy.

### Następnie przepływ serwerowy — MASTER-06

OM-003/004 → OM-007/008 → OM-011 i serwerowy zakres OM-010 → zdalne tryby OM-020; następnie MCP i ExApp według ich zależności. OM-011 ma właściciela MASTER-06. Całe OM-020 zamyka się dopiero po sprawdzeniu OFFLINE, NEXTCLOUD, CHATGPT i HYBRID, zgód, konfliktów i zakazu cichego transferu.

Powiązania `relatedBacklog` z AND-12/20 oznaczają ponowne użycie mechanizmów, nie oczekiwanie na zamknięcie całej odłożonej fazy Androida. Nie zastępować brakującego serwera fikcyjną odpowiedzią. Przeglądy i bramki OM-024 obowiązują przed użyciem danych rzeczywistych; ta zmiana planu nie aktywuje usługi.

