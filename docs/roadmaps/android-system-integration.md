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

W Ustawienia → Komunikacja i integracje pojawia się sekcja planowanych rozszerzeń z oznaczeniem „W przygotowaniu”. Żaden wpis nie wykonuje operacji. Po ukończeniu AI i spełnieniu kryteriów aktywację realizować odrębnymi PR. Priorytety P1–P3 są kolejnością wewnątrz odłożonego backlogu, nie wyższą od AI.
