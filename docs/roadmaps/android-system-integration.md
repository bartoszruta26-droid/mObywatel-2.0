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

W Ustawieniach, bezpośrednio pod sekcją „Komunikacja i integracje”, pojawia się sekcja planowanych rozszerzeń z oznaczeniem „W przygotowaniu”. Każdy kafelek otwiera własny ekran informacyjny „W przygotowaniu” z nazwą, planowanym mechanizmem i identyfikatorem zadania. Powrót z przycisku i systemu prowadzi do ustawień. Żaden wpis nie uruchamia planowanej operacji. Po ukończeniu AI i spełnieniu kryteriów aktywację realizować odrębnymi PR. Priorytety P1–P3 są kolejnością wewnątrz odłożonego backlogu, nie wyższą od AI.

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

## Szczegółowy backlog wykonawczy po AI

Każda pozycja zachowuje identyfikator z katalogu. Etapy: A — audyt i kontrakt; B — implementacja i integracja; C — testy funkcjonalne, negatywne i przegląd bezpieczeństwa; D — aktywacja po CI. AND-17 jest częścią bieżącego backlogu AI, nie nową kolejką. Pozycje powiązane współdzielą implementację; nie tworzyć 93 odrębnych silników.

### AND-01 — wspólna bramka
- Przebieg: Wybrane dokumenty → potwierdzenie → aplikacja docelowa
- Dane i konfiguracja: Wybór plików i MIME
- Bezpieczeństwo: Tymczasowy URI tylko do wybranych plików
- Akceptacja: Test pojedynczego/wielu plików, odmowy i braku odbiorcy

- [ ] `share_single` — Udostępnij jeden dokument: ACTION_SEND. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-01.
- [ ] `share_multiple` — Udostępnij wiele dokumentów: ACTION_SEND_MULTIPLE. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-01.
- [ ] `view_external` — Otwórz dokument w innej aplikacji: ACTION_VIEW. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-01.
- [ ] `file_provider` — Bezpieczne udostępnianie plików: FileProvider; tymczasowe uprawnienia URI. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-01.
- [ ] `create_document` — Zapisz dokument w wybranym miejscu: ACTION_CREATE_DOCUMENT. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-01.
- [ ] `share_receipt` — Przekaż wystawiony rachunek PDF: Sharesheet: poczta, chmura, komunikator. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-01.

### AND-02 — wspólna bramka
- Przebieg: Plik zewnętrzny → podgląd → zatwierdzenie importu
- Dane i konfiguracja: Sprawdzenie rozmiaru, typu i źródła
- Bezpieczeństwo: Brak zapisu przed zatwierdzeniem
- Akceptacja: Test błędnego URI, nieznanego MIME, anulowania i limitów

- [ ] `receive_send` — Odbierz pojedynczy udostępniony plik: ACTION_SEND. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-02.
- [ ] `receive_multiple` — Odbierz wiele udostępnionych plików: ACTION_SEND_MULTIPLE. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-02.
- [ ] `receive_view` — Otwórz za pomocą mObywatelskiej 2.0: ACTION_VIEW. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-02.
- [ ] `receive_save` — Zapisz odebrany dokument w katalogu: Potwierdzony import. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-02.

### AND-03 — wspólna bramka
- Przebieg: Katalog → jawny wybór → dostęp systemowy
- Dane i konfiguracja: Jawny zakres udostępnienia
- Bezpieczeństwo: Domyślnie brak dostępu do danych prywatnych i sekretów
- Akceptacja: Test systemowego pickera, odwołania zgody, blokady i metadanych

- [ ] `documents_provider` — Systemowy dostawca dokumentów: DocumentsProvider. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_root` — mObywatelska 2.0 w systemowym wyborze plików: DocumentsProvider; tylko świadomie udostępnione zasoby. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_recent` — Ostatnio udostępnione dokumenty: queryRecentDocuments; wyłącznie dozwolone zasoby. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_search` — Wyszukaj udostępnione dokumenty: querySearchDocuments. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_receipts` — Rachunki: Katalog udostępniania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_signed` — Dokumenty podpisane: Katalog udostępniania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_personal` — Dokumenty osobiste: Katalog udostępniania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_church` — Dokumenty kościelne: Katalog udostępniania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_professional` — Dokumenty zawodowe: Katalog udostępniania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_foundation` — Dokumenty fundacji: Katalog udostępniania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_medical` — Dokumenty medyczne: Katalog udostępniania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_certificates` — Certyfikaty publiczne: Bez kluczy prywatnych i sekretów. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_archive` — Archiwum: Tylko jawnie wybrane pliki; bez automatycznego eksportu kopii. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_attachment` — Wybierz dokument jako załącznik w innej aplikacji: SAF / ACTION_OPEN_DOCUMENT. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.
- [ ] `provider_revoke` — Cofnij dostęp do udostępnionych dokumentów: Polityka dostępu i unieważnianie uprawnień. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-03.

### AND-04 — wspólna bramka
- Przebieg: Dokument → podgląd → drukowanie
- Dane i konfiguracja: Wybór stron i drukarki
- Bezpieczeństwo: Brak automatycznego drukowania
- Akceptacja: Test anulowania, braku drukarki i poprawności stron

- [ ] `share_print` — Przekaż dokument do drukowania: Print Framework. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-04.
- [ ] `receive_print` — Wydrukuj odebrany dokument: Print Framework. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-04.
- [ ] `print_framework` — Systemowe drukowanie dokumentów: Print Framework / PrintDocumentAdapter. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-04.

### AND-05 — wspólna bramka
- Przebieg: PDF → weryfikacja → podpis lub raport
- Dane i konfiguracja: Wybór dokumentu i operacji PAdES
- Bezpieczeństwo: Klucz prywatny pozostaje chroniony
- Akceptacja: Test uszkodzonego PDF, odwołania podpisu i walidacji

- [ ] `receive_sign` — Podpisz odebrany PDF: PAdES. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-05.
- [ ] `receive_verify` — Zweryfikuj podpis odebranego PDF: PAdES / walidacja. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-05.
- [ ] `pdf_sign` — Podpis elektroniczny PDF: PAdES i kontrola dostępu do klucza. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-05.
- [ ] `pdf_verify` — Weryfikacja podpisów PDF: Walidacja. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-05.

### AND-06 — wspólna bramka
- Przebieg: Wybór źródła → OCR/podgląd → zapis
- Dane i konfiguracja: Wybór źródła i kontrola pól
- Bezpieczeństwo: Odczyt nie potwierdza autentyczności
- Akceptacja: Test limitów, błędów OCR i korekty przed zapisem

- [ ] `saf` — Dostęp do plików lokalnych i chmurowych: Storage Access Framework. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-06.
- [ ] `open_document` — Wybierz pojedynczy plik: ACTION_OPEN_DOCUMENT. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-06.
- [ ] `open_tree` — Wybierz katalog dokumentów: ACTION_OPEN_DOCUMENT_TREE. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-06.
- [ ] `receive_ocr` — Rozpoznaj tekst OCR odebranego dokumentu: OCR i podgląd. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-06.
- [ ] `receive_edit` — Uzupełnij dokument: Edytor i zatwierdzenie pól. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-06.
- [ ] `photo_picker` — Wybierz zdjęcia i skany: Photo Picker. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-06.
- [ ] `camera_scan` — Skanowanie aparatem: Aparat / OCR. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-06.

### AND-07 — wspólna bramka
- Przebieg: Kontakt → wybór pól → import/eksport
- Dane i konfiguracja: Wybiórcze pola i rozpoznawanie duplikatów
- Bezpieczeństwo: Zgoda przed dostępem i zapisem
- Akceptacja: Test odmowy, vCard i duplikatów

- [ ] `contacts` — Kontakty Androida: Contacts Provider. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-07.
- [ ] `vcard` — Import i eksport vCard: SAF / Contacts Provider. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-07.
- [ ] `nextcloud_contacts` — Nextcloud Contacts: CardDAV. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-07.

### AND-08 — wspólna bramka
- Przebieg: Wydarzenie → podgląd → kalendarz
- Dane i konfiguracja: Wybór kalendarza i strefy czasowej
- Bezpieczeństwo: Zgoda przed zapisem wydarzenia
- Akceptacja: Test duplikatu, odmowy i zmian strefy

- [ ] `calendar` — Kalendarz Androida: Calendar Provider / ACTION_INSERT. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-08.
- [ ] `nextcloud_calendar` — Nextcloud Calendar: CalDAV. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-08.

### AND-09 — wspólna bramka
- Przebieg: Skrót → blokada dostępu → funkcja
- Dane i konfiguracja: Dozwolone trasy skrótów
- Bezpieczeństwo: PIN i blokada aplikacji obowiązują
- Akceptacja: Test skrótów zablokowanego urządzenia i błędnej trasy

- [ ] `shortcuts` — Skróty do dokumentów: App Shortcuts. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-09.
- [ ] `shortcut_receipt` — Skrót pod ikoną: Wystaw rachunek: App Shortcuts. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-09.
- [ ] `shortcut_scan` — Skrót pod ikoną: Zeskanuj dokument: App Shortcuts. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-09.
- [ ] `shortcut_sign` — Skrót pod ikoną: Podpisz PDF: App Shortcuts. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-09.
- [ ] `shortcut_identity` — Skrót pod ikoną: Dokument tożsamości: App Shortcuts. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-09.

### AND-10 — wspólna bramka
- Przebieg: Widżet → dotknięcie → odblokowana funkcja
- Dane i konfiguracja: Konfiguracja widżetu i skróty
- Bezpieczeństwo: Bez danych osobowych na pulpicie
- Akceptacja: Test zmiany rozmiaru, motywu i blokady

- [ ] `widgets` — Widżety ekranu głównego: App Widgets. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_identity` — Widżet: Tożsamość: Skrót bez danych osobowych. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_receipt` — Widżet: Wystaw rachunek: Skrót. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_scan` — Widżet: Skanuj: Skrót. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_sign` — Widżet: Podpisz PDF: Skrót. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_owd` — Widżet: Wymiana OWD: Skrót. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_mail` — Widżet: Poczta: Skrót. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_transactions` — Widżet: Transakcje: Skrót. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.
- [ ] `widget_documents` — Widżet: Dokumenty: Skrót. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-10.

### AND-11 — wspólna bramka
- Przebieg: Kafelek systemowy → odblokowanie → funkcja
- Dane i konfiguracja: Jawny stan usługi systemowej
- Bezpieczeństwo: Brak dostępu przed odblokowaniem
- Akceptacja: Test włączenia, wyłączenia i blokady urządzenia

- [ ] `quick_settings` — Kafelki szybkich ustawień: TileService. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-11.

### AND-12 — wspólna bramka
- Przebieg: Uwierzytelnienie → decyzja → chroniona operacja
- Dane i konfiguracja: Polityka biometrii i kluczy
- Bezpieczeństwo: Nie omijać istniejącej blokady ani ujawniać sekretów
- Akceptacja: Test odmowy, anulowania i unieważnienia klucza

- [ ] `biometric` — Uwierzytelnianie biometryczne: BiometricPrompt. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-12.
- [ ] `keystore` — Bezpieczne przechowywanie kluczy: Android Keystore. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-12.

### AND-13 — wspólna bramka
- Przebieg: Zadanie → ograniczenia → wynik
- Dane i konfiguracja: Częstotliwość, zgody i unikalne prace
- Bezpieczeństwo: Bez treści wrażliwych w powiadomieniach
- Akceptacja: Test odmowy uprawnień, duplikacji i przerw

- [ ] `work_manager` — Zadania okresowe: WorkManager. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-13.
- [ ] `notifications` — Powiadomienia systemowe: NotificationManager. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-13.

### AND-14 — wspólna bramka
- Przebieg: Żądanie → zgoda → dane uwierzytelniające
- Dane i konfiguracja: Sprawdzenie wersji systemu i zakresu
- Bezpieczeństwo: Brak eksportu haseł i kluczy
- Akceptacja: Test odmowy, braku dostawcy i niezgodnej wersji

- [ ] `autofill` — Automatyczne uzupełnianie formularzy: Autofill Framework. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-14.
- [ ] `credential_manager` — Hasła i klucze dostępu: Credential Manager; bez eksportu sekretów. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-14.

### AND-15 — wspólna bramka
- Przebieg: Wybór odbiorcy → potwierdzenie → transfer
- Dane i konfiguracja: Jawne uprawnienia i wybór odbiorcy
- Bezpieczeństwo: Sprawdzenie integralności i zakresu danych
- Akceptacja: Test przerwania, nieautoryzowanego odbiorcy i błędu transferu

- [ ] `receive_qr` — Prześlij odebrany dokument kodem QR: Istniejący transfer QR; integralność i zgoda. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-15.
- [ ] `bluetooth` — Bluetooth: Uprawnienia i wybór odbiorcy. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-15.
- [ ] `ble` — Bluetooth Low Energy: BLE. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-15.
- [ ] `nfc` — Komunikacja NFC: NFC. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-15.
- [ ] `quick_share` — Quick Share: Bezpośrednie udostępnianie plików przez system. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-15.

### AND-16 — wspólna bramka
- Przebieg: Odnośnik → walidacja → dozwolona trasa
- Dane i konfiguracja: Lista dozwolonych tras i argumentów
- Bezpieczeństwo: Blokada aplikacji przed ekranem prywatnym
- Akceptacja: Test złośliwych parametrów, nieznanych tras i blokady

- [ ] `app_links` — Zweryfikowane odnośniki aplikacji: App Links. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-16.
- [ ] `deep_links` — Bezpośrednie otwieranie funkcji: Deep Links. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-16.

### AND-17 — wspólna bramka
- Przebieg: Mowa/tekst → silnik AI → odpowiedź
- Dane i konfiguracja: W istniejącym backlogu AI: ASR/TTS i modele lokalne
- Bezpieczeństwo: Zgoda mikrofonu, kontrola audio i prywatności
- Akceptacja: Test offline, anulowania i niedostępnego silnika

- [ ] `asr` — Polecenia głosowe i rozpoznawanie mowy: SpeechRecognizer / ASR; istniejąca ścieżka AI. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-17.
- [ ] `tts` — Synteza mowy i odczytywanie tekstu: TTS; istniejąca ścieżka AI. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-17.

### AND-18 — wspólna bramka
- Przebieg: Usługa → uwierzytelnienie → jawna operacja
- Dane i konfiguracja: Konfiguracja integracji i kontrakt operacji
- Bezpieczeństwo: Brak dowolnych poleceń, sekretów i publicznego portu
- Akceptacja: Test odmowy, odwołania zgody, niedostępnej usługi

- [ ] `share_cloud` — Przekaż dokument do chmury: Sharesheet / SAF. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-18.
- [ ] `nextcloud_files` — Nextcloud Files: Dokumenty i synchronizacja. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-18.
- [ ] `nextcloud_tables` — Nextcloud Tables: Rejestry i zestawienia. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-18.
- [ ] `termux` — Termux: Jawny ograniczony kontrakt; bez dowolnych poleceń. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-18.
- [ ] `tasker` — Tasker: Autoryzowana automatyzacja. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-18.
- [ ] `macrodroid` — MacroDroid: Autoryzowana automatyzacja. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-18.
- [ ] `autopilot` — AutoPilot: Istniejący backlog Bridge; bez dublowania. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-18.

### AND-19 — wspólna bramka
- Przebieg: Wybrane dane → potwierdzenie → aplikacja
- Dane i konfiguracja: Jawny wybór celu i danych
- Bezpieczeństwo: Tylko niezbędny zakres URI i danych
- Akceptacja: Test braku aplikacji, anulowania i ograniczenia dostępu

- [ ] `share_mail` — Przekaż dokument do poczty: Sharesheet. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `share_messenger` — Przekaż dokument do komunikatora: Sharesheet. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `maps` — Otwieranie map: Intents. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `editors` — Otwieranie edytorów dokumentów: Intents. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `gmail` — Gmail: Wiadomości i załączniki. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `thunderbird` — Thunderbird: Dokumenty i korespondencja. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `word` — Microsoft Word: Edycja dokumentów. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `collabora` — Collabora Office: Edycja dokumentów lokalnych. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `acrobat` — Adobe Acrobat: Obsługa PDF. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.
- [ ] `chatgpt` — ChatGPT: Przekazywanie wybranych dokumentów za zgodą. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-19.

### AND-20 — wspólna bramka
- Przebieg: Żądanie → autoryzacja → odpowiedź
- Dane i konfiguracja: Kontrakt i lista dozwolonych operacji IPC
- Bezpieczeństwo: Domyślna odmowa, bez eksportu prywatnych danych
- Akceptacja: Test nieuprawnionego klienta, parametrów i zakresów

- [ ] `content_provider` — Kontrolowana wymiana danych: ContentProvider. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-20.
- [ ] `aidl` — Komunikacja między procesami: AIDL. Audyt istniejącej funkcji; wdrożenie tylko brakującego zakresu; test bramki AND-20.

## Backlog stylu ekranów podrzędnych (UI-01–UI-12)

- [x] UI-01: Zapis czterech odpowiedników SVG jako zasobów lokalnych, z oznaczeniem planowanego zakresu.
- [x] UI-02: Wspólny komponent kafelka i karty informacyjnej z ikoną, typografią i kolorem zależnym od motywu.
- [x] UI-03: Natywny schemat przebiegu funkcji, osobna strona statusu i możliwość rozwinięcia ilustracji SVG.
- [ ] UI-04: Przenieść oryginalne cztery PNG z archiwum ZIP do repozytorium (przez autoryzowany upload), zachować SVG i zweryfikować zgodność oraz rozmiar.
- [ ] UI-05: Audyt ekranów istniejących, zrzuty referencyjne i lista migracji z wyłączeniem głównego okna i podglądów legitymacji.
- [ ] UI-06: Migracja ekranów pomocy, informacji i ustawień, bez zmiany tras.
- [ ] UI-07: Migracja ekranów plików, rachunków, podpisów PDF, OCR i dokumentów bez zmiany formularzy.
- [ ] UI-08: Migracja poczty, Nextcloud, kontaktów i kalendarza.
- [ ] UI-09: Migracja ekranów AI wyłącznie w ramach bieżących prac AI i bez blokowania ich funkcjonalności.
- [ ] UI-10: Dostosowanie do jasnego/ciemnego motywu, wysokiego kontrastu, skalowania tekstu, TalkBack, landscape i tabletów.
- [ ] UI-11: Testy renderowania grafik i nawigacji, pomiar płynności i zużycia pamięci; porównanie zrzutów okna głównego przed/po.
- [ ] UI-12: Wdrażanie małymi PR po akceptacji; żadnej globalnej zmiany motywu wpływającej na okno główne.

Priorytet nadal AI. UI-04–UI-12, z wyjątkiem UI-09 w bieżącym zakresie AI, są odłożone. Szkielet nie rejestruje komponentów systemowych i nie wykonuje transferów. Ilustracje są opcjonalne, a brak renderowania SVG nie blokuje tekstu i natywnego schematu.

## Wykonawcza kolejka zadań — 93 × 4

Źródło maszynowe: `obywatel-android/app/src/main/assets/content/android_integration_backlog.json`. Każda z 93 pozycji ma własne kryterium akceptacji i cztery podzadania (A: audyt, B: kontrakt i implementacja, C: testy i bezpieczeństwo, D: aktywacja), łącznie 372 pozycje planistyczne. Nie są to odrębne silniki ani wykonane prace. AND-17 jest częścią bieżącego AI, reszta jest odłożona. Zależności oznaczają planowane bramki wykonawcze, a nie potwierdzone gotowe moduły.

| Grupa | Zależności |
|---|---|
| AND-01 | Brak dodatkowych |
| AND-02 | Brak dodatkowych |
| AND-03 | AND-01 |
| AND-04 | AND-01 |
| AND-05 | AND-02, AND-06 |
| AND-06 | AND-02 |
| AND-07 | Brak dodatkowych |
| AND-08 | Brak dodatkowych |
| AND-09 | AND-16 |
| AND-10 | AND-09 |
| AND-11 | AND-16 |
| AND-12 | Brak dodatkowych |
| AND-13 | Brak dodatkowych |
| AND-14 | AND-12 |
| AND-15 | AND-01, AND-02 |
| AND-16 | Brak dodatkowych |
| AND-17 | Brak dodatkowych |
| AND-18 | AND-20 |
| AND-19 | AND-01, AND-02 |
| AND-20 | AND-12, AND-16 |

### Kryteria poszczególnych funkcji

- [ ] `share_single` — Wybór jednego pliku; odbiorca odczyta wyłącznie wskazany URI.
- [ ] `share_multiple` — Dwa różne pliki i poprawne typy; brak dostępu do plików spoza wyboru.
- [ ] `view_external` — Odbiorca zgodny z MIME; brak odbiorcy nie powoduje awarii.
- [ ] `file_provider` — URI spoza dozwolonego katalogu i próba odczytu bez zgody są odrzucane.
- [ ] `documents_provider` — Systemowy picker widzi wyłącznie jawnie udostępnione zasoby.
- [ ] `saf` — Import z lokalnego oraz chmurowego dostawcy; anulowanie niczego nie zapisuje.
- [ ] `create_document` — Użytkownik wybiera nazwę i miejsce; błąd zapisu nie niszczy oryginału.
- [ ] `open_document` — Wybór jednego pliku z kontrolą MIME i limitu rozmiaru.
- [ ] `open_tree` — Dostęp tylko do wybranego drzewa, cofnięcie uprawnienia obsłużone.
- [ ] `share_receipt` — Wybrany rachunek PDF pozostaje niezmieniony i trafia tylko do wybranego odbiorcy.
- [ ] `share_mail` — Załącznik poczty jest czytelny, ale wiadomość nie wysyła się automatycznie.
- [ ] `share_cloud` — Użytkownik wybiera dostawcę i plik, odmowa lub anulowanie kończy operację.
- [ ] `share_messenger` — Przekazany jest wyłącznie wskazany plik, bez automatycznej wysyłki.
- [ ] `share_print` — Druk obejmuje wskazany dokument po zatwierdzeniu podglądu.
- [ ] `provider_root` — Katalog systemowy nie pokazuje prywatnych danych przy braku zgody.
- [ ] `provider_recent` — Lista ostatnich obejmuje wyłącznie dokumenty nadal dopuszczone do udostępnienia.
- [ ] `provider_search` — Wyniki wyszukiwania nie ujawniają nazw ani treści dokumentów niedostępnych.
- [ ] `provider_receipts` — Wybrane rachunki można odczytać bez ujawniania pozostałych.
- [ ] `provider_signed` — Udostępnienie zachowuje bajty podpisanego dokumentu i jego podpis.
- [ ] `provider_personal` — Brak domyślnego eksportu dokumentów osobistych; wymagany jawny wybór.
- [ ] `provider_church` — Wyłącznie wskazane dokumenty kościelne; brak dostępu do innych grup.
- [ ] `provider_professional` — Wyłącznie wskazane dokumenty zawodowe; zachowane źródło dokumentu.
- [ ] `provider_foundation` — Zakres ograniczony do wybranych plików fundacji, bez danych innych osób.
- [ ] `provider_medical` — Brak domyślnego dostępu do danych zdrowotnych; jawna zgoda na konkretny dokument.
- [ ] `provider_certificates` — Wyłącznie certyfikaty publiczne; klucze prywatne i hasła nigdy nie są eksportowane.
- [ ] `provider_archive` — Wyłącznie wybrane pliki; całe kopie zapasowe nie są automatycznie udostępniane.
- [ ] `provider_attachment` — Załącznik dostępny w systemowym pickerze wyłącznie w dozwolonym zakresie.
- [ ] `provider_revoke` — Po cofnięciu zgody kolejne próby odczytu przez dostawcę są odrzucane.
- [ ] `receive_send` — Pojedynczy plik trafia do podglądu, nie do trwałej ewidencji przed zgodą.
- [ ] `receive_multiple` — Wiele plików można zaakceptować wybiórczo; wadliwy element nie blokuje pozostałych.
- [ ] `receive_view` — Obsługiwany typ otwiera podgląd; nieprawidłowy URI jest odrzucany.
- [ ] `receive_save` — Zapis dopiero po wyborze kategorii i zatwierdzeniu; duplikat jest wykrywany.
- [ ] `receive_ocr` — Rozpoznane pola są propozycją i wymagają sprawdzenia przed zapisem.
- [ ] `receive_sign` — Podpisanie odebranego PDF wymaga wyboru certyfikatu i potwierdzenia.
- [ ] `receive_verify` — Raport odróżnia podpis poprawny, niepoprawny i niezweryfikowany.
- [ ] `receive_edit` — Zmiany wymagają zatwierdzenia, oryginał pozostaje dostępny.
- [ ] `receive_print` — Podgląd i wybór stron przed drukiem; anulowanie bez skutków.
- [ ] `receive_qr` — Transfer sprawdza integralność, odbiorcę, rozmiar i jawne potwierdzenie.
- [ ] `print_framework` — Adapter drukowania poprawnie obsługuje zakres stron i anulowanie.
- [ ] `pdf_sign` — PAdES nie ujawnia klucza, a podpisany PDF przechodzi niezależną walidację.
- [ ] `pdf_verify` — Uszkodzony lub niezweryfikowany podpis nie jest oznaczany jako poprawny.
- [ ] `photo_picker` — Dostęp tylko do wskazanego obrazu, bez zbędnych uprawnień do galerii.
- [ ] `camera_scan` — Odmowa aparatu i przerwanie skanu nie zapisują pustego dokumentu.
- [ ] `contacts` — Wybiórczy import/eksport z potwierdzeniem; brak dostępu przy odmowie.
- [ ] `vcard` — Test importu i eksportu vCard, znaków polskich i wykrywania duplikatów.
- [ ] `calendar` — Wydarzenie zawiera prawidłowe daty i strefę; zapis dopiero po akceptacji.
- [ ] `autofill` — Wyłącznie rozpoznane pola i potwierdzony odbiorca; brak automatycznego ujawnienia.
- [ ] `credential_manager` — Sprawdzenie wersji Androida i dostawcy; sekrety nie trafiają do logów.
- [ ] `shortcuts` — Dozwolone trasy działają po odblokowaniu; nieznane trasy odrzucone.
- [ ] `widgets` — Widżet zmienia rozmiar i respektuje motyw, nie pokazuje danych osobowych.
- [ ] `quick_settings` — Kafelek nie obchodzi blokady; stan nieaktywnej usługi jest czytelny.
- [ ] `biometric` — Odmowa, anulowanie i brak biometrii zachowują dotychczasową blokadę.
- [ ] `keystore` — Klucze nieeksportowalne, obsługa unieważnienia bez utraty kontroli dostępu.
- [ ] `work_manager` — Unikalna praca z ograniczeniami i ponawianiem; brak duplikacji skutków.
- [ ] `bluetooth` — Jawny odbiorca i zgoda; brak uprawnień nie uruchamia transferu.
- [ ] `ble` — Walidacja sesji i odbiorcy, obsługa przerwania i limitów danych.
- [ ] `nfc` — Jawne potwierdzenie wymiany, brak przesyłania prywatnych danych w tle.
- [ ] `app_links` — Zweryfikowana domena i dozwolona trasa; bez automatycznych skutków.
- [ ] `deep_links` — Niepoprawne argumenty i prywatne trasy bez odblokowania są odrzucane.
- [ ] `asr` — Transkrypcja po zgodzie na mikrofon; anulowanie i niedostępny silnik obsłużone.
- [ ] `tts` — Odczyt tekstu, przerwanie odtwarzania i stan niedostępnego silnika obsłużone.
- [ ] `content_provider` — Brak nieautoryzowanego odczytu, zapisu i ujawnienia metadanych.
- [ ] `aidl` — Wyłącznie autoryzowany klient i dozwolone operacje; brak dowolnego wykonania.
- [ ] `notifications` — Powiadomienie nie ujawnia treści wrażliwych na ekranie blokady.
- [ ] `maps` — Przekazywany jest wyłącznie jawnie wybrany adres; brak aplikacji obsłużony.
- [ ] `editors` — Edytor otrzymuje wybrany plik; zmieniony wynik importowany po zatwierdzeniu.
- [ ] `widget_identity` — Na pulpicie wyłącznie ikona i etykieta, dokument po odblokowaniu.
- [ ] `widget_receipt` — Skrót otwiera formularz rachunku, nie wystawia go samodzielnie.
- [ ] `widget_scan` — Skrót otwiera skanowanie z kontrolą uprawnień aparatu.
- [ ] `widget_sign` — Skrót otwiera wybór PDF; podpis wyłącznie po potwierdzeniu.
- [ ] `widget_owd` — Skrót otwiera ekran OWD; transfer wymaga jawnego wyboru.
- [ ] `widget_mail` — Skrót otwiera pocztę po blokadzie, bez treści na pulpicie.
- [ ] `widget_transactions` — Skrót otwiera rejestr po odblokowaniu, bez ujawniania salda.
- [ ] `widget_documents` — Skrót otwiera katalog po odblokowaniu, bez nazw dokumentów na pulpicie.
- [ ] `shortcut_receipt` — Przytrzymanie ikony umożliwia przejście do formularza rachunku.
- [ ] `shortcut_scan` — Skrót uruchamia ekran skanowania, nie aparat bez kontroli uprawnień.
- [ ] `shortcut_sign` — Skrót otwiera wybór PDF, bez automatycznego podpisywania.
- [ ] `shortcut_identity` — Skrót otwiera dokument tożsamości dopiero po odblokowaniu.
- [ ] `nextcloud_files` — Wybrany plik jest synchronizowany tylko z autoryzowanym serwerem.
- [ ] `nextcloud_contacts` — CardDAV: wykrywanie duplikatów i konfliktów, bez cichego nadpisania.
- [ ] `nextcloud_calendar` — CalDAV: test stref czasowych, konfliktu i duplikatu wydarzenia.
- [ ] `nextcloud_tables` — Odczyt i zatwierdzony zapis tylko do wybranej tabeli; obsługa konfliktu.
- [ ] `gmail` — Wybrany załącznik trafia do szkicu; brak automatycznego wysłania.
- [ ] `thunderbird` — Wybrany załącznik przekazywany przez obsługiwany intent; brak klienta obsłużony.
- [ ] `word` — Plik otwiera się w zgodnym edytorze, wynik wymaga ponownego zatwierdzenia.
- [ ] `collabora` — Plik lokalny otwierany przez URI o minimalnym zakresie; oryginał zachowany.
- [ ] `acrobat` — PDF otwiera się w zgodnym czytniku bez modyfikacji oryginalnego pliku.
- [ ] `termux` — Wyłącznie jawnie dozwolone operacje; brak arbitralnych poleceń powłoki.
- [ ] `tasker` — Jawna zgoda i lista dozwolonych operacji, odwołanie blokuje kolejne żądania.
- [ ] `macrodroid` — Autoryzowane wyzwalacze bez dostępu do prywatnych dokumentów domyślnie.
- [ ] `quick_share` — Wybór odbiorcy przez system; anulowanie i brak usługi obsłużone.
- [ ] `chatgpt` — Wyłącznie wybrane dane po potwierdzeniu; brak automatycznego przekazywania dokumentów.
- [ ] `autopilot` — Wykorzystanie istniejącego kontraktu Bridge, autoryzacja i ochrona przed replay.

Szkielet: wyszukiwarka integracji, licznik pasujących funkcji, ikony sześciu kategorii, indywidualne kryteria, zależności i cztery etapy pracy na stronach „W przygotowaniu”. Żadna funkcja nie jest aktywowana. Ekran główny pozostaje poza zakresem.
