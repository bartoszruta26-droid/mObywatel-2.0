<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# mObywatelska 2.0 — integracja systemowa Androida

Stan: backlog odłożony; priorytet wykonawczy: AI (ASR, TTS, rozmowy, LLM, modele lokalne, asystent i integracja AutoPilot). Nie rozpoczynać AND-01–AND-20 równolegle z głównymi pracami AI bez decyzji właściciela. AND-17 realizować wyłącznie w ramach istniejącej ścieżki AI. Szkielet nie udostępnia nowych uprawnień, danych, providerów ani eksportowanych komponentów.

## Inwentaryzacja wstępna

Odczytano kod z `ee9bd1244a086ec825dca4033e1b7d01648f9cab`. Nie wykonano pełnego audytu działania na urządzeniu. W MainActivity istnieją SAF OpenDocument/CreateDocument oraz FileProvider dla OCR; w ReceiptDocuments jest ACTION_VIEW i ACTION_SEND przez FileProvider; SignedPdfDocuments używa wyboru PDF i podpisu; NextcloudIntegration zawiera interfejsy plików, kalendarzy i tabel. Nie należy traktować tych dowodów jako potwierdzenia kompletnej integracji. Szczegółowy audyt wszystkich modułów jest pierwszą bramką po AI. Istniejące funkcje pozostają dostępne; status „W przygotowaniu” dotyczy nowych rozszerzeń.

## Zadania i kryteria akceptacji

### AND-01 — Udostępnianie dokumentów
- [ ] Priorytet: P1; stan bazowy: częściowo.
- Zakres: Ujednolicić FileProvider, ACTION_SEND, ACTION_SEND_MULTIPLE, ACTION_VIEW, MIME i czasowe uprawnienia URI. Rachunki już mają lokalny mechanizm udostępniania.
- Akceptacja: Test pojedynczego i wielokrotnego eksportu; brak dostępu do plików spoza wyboru.

### AND-02 — Odbieranie dokumentów
- [ ] Priorytet: P1; stan bazowy: do audytu.
- Zakres: Zaprojektować kontrolowany import ACTION_SEND, ACTION_SEND_MULTIPLE, ACTION_VIEW; kolejka podglądu i potwierdzenie.
- Akceptacja: Nieznane MIME, zbyt duże pliki, niepoprawne URI i anulowanie bez zapisu.

### AND-03 — Systemowy katalog dokumentów
- [ ] Priorytet: P1; stan bazowy: do audytu.
- Zakres: DocumentsProvider tylko dla świadomie udostępnionego katalogu; odczyt domyślny bez zapisu; odrębna polityka odblokowania i cofania dostępu.
- Akceptacja: Brak ujawnienia metadanych i dokumentów prywatnych bez zgody; test z systemowym wyborem plików.

### AND-04 — Drukowanie dokumentów
- [ ] Priorytet: P1; stan bazowy: do audytu.
- Zakres: Print Framework i PrintDocumentAdapter dla PDF, z podglądem.
- Akceptacja: Test stron, anulowania i braku drukarki.

### AND-05 — Podpisywanie i weryfikacja PDF
- [ ] Priorytet: P1; stan bazowy: częściowo.
- Zakres: Podłączyć istniejący import PDF i PAdES do jawnego przepływu z zewnętrznych aplikacji. Nie eksportować kluczy.
- Akceptacja: Podpis i weryfikacja tylko po akceptacji; odrzucenie uszkodzonych danych.

### AND-06 — OCR, zdjęcia i skany
- [ ] Priorytet: P1; stan bazowy: częściowo.
- Zakres: Wspólny import SAF, Photo Picker i istniejące OCR; poprawki użytkownika przed zapisem.
- Akceptacja: Brak automatycznej akceptacji OCR; limity rozmiaru i stron.

### AND-07 — Kontakty Androida
- [ ] Priorytet: P2; stan bazowy: do audytu.
- Zakres: Contacts Provider, vCard, wybiórczy import i eksport, integracja istniejącego CardDAV.
- Akceptacja: Odmowa uprawnień, duplikaty, potwierdzanie zapisu kontaktu.

### AND-08 — Kalendarz Androida
- [ ] Priorytet: P2; stan bazowy: do audytu.
- Zakres: Calendar Provider lub ACTION_INSERT; integracja z Nextcloud bez podwójnego zapisu.
- Akceptacja: Zgoda przed zapisem, strefy czasowe, brak uprawnień.

### AND-09 — Skróty aplikacji
- [ ] Priorytet: P2; stan bazowy: do audytu.
- Zakres: App Shortcuts do rachunków, skanowania, PDF, QR, poczty; blokada przed danymi.
- Akceptacja: Każdy skrót respektuje PIN i nawigację.

### AND-10 — Widżety Androida
- [ ] Priorytet: P2; stan bazowy: do audytu.
- Zakres: App Widgets z odnośnikami do jawnych funkcji; bez danych osobowych na pulpicie.
- Akceptacja: Brak wycieku na zablokowanym urządzeniu.

### AND-11 — Kafelki szybkich ustawień
- [ ] Priorytet: P2; stan bazowy: do audytu.
- Zakres: TileService dla skanera lub jawnego skrótu; bez dostępu do danych przed odblokowaniem.
- Akceptacja: Test zablokowanego urządzenia i nieaktywnej usługi.

### AND-12 — Biometria i Android Keystore
- [ ] Priorytet: P2; stan bazowy: do audytu.
- Zakres: BiometricPrompt z istniejącą blokadą i kluczami; obsługa unieważnienia kluczy.
- Akceptacja: Brak ominięcia PIN-u; poprawne odzyskiwanie i odmowa.

### AND-13 — Powiadomienia i zadania okresowe
- [ ] Priorytet: P2; stan bazowy: częściowo.
- Zakres: WorkManager i NotificationManager: audyt istniejących przypomnień i synchronizacji; ograniczenia energii.
- Akceptacja: Uprawnienia, unikalne prace, brak treści wrażliwych na ekranie blokady.

### AND-14 — Autofill i Credential Manager
- [ ] Priorytet: P3; stan bazowy: do audytu.
- Zakres: Oddzielne zgody i weryfikacja zgodności Androida; dostawca poświadczeń wyłącznie od Androida 14, jeśli wspierany.
- Akceptacja: Brak logowania i udostępniania sekretów bez aktywnej zgody.

### AND-15 — Bluetooth, BLE, NFC i Quick Share
- [ ] Priorytet: P3; stan bazowy: do audytu.
- Zakres: Wybór odbiorcy, uprawnienia systemowe, jawna wymiana danych OWD i plików.
- Akceptacja: Test autoryzacji, przerwania i integralności.

### AND-16 — App Links i Deep Links
- [ ] Priorytet: P2; stan bazowy: do audytu.
- Zakres: Typowane dozwolone trasy, sprawdzanie parametrów; bez otwarcia wrażliwego ekranu z pominięciem blokady.
- Akceptacja: Odrzucenie niezaufanych i nieprawidłowych URI.

### AND-17 — Głos, ASR i TTS
- [ ] Priorytet: AI; stan bazowy: częściowo.
- Zakres: Zależność od głównej roadmapy AI; nie dublować prac. SpeechRecognizer/TTS i lokalne modele, kontrola audio.
- Akceptacja: Zgoda mikrofonu, tryb offline, anulowanie, brak pozorowanej gotowości.

### AND-18 — Integracja usług i automatyzacji
- [ ] Priorytet: P3; stan bazowy: częściowo.
- Zakres: Nextcloud Files/Contacts/Calendar/Tables, Tasker, MacroDroid, Termux i AutoPilot przez jawny kontrakt ograniczonych operacji; bez dowolnego shell.
- Akceptacja: Zgody per operacja, uwierzytelnienie, brak publicznego portu, brak wycieku.

### AND-19 — Mapy, edytory i komunikatory
- [ ] Priorytet: P3; stan bazowy: do audytu.
- Zakres: Intents do map, Word/Collabora, poczty, komunikatorów i ChatGPT; tylko świadomie wybrane dane.
- Akceptacja: Brak aplikacji docelowej, odwołanie zgody, kontrola URI.

### AND-20 — Wymiana między aplikacjami
- [ ] Priorytet: P3; stan bazowy: do audytu.
- Zakres: Ocena ContentProvider/AIDL i istniejącego AutoPilot Bridge; nie eksportować komponentów bez osobnego przeglądu.
- Akceptacja: Odmowa nieuprawnionego klienta i test zakresów.

## Kolejność i bramki

1. AI: istniejący backlog i weryfikacja LLM/ASR/TTS, modeli i asystenta. Nie tworzyć duplikatów zadań.
2. Po zgodzie na wznowienie: AND-01–06 (pliki i dokumenty), następnie AND-07–13 oraz AND-16 (system), dalej AND-14–15 i AND-18–20 (usługi).
3. Każdy etap: audyt istniejącego kodu, kontrakt, minimalna implementacja, testy negatywne, testy Androida, CI i przegląd prywatności. Dopiero wtedy aktywować kafelek.
4. Zachować applicationId, istniejące dane i widoczność dokumentów. Domyślna odmowa dostępu, minimalny zakres URI, brak prywatnych dokumentów w katalogu systemowym bez jawnej zgody. Nie dodawać uprawnień „na zapas”.
5. Powiązanie: `docs/AUTOPILOT_ANDROID_BRIDGE_BACKLOG.md` — nie dublować istniejących funkcji Bridge.

## Szkielet

W Ustawienia → Komunikacja i integracje pojawia się sekcja planowanych rozszerzeń z oznaczeniem „W przygotowaniu”. Każdy kafelek otwiera własny ekran informacyjny „W przygotowaniu” z nazwą, planowanym mechanizmem i identyfikatorem zadania. Powrót z przycisku i systemu prowadzi do ustawień. Żaden wpis nie uruchamia planowanej operacji. Po ukończeniu AI i spełnieniu kryteriów aktywację realizować odrębnymi PR. Priorytety P1–P3 są kolejnością wewnątrz odłożonego backlogu, nie wyższą od AI.

## Pełne pokrycie punktów 1–6 audytu

Szkielet obejmuje 93 indywidualnych pozycji w sześciu sekcjach, przypisanych do istniejących 20 zadań AND. Są to osobne kafelki aktywne nawigacyjnie (otwierają stronę „W przygotowaniu”), ale nie wdrożone funkcje. Wszystkie nowe rozszerzenia mają status „W przygotowaniu”; pozycje ASR/TTS są odnośnikami planistycznymi do priorytetowej ścieżki AI, a istniejące działające funkcje pozostają dostępne. Katalogi DocumentsProvider nie zostaną udostępnione bez osobnej zgody; certyfikaty oznaczają tylko publiczne dane, nie klucze prywatne.

### 1. Udostępnianie dokumentów innym aplikacjom

| ID | Funkcja | Zadanie | Mechanizm / zakres |
|---|---|---|---|
| `share_single` | Udostępnij jeden dokument | AND-01 | ACTION_SEND |
| `share_multiple` | Udostępnij wiele dokumentów | AND-01 | ACTION_SEND_MULTIPLE |
| `view_external` | Otwórz dokument w innej aplikacji | AND-01 | ACTION_VIEW |
| `file_provider` | Bezpieczne udostępnianie plików | AND-01 | FileProvider; tymczasowe uprawnienia URI |
| `documents_provider` | Systemowy dostawca dokumentów | AND-03 | DocumentsProvider |
| `saf` | Dostęp do plików lokalnych i chmurowych | AND-06 | Storage Access Framework |
| `create_document` | Zapisz dokument w wybranym miejscu | AND-01 | ACTION_CREATE_DOCUMENT |
| `open_document` | Wybierz pojedynczy plik | AND-06 | ACTION_OPEN_DOCUMENT |
| `open_tree` | Wybierz katalog dokumentów | AND-06 | ACTION_OPEN_DOCUMENT_TREE |
| `share_receipt` | Przekaż wystawiony rachunek PDF | AND-01 | Sharesheet: poczta, chmura, komunikator |
| `share_mail` | Przekaż dokument do poczty | AND-19 | Sharesheet |
| `share_cloud` | Przekaż dokument do chmury | AND-18 | Sharesheet / SAF |
| `share_messenger` | Przekaż dokument do komunikatora | AND-19 | Sharesheet |
| `share_print` | Przekaż dokument do drukowania | AND-04 | Print Framework |

### 2. Systemowy katalog dokumentów

| ID | Funkcja | Zadanie | Mechanizm / zakres |
|---|---|---|---|
| `provider_root` | mObywatelska 2.0 w systemowym wyborze plików | AND-03 | DocumentsProvider; tylko świadomie udostępnione zasoby |
| `provider_recent` | Ostatnio udostępnione dokumenty | AND-03 | queryRecentDocuments; wyłącznie dozwolone zasoby |
| `provider_search` | Wyszukaj udostępnione dokumenty | AND-03 | querySearchDocuments |
| `provider_receipts` | Rachunki | AND-03 | Katalog udostępniania |
| `provider_signed` | Dokumenty podpisane | AND-03 | Katalog udostępniania |
| `provider_personal` | Dokumenty osobiste | AND-03 | Katalog udostępniania |
| `provider_church` | Dokumenty kościelne | AND-03 | Katalog udostępniania |
| `provider_professional` | Dokumenty zawodowe | AND-03 | Katalog udostępniania |
| `provider_foundation` | Dokumenty fundacji | AND-03 | Katalog udostępniania |
| `provider_medical` | Dokumenty medyczne | AND-03 | Katalog udostępniania |
| `provider_certificates` | Certyfikaty publiczne | AND-03 | Bez kluczy prywatnych i sekretów |
| `provider_archive` | Archiwum | AND-03 | Tylko jawnie wybrane pliki; bez automatycznego eksportu kopii |
| `provider_attachment` | Wybierz dokument jako załącznik w innej aplikacji | AND-03 | SAF / ACTION_OPEN_DOCUMENT |
| `provider_revoke` | Cofnij dostęp do udostępnionych dokumentów | AND-03 | Polityka dostępu i unieważnianie uprawnień |

### 3. Odbieranie dokumentów z innych aplikacji

| ID | Funkcja | Zadanie | Mechanizm / zakres |
|---|---|---|---|
| `receive_send` | Odbierz pojedynczy udostępniony plik | AND-02 | ACTION_SEND |
| `receive_multiple` | Odbierz wiele udostępnionych plików | AND-02 | ACTION_SEND_MULTIPLE |
| `receive_view` | Otwórz za pomocą mObywatelskiej 2.0 | AND-02 | ACTION_VIEW |
| `receive_save` | Zapisz odebrany dokument w katalogu | AND-02 | Potwierdzony import |
| `receive_ocr` | Rozpoznaj tekst OCR odebranego dokumentu | AND-06 | OCR i podgląd |
| `receive_sign` | Podpisz odebrany PDF | AND-05 | PAdES |
| `receive_verify` | Zweryfikuj podpis odebranego PDF | AND-05 | PAdES / walidacja |
| `receive_edit` | Uzupełnij dokument | AND-06 | Edytor i zatwierdzenie pól |
| `receive_print` | Wydrukuj odebrany dokument | AND-04 | Print Framework |
| `receive_qr` | Prześlij odebrany dokument kodem QR | AND-15 | Istniejący transfer QR; integralność i zgoda |

### 4. Pozostałe mechanizmy integracji systemowej

| ID | Funkcja | Zadanie | Mechanizm / zakres |
|---|---|---|---|
| `print_framework` | Systemowe drukowanie dokumentów | AND-04 | Print Framework / PrintDocumentAdapter |
| `pdf_sign` | Podpis elektroniczny PDF | AND-05 | PAdES i kontrola dostępu do klucza |
| `pdf_verify` | Weryfikacja podpisów PDF | AND-05 | Walidacja |
| `photo_picker` | Wybierz zdjęcia i skany | AND-06 | Photo Picker |
| `camera_scan` | Skanowanie aparatem | AND-06 | Aparat / OCR |
| `contacts` | Kontakty Androida | AND-07 | Contacts Provider |
| `vcard` | Import i eksport vCard | AND-07 | SAF / Contacts Provider |
| `calendar` | Kalendarz Androida | AND-08 | Calendar Provider / ACTION_INSERT |
| `autofill` | Automatyczne uzupełnianie formularzy | AND-14 | Autofill Framework |
| `credential_manager` | Hasła i klucze dostępu | AND-14 | Credential Manager; bez eksportu sekretów |
| `shortcuts` | Skróty do dokumentów | AND-09 | App Shortcuts |
| `widgets` | Widżety ekranu głównego | AND-10 | App Widgets |
| `quick_settings` | Kafelki szybkich ustawień | AND-11 | TileService |
| `biometric` | Uwierzytelnianie biometryczne | AND-12 | BiometricPrompt |
| `keystore` | Bezpieczne przechowywanie kluczy | AND-12 | Android Keystore |
| `work_manager` | Zadania okresowe | AND-13 | WorkManager |
| `bluetooth` | Bluetooth | AND-15 | Uprawnienia i wybór odbiorcy |
| `ble` | Bluetooth Low Energy | AND-15 | BLE |
| `nfc` | Komunikacja NFC | AND-15 | NFC |
| `app_links` | Zweryfikowane odnośniki aplikacji | AND-16 | App Links |
| `deep_links` | Bezpośrednie otwieranie funkcji | AND-16 | Deep Links |
| `asr` | Polecenia głosowe i rozpoznawanie mowy | AND-17 | SpeechRecognizer / ASR; istniejąca ścieżka AI |
| `tts` | Synteza mowy i odczytywanie tekstu | AND-17 | TTS; istniejąca ścieżka AI |
| `content_provider` | Kontrolowana wymiana danych | AND-20 | ContentProvider |
| `aidl` | Komunikacja między procesami | AND-20 | AIDL |
| `notifications` | Powiadomienia systemowe | AND-13 | NotificationManager |
| `maps` | Otwieranie map | AND-19 | Intents |
| `editors` | Otwieranie edytorów dokumentów | AND-19 | Intents |

### 5. Ekran główny Androida — widżety i skróty

| ID | Funkcja | Zadanie | Mechanizm / zakres |
|---|---|---|---|
| `widget_identity` | Widżet: Tożsamość | AND-10 | Skrót bez danych osobowych |
| `widget_receipt` | Widżet: Wystaw rachunek | AND-10 | Skrót |
| `widget_scan` | Widżet: Skanuj | AND-10 | Skrót |
| `widget_sign` | Widżet: Podpisz PDF | AND-10 | Skrót |
| `widget_owd` | Widżet: Wymiana OWD | AND-10 | Skrót |
| `widget_mail` | Widżet: Poczta | AND-10 | Skrót |
| `widget_transactions` | Widżet: Transakcje | AND-10 | Skrót |
| `widget_documents` | Widżet: Dokumenty | AND-10 | Skrót |
| `shortcut_receipt` | Skrót pod ikoną: Wystaw rachunek | AND-09 | App Shortcuts |
| `shortcut_scan` | Skrót pod ikoną: Zeskanuj dokument | AND-09 | App Shortcuts |
| `shortcut_sign` | Skrót pod ikoną: Podpisz PDF | AND-09 | App Shortcuts |
| `shortcut_identity` | Skrót pod ikoną: Dokument tożsamości | AND-09 | App Shortcuts |

### 6. Współpraca z innymi aplikacjami

| ID | Funkcja | Zadanie | Mechanizm / zakres |
|---|---|---|---|
| `nextcloud_files` | Nextcloud Files | AND-18 | Dokumenty i synchronizacja |
| `nextcloud_contacts` | Nextcloud Contacts | AND-07 | CardDAV |
| `nextcloud_calendar` | Nextcloud Calendar | AND-08 | CalDAV |
| `nextcloud_tables` | Nextcloud Tables | AND-18 | Rejestry i zestawienia |
| `gmail` | Gmail | AND-19 | Wiadomości i załączniki |
| `thunderbird` | Thunderbird | AND-19 | Dokumenty i korespondencja |
| `word` | Microsoft Word | AND-19 | Edycja dokumentów |
| `collabora` | Collabora Office | AND-19 | Edycja dokumentów lokalnych |
| `acrobat` | Adobe Acrobat | AND-19 | Obsługa PDF |
| `termux` | Termux | AND-18 | Jawny ograniczony kontrakt; bez dowolnych poleceń |
| `tasker` | Tasker | AND-18 | Autoryzowana automatyzacja |
| `macrodroid` | MacroDroid | AND-18 | Autoryzowana automatyzacja |
| `quick_share` | Quick Share | AND-15 | Bezpośrednie udostępnianie plików przez system |
| `chatgpt` | ChatGPT | AND-19 | Przekazywanie wybranych dokumentów za zgodą |
| `autopilot` | AutoPilot | AND-18 | Istniejący backlog Bridge; bez dublowania |
