<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# mObywatelska 2.0 — nadrzędna roadmapa

2026-12-09 | Baza 2bf48a980269c2d967fff423f487018d66875ecd | Plan, nie stan wdrożenia.

AI pierwsze. P0 bezpieczeństwa i stabilizacji obowiązuje stale. Nowoczesny styl wdrażany przy AI i kolejnych ekranach, bez zmiany głównego okna. OpenMed korzysta ze wspólnej infrastruktury, ale ma odrębne dane i uprawnienia. Nie rozpoczynać pozostałych funkcji Androida przed zakończeniem priorytetowej ścieżki AI bez decyzji właściciela. Nie powielać kodu ani istniejących zadań. Architektura warstwowa i współdzielone komponenty: https://developer.android.com/topic/architecture.

## Kolejka

### MASTER-00 — Stabilizacja i odzyskanie prac (P0)

Zależności: brak. 

- [ ] MASTER-00-01: Inwentaryzacja otwartych i zamkniętych niescalonych PR, porównanie diff z main; nie przywracać niebezpiecznych lub zastąpionych zmian.
- [ ] MASTER-00-02: Naprawa CI #378–384, rozwiązywanie konfliktów, testy katalogu i czterech domyślnych kafelków po #381; nazwa po #382.
- [ ] MASTER-00-03: Test kompilacji, emulatora, REUSE; rejestr dowodów i APK z main po zatwierdzonym scaleniu.

### MASTER-01 — AI: modele i wspólny runtime (P1)

Zależności: MASTER-00. 

- [ ] MASTER-01-01: LLM lokalny i zdalny, strumieniowanie, anulowanie, limity, wybór modelu, zarządzanie pamięcią.
- [ ] MASTER-01-02: Katalog modeli, podpisy manifestów, integralność, instalacja, aktualizacje, rollback; ONNX i benchmark ARM64.
- [ ] MASTER-01-03: Jedna polityka trybów lokalny/zdalny/hybrydowy; brak cichego transferu.

### MASTER-02 — AI: ASR, TTS i rozmowa głosowa (P1)

Zależności: MASTER-01. 

- [ ] MASTER-02-01: ASR offline i online, VAD, mikrofon, uprawnienia, polska terminologia, przerwania.
- [ ] MASTER-02-02: Polski TTS: normalizacja, odmiana liczebników, prozodia, gatunki tekstu, głosy, eksport WAV, klonowanie wyłącznie za zgodą.
- [ ] MASTER-02-03: Rozmowa dwukierunkowa, sterowanie głosowe, dostępność, benchmark jakości i opóźnienia.

### MASTER-03 — AI: asystent i narzędzia (P1)

Zależności: MASTER-01, MASTER-02. 

- [ ] MASTER-03-01: Historia, projekty, kontekst, narzędzia i potwierdzanie operacji; odseparowanie danych klinicznych.
- [ ] MASTER-03-02: Asystent dokumentów i korespondencji, logowanie do usług wyłącznie za zgodą, OCR/PDF/DOCX i tłumaczenia.
- [ ] MASTER-03-03: AI Graphic Studio: logo, animacje, znaki wodne; bez podszywania się pod oficjalne dokumenty.
- [ ] MASTER-03-04: AutoPilot/Julia: wspólne kontrakty, bezpieczna kolejka, status, anulowanie, odzyskanie, ograniczenia uprawnień.

### MASTER-04 — Wspólny nowoczesny wygląd (P1)

Zależności: MASTER-00. 

- [ ] MASTER-04-01: Neutralne komponenty z #383: karty, ilustracje, piktogramy, diagramy, wyszukiwarki, strony szczegółów i statusy.
- [ ] MASTER-04-02: Motywy, kontrast, TalkBack, duża czcionka, telefon/tablet, nawigacja; zachować główne okno i istniejące preferencje.
- [ ] MASTER-04-03: 12 zadań UI zachować w źródle; wdrażać przy pracach AI i następnych modułach, bez masowego przepisywania.

### MASTER-05 — OpenMed: fundament i lokalny MVP (P1)

Zależności: MASTER-01, MASTER-03, MASTER-04. 

- [ ] MASTER-05-01: OM-001/002/019/022/024: upstream v4.0.0, kontrakty, licencje, walidacja PL, prywatność; audyt można zacząć wraz z AI.
- [ ] MASTER-05-02: 12 kafelków Centrum medycznego, strony W przygotowaniu; wspólne OCR i rejestr modeli.
- [ ] MASTER-05-03: OM-010/011/012/020: lokalny OpenMedKit, syntetyczny tekst, ekstrakcja, anonimizacja, podgląd pochodzenia; brak automatycznej diagnozy.

### MASTER-06 — OpenMed: serwer i specjalizacje (P2)

Zależności: MASTER-05. 

- [ ] MASTER-06-01: Gateway, izolowany magazyn, ACL, 18 rejestrów Tables, ExApp, MCP; realne dane dopiero po bramkach prawnych i klinicznych.
- [ ] MASTER-06-02: Farmakologia, fizjoterapia, masaż, biofeedback, medycyna integracyjna, wiedza, FHIR/OMOP, MMM i Book Parser X.
- [ ] MASTER-06-03: Testy ARM64/x86, walidacja specjalistyczna, wydanie techniczne i rollback.

### MASTER-07 — Dokumenty, rachunki, podpisy i OWD (P2)

Zależności: MASTER-03, MASTER-04. 

- [ ] MASTER-07-01: Katalog JSON i widoczność, dokumenty prawne/kościelne/akademickie jako zweryfikowane wzory; nie sugerować urzędowego uznania.
- [ ] MASTER-07-02: Rachunki PDF, podpisy PAdES, weryfikacja, OCR, edycja, załączniki, import/eksport, druk.
- [ ] MASTER-07-03: OWD, wielokanałowe QR 1x2/2x2, FEC, rotacja, równoległy dekoder; testy integralności i prywatności.

### MASTER-08 — Animacje 3D, gesty i czujniki (P2)

Zależności: MASTER-04, MASTER-03. 

- [ ] MASTER-08-01: Odzyskać wcześniejszą kolejkę 24 zadań i zweryfikować faktyczne braki; nie odtwarzać ukończonych PR.
- [ ] MASTER-08-02: Lokalne podglądy, stosy kart, gesty, żyroskop, akcelerometr, płynność, ograniczenie ruchu.
- [ ] MASTER-08-03: Naprawy awarii, zdjęć, ikon i układu; testy fizyczne według local-preview-motion-validation.md.

### MASTER-09 — Nextcloud, poczta i kopie (P2)

Zależności: MASTER-03, MASTER-07. 

- [ ] MASTER-09-01: Files, Tables, CardDAV, CalDAV, synchronizacja, konflikty i uprawnienia.
- [ ] MASTER-09-02: IMAP/SMTP, szkice, odpowiedz wszystkim, przekazanie, DW/UDW, przeczytane, powiadomienia, kontakty Android/Nextcloud, vCard 2.1/3/4, duplikaty, grupy, QR, historia.
- [ ] MASTER-09-03: Kopie szyfrowane, automatyczne odzyskiwanie, test odtworzenia; oddzielna polityka kliniczna.

### MASTER-10 — Android: pozostałe integracje systemowe (P3)

Zależności: MASTER-03, MASTER-04, MASTER-07, MASTER-09. 

- [ ] MASTER-10-01: AND-01–06: FileProvider, SAF, DocumentsProvider, import, eksport, druk; wspólne mechanizmy z dokumentami.
- [ ] MASTER-10-02: AND-07–16: kontakty, kalendarz, skróty, widżety, TileService, biometria, Keystore, WorkManager, autofill, BLE/NFC, deep links.
- [ ] MASTER-10-03: AND-18–20: aplikacje zewnętrzne, Nextcloud, IPC/AIDL, automatyzacja; AND-17 wykonuje faza 02, nie powielać.

### MASTER-11 — Wydanie i optymalizacja (P0)

Zależności: MASTER-06, MASTER-08, MASTER-10. 

- [ ] MASTER-11-01: Testy regresji, wydajność, dostępność, bezpieczeństwo, SBOM, migracje i rollback.
- [ ] MASTER-11-02: Kompilacja main, testy urządzeń, APK i instrukcja; bez fikcyjnego statusu ukończenia.

## Źródła i zachowanie identyfikatorów

- [obywatel-android/app/src/main/assets/content/android_integration_backlog.json](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/65a52c99196d591c80ece5a45c73cf15ca7f9727/obywatel-android/app/src/main/assets/content/android_integration_backlog.json) (PR #383, nie scalony w chwili audytu)
- [docs/openmed/ANDROID_AI_CONVERGENCE_MATRIX.json](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/1c31f0ecc1927433bcc1c4f8d0983fe6c82caf7d/docs/openmed/ANDROID_AI_CONVERGENCE_MATRIX.json) (PR #384, nie scalony w chwili audytu)
- [docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/2bf48a980269c2d967fff423f487018d66875ecd/docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md)
- [docs/architecture/ai-platform-implementation-blueprint.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/2bf48a980269c2d967fff423f487018d66875ecd/docs/architecture/ai-platform-implementation-blueprint.md)
- [docs/roadmaps/local-preview-motion-validation.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/2bf48a980269c2d967fff423f487018d66875ecd/docs/roadmaps/local-preview-motion-validation.md)
- [docs/roadmaps/document-processing-engine-test-plan.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/2bf48a980269c2d967fff423f487018d66875ecd/docs/roadmaps/document-processing-engine-test-plan.md)
- [docs/architecture/mail-imap-client.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/2bf48a980269c2d967fff423f487018d66875ecd/docs/architecture/mail-imap-client.md)
- [docs/architecture/nextcloud-integration.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/2bf48a980269c2d967fff423f487018d66875ecd/docs/architecture/nextcloud-integration.md)
- [docs/AUTOMATIC_ENCRYPTED_RECOVERY.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/2bf48a980269c2d967fff423f487018d66875ecd/docs/AUTOMATIC_ENCRYPTED_RECOVERY.md)

93 funkcje Androida i 372 podzadania, 26 OM, AB-01–36 oraz 12 UI pozostają w źródłowych kolejkach; nadrzędna macierz wskazuje właścicieli, nie tworzy duplikatów. Wcześniejsze 24 zadania animacji wymagają odzyskania dokładnych identyfikatorów z historycznych PR. Nie potwierdzono kompletności wszystkich historycznych PR ani statusu każdej funkcji. MASTER-00 jest bramką inwentaryzacji. MASTER-04 może towarzyszyć AI, nie blokuje go pełną migracją UI. MASTER-11 jest bramką końcową, testy i bezpieczeństwo obowiązują od pierwszego commitu. Nie uruchamiać harmonogramu ani wdrożenia na podstawie samego planu.

## Rejestr wykonania — 2026-12-09

Baza weryfikacji: `c7387b58b81af94091f1a8c4736b7a987863d533`.

| PR | Stan | SHA scalania / głowy |
|---|---|---|
| #378 | Scalony | `5558bb1892edff0294c942f02995573fc7f0fbe6` |
| #379 | Otwarte; wymaga CI/przeglądu | `577d0c60694e55b4e2b44dbb3dd657de0ed460b3` |
| #381 | Otwarte; wymaga CI/przeglądu | `67ca608826baa56c41b17e7ab25f41f332e23fbe` |
| #382 | Scalony | `7cc17ea46c0ec36292a7157bbb28a76cf85e9a9a` |
| #383 | Otwarte; wymaga CI/przeglądu | `65a52c99196d591c80ece5a45c73cf15ca7f9727` |
| #384 | Scalony | `c7387b58b81af94091f1a8c4736b7a987863d533` |

MASTER-00 rozpoczęty. #379: konflikt katalogu i informacji prawnych; zachować aktualne ograniczenia prawne. #381: konflikt rozwiązany; ponowna walidacja CI po korekcie licencji na main. #383: błąd SplitOfficialAssetsTest — rozbieżność pola f0 w historycznym wzorze; potrzebna jawna migracja testowa oraz integracja z aktualnym main. W następnej kolejności Dokończyć MASTER-00 bez pomijania testów. MASTER-01/02/03: audyt braków na podstawie aktualnego main, zachować istniejące kontrakty AI. MASTER-04: neutralne komponenty ekranów; MASTER-05: przygotować kontrakty OpenMed bez danych rzeczywistych. Nie oznaczać kolejki jako ukończonej przed dowodami. 
