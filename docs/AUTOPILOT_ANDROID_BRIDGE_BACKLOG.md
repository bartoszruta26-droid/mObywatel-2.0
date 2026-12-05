<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Super Apka — AutoPilot Android Bridge (AB-01–AB-36)

Status: plan do realizacji; bieżące dowody w sekcji postępu. Super Apka w istniejącym module `obywatel-android/app` ma być lokalnym mostem do autoryzowanych funkcji Androida i własnych aplikacji użytkownika. Nie tworzyć osobnej aplikacji towarzyszącej bez decyzji właściciela. Nie zmieniać zakresu PR #285 (animacje). Protokół 1.0; powiązanie z planowanym AutoPilot 0.40, portfolio, Watchdog, Recovery i Artifact Transfer. Nie zakładać, że host ChatGPT ma dostęp do LAN, localhost, Binder lub ADB.

## A. Kontrakt i bezpieczeństwo — P0
- [x] AB-01: Inwentaryzacja rzeczywistych modułów i funkcji Super Apki; mapa kodu i uprawnień, odczyt HEAD, minSdk 26 i targetSdk 35 zweryfikować ponownie. Akceptacja: mapa kodu z SHA.
- [ ] AB-02: Wersjonowany manifest capabilities i schemat polecenia/odpowiedzi JSON; typowane argumenty, result/error, requestId, sessionId, operationKey, termin i wersja. Akceptacja: walidacja poprawnych i błędnych komunikatów oraz zgodność wersji.
- [ ] AB-03: Parowanie z autoryzowanym klientem/serwerem za zgodą na urządzeniu, zaufane klucze w Android Keystore, wzajemne uwierzytelnienie i TLS; bez publicznego portu, bez sekretów w Git. Akceptacja: obcy klient odrzucony, odwołanie klucza działa.
- [ ] AB-04: Lokalna polityka uprawnień per operacja, aplikacja, sesja i czas; deny-by-default; bez arbitralnych komend shell. Akceptacja: brak zgody, niezgodny zakres i wygasłe uprawnienie — odmowa.
- [ ] AB-05: Ochrona przed replay i duplikatami (nonce, TTL, związanie z sesją i skrótem żądania); trwały operationKey. Akceptacja: powtórzenie nie powtarza efektu, zmienione żądanie z tym samym kluczem odrzucone.
- [ ] AB-06: Granice prywatności: odseparować dokumenty, dane zdrowotne, certyfikaty, poświadczenia, kody OTP i klucze od Bridge; domyślnie brak odczytu/eksportu danych osobowych. Nie omijać blokady urządzenia, zabezpieczonych ekranów ani uwierzytelnienia. Akceptacja: negatywne testy dostępu i redakcji.

## B. Transport i kolejka — P0/P1
- [ ] AB-07: Wewnętrzny Kotlin BridgeService/rejestr handlerów, nieeksportowany domyślnie; rozdzielić warstwę aplikacyjną od UI. Akceptacja: health i capabilities działają lokalnie bez sieci.
- [ ] AB-08: Uwierzytelniony outbound HTTPS do jawnie skonfigurowanego zaufanego relay/MCP; negocjacja wersji, polling z limitami lub opcjonalny WebSocket. Akceptacja: rzeczywisty transport testowy, brak bezpośredniego wystawiania urządzenia do internetu. Brak relay = HANDOFF_READY.
- [ ] AB-09: Opcjonalny lokalny Binder/AIDL dla własnych autoryzowanych aplikacji; jawne exported, permission i weryfikacja tożsamości wywołującego (podpis/allowlista stosownie do relacji). Akceptacja: nieuprawniona aplikacja nie może wywołać handlera.
- [ ] AB-10: Trwała kolejka w Room, stany RECEIVED/WAIT_CONFIRMATION/RUNNING/VERIFY_PENDING/SUCCEEDED/FAILED/CANCELLED/UNKNOWN; CAS, idempotencja, korelacja. Akceptacja: restart procesu bez podwójnego wykonania.
- [ ] AB-11: Watchdog, reconnect, backoff, Retry-After, timeout, anulowanie, kwarantanna nieznanego skutku; weryfikacja przed ponowieniem. Akceptacja: test utraty sieci i przerwanej operacji.
- [ ] AB-12: Cykl życia zgodny z Androidem: WorkManager dla odraczalnej pracy, foreground service tylko dla uzasadnionych operacji zgodnych z ograniczeniami systemu; widoczna kontrola i stop. Akceptacja: test API 26/30/34/35, blokada, oszczędzanie energii, restart.

## C. Sterowanie i funkcje Super Apki — P1
- [ ] AB-13: Read-only health/capabilities/device diagnostics — wersja, dostępność funkcji, błędy aplikacji, zanonimizowane metryki; bez niepotrzebnych identyfikatorów. Akceptacja: rzeczywiste odczyty i brak telemetrii bez zgody.
- [ ] AB-14: Otwieranie własnych ekranów i autoryzowanych aplikacji przez jawne Intents/deep links i ograniczoną listę pakietów; obsługa niedostępności. Akceptacja: zablokowane nieznane cele, brak uprawnień nie jest sukcesem.
- [ ] AB-15: Wewnętrzne operacje UI i ustawień Super Apki przez typowane handlery/ViewModel, a nie współrzędne ekranu. Akceptacja: stan i odczyt po zmianie; funkcje wrażliwe wymagają potwierdzenia.
- [ ] AB-16: Adaptery własnych aplikacji (MALP/MPD, Hive Monitor, Monitor, Moodle Maker) przez ich autoryzowane API/Intents, o ile istnieją; nie przypisywać możliwości bez dowodu. Akceptacja: co najmniej jeden rzeczywisty adapter na środowisku testowym.
- [ ] AB-17: Testowanie Android UI przez ADB/UI Automator wyłącznie w autoryzowanym środowisku developerskim, z danymi testowymi; nie dodawać zdalnej powłoki ani nie używać usług dostępności do obchodzenia zabezpieczeń. Akceptacja: test na emulatorze i urządzeniu, oddzielny wariant debug.
- [ ] AB-18: Panel Bridge: status połączenia, parowanie, zakres zgód, lista aplikacji/operacji, kolejka, historia, odwołanie uprawnień i awaryjny stop. Akceptacja: widoczność dla użytkownika, testy TalkBack, odłączenie unieważnia sesję.

## D. Pliki, AI i współpraca z AutoPilotem — P1/P2
- [ ] AB-19: Import/eksport przez SAF i FileProvider z ograniczonym URI; wybór konkretnych plików przez użytkownika, typ, rozmiar, SHA-256, zakaz dowolnego dostępu do systemu plików. Akceptacja: test nieprawidłowego URI i integralności.
- [ ] AB-20: Artifact Transfer: udokumentowany autoryzowany transport bajtów do wykonawcy GitHub, odczyt kontrolny i receipt z commit SHA; nie mylić fileId/URL z plikiem. Akceptacja: niesensytywny PNG lub dokument testowy z identycznym SHA-256 po zapisie.
- [ ] AB-21: Rejestr lokalnych możliwości AI: OCR/STT/TTS/ONNX/LLM wyłącznie jeśli istnieją i są faktycznie dostępne; limity czasu, pamięci i energii; pomiar CPU/GPU/NPU bez deklaracji niezweryfikowanej akceleracji. Akceptacja: health i jeden test rzeczywistego lokalnego wykonawcy, bez danych wrażliwych.
- [ ] AB-22: Kontrakt wzajemny z github-autopilot: discovery, authorization, dispatch, status, cancel, verify i receipt; adapter MCP/HTTPS po stronie zaufanego relay, nie zakładać natywnego wtyczkowego dostępu do telefonu. Akceptacja: wspólny kontrakt i test zgodności.
- [ ] AB-23: Audyt bezpieczeństwa i testy integracyjne: replay, podszywanie, malformed JSON, blokada urządzenia, brak sieci, wygasła zgoda, przerwanie, konflikt, eksport, odwołanie, redakcja logów. Akceptacja: CI i testy negatywne, brak wycieku sekretów; żadne automatyczne czynności finansowe, medyczne, urzędowe, logowanie, podpisy lub wysyłka danych wrażliwych bez osobnego świadomego zatwierdzenia; nie implementować obchodzenia zabezpieczeń.
- [ ] AB-24: Pilotaż E2E: AutoPilot → autoryzowany relay → Super Apka → health/capabilities → jedna dozwolona czynność testowa → odczyt stanu/receipt → opcjonalny bezpieczny plik GitHub → raport. Akceptacja: rzeczywiste urządzenie i zweryfikowany wynik; bez działającego transportu status NOT_RUN, nie DONE.

## Zależności i wykonanie
AB-01–06 przed udostępnieniem transportu, AB-07–12 przed zdalnymi mutacjami, AB-13 i AB-18 jako pierwszy bezpieczny MVP, AB-19–24 po potwierdzeniu zakresu. Zadania realizować przyrostowo na osobnej gałęzi z commitem, testem i odczytem kontrolnym. Każde ma stałe ID, zależności, dowód, status i checkpoint. Nie włączać tego epiku automatycznie do wcześniejszego odłożonego backlogu audytu V2, nie scalać z PR #285. Urządzenie właściciela i rzeczywisty relay wymagają osobnej konfiguracji i zgody. Nie instalować usług i nie zmieniać harmonogramów w ramach samego planu. GitHub Issues wyłączone — ten plik jest rejestrem zadań.

Dokumentacja Android:
- https://developer.android.com/guide/topics/manifest/service-element
- https://developer.android.com/privacy-and-security/security-tips
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/training/package-visibility/automatic

## E. Wbudowana przeglądarka i integracja AutoPilot — AB-25–AB-36 (nowe, otwarte)

Cel: moduł przeglądarki wewnątrz Super Apki, z funkcjonalnością lekkiej Via Browser oraz autoryzowanym kanałem komunikacji AutoPilot. Nie tworzyć kopii oficjalnego mObywatela ani nie utożsamiać lokalnego podglądu z dokumentem urzędowym.

Źródła: [tuyafeng/Via](https://github.com/tuyafeng/Via) — oficjalne repo lokalizacji, nie potwierdzono pełnego kodu/SDK ani licencji na integrację aplikacji; Via korzysta z Android WebView. [Lightning Browser](https://github.com/anthonycr/Lightning-Browser) — pełniejszy kandydat Kotlin, MPL-2.0, wymaga audytu konkretnych plików, zależności i zgodności licencji przed importem. Domyślna ścieżka: własny moduł AndroidX WebKit/WebView, bez kopiowania zastrzeżonego kodu, APK, znaków lub zasobów Via. Osobny wybór oryginalnego SDK wyłącznie po potwierdzeniu zgody/licencji.

- [x] AB-25 P0 — Audyt źródeł Via, alternatywy Lightning i AndroidX WebKit; przypiąć SHA, licencje, SBOM, minSdk/targetSdk i decyzję GO/NO-GO. Akceptacja: udokumentowane pochodzenie; brak licencji oznacza własną implementację.
- [ ] AB-26 P1 — Moduł przeglądarki osadzony w Super Apce: osobny ekran/nawigacja, pasek adresu HTTPS, wstecz/dalej/odśwież/zatrzymaj, postęp, stan offline/błąd, dostępność. Akceptacja: test emulatora na publicznej stronie testowej.
- [ ] AB-27 P1 — Karty, zakładki, historia opcjonalna, wyszukiwanie na stronie, motyw jasny/ciemny, orientacja i obsługa tabletu. Akceptacja: testy lokalne i Compose, czyszczenie danych.
- [ ] AB-28 P0 — Izolacja przeglądarki od dokumentów, certyfikatów i danych aplikacji; blokada niebezpiecznych schematów/plików, brak dowolnego JS bridge, błędy TLS kończą nawigację, ograniczone uprawnienia witryn, aktualny WebView. Akceptacja: testy negatywne, brak dostępu do danych aplikacji.
- [ ] AB-29 P1 — Kontrolowane pobieranie plików publicznych przez SAF/DownloadManager, potwierdzenie użytkownika, limity, MIME, hash, bez automatycznego uruchamiania. Akceptacja: plik testowy i kontrola integralności.
- [ ] AB-30 P0 — Typowane capabilities browser.health, browser.openPublicUrl, browser.status, browser.cancel; ograniczona lista publicznych/testowych domen, jawne zgody per sesja, bez dowolnych skryptów, DOM prywatnych sesji i dostępu do ciasteczek. Zależność AB-02–08, AB-22, AB-28. Akceptacja: zgodność kontraktu z klientem AutoPilot.
- [ ] AB-31 P1 — Panel połączenia AutoPilot w Super Apce: parowanie, zakres, status, historia operacji, rozłączenie i STOP; identyfikatory korelacji, receipt, błędy i odmowy. Zależność AB-18, AB-22, AB-30. Akceptacja: autoryzowana sesja i skuteczne odwołanie.
- [ ] AB-32 P1 — Przekazywanie niesensytywnych wyników/plików testowych przez istniejący Artifact Transfer, z korelacją żądania i SHA-256; bez przesyłania historii prywatnej, danych logowania lub treści formularzy. Zależność AB-19/20, AB-29/30. Akceptacja: odczyt kontrolny i receipt.
- [ ] AB-33 P0 — Model zagrożeń: niezaufana treść WWW nie staje się instrukcją, zakaz przechwytywania haseł/OTP, automatyzacji logowania i obchodzenia zabezpieczeń. Usługi publiczne z uwierzytelnieniem otwierać za pomocą bezpiecznego zewnętrznego mechanizmu systemowego, nie przejmować sesji. Akceptacja: testy przekierowań, prompt injection, odwołania zgód i izolacji.
- [ ] AB-34 P1 — Testy wydajności i dostępności: API 26/30/34/35, mały ekran/tablet, TalkBack, pamięć, cykl życia kart, brak sieci. Akceptacja: raport rzeczywistych pomiarów, brak sprzętu = NOT_RUN.
- [ ] AB-35 P1 — E2E AutoPilot → autoryzowany relay → Super Apka → browser.health → otwarcie publicznej testowej strony po zgodzie → status/receipt → anulowanie/rozłączenie. Akceptacja: rzeczywisty transport i emulator/urządzenie, test odmowy; bez transportu HANDOFF_READY.
- [ ] AB-36 P1 — Integracja rejestrów i wydania: uzgodnić kolejkę AutoPilot PR #41 (AP-046 i nowe AP-069–072) z AB-25–35; aktualizować checkpoint obu repo po potwierdzonym dowodzie; bez samoczynnego scalania, publikacji lub włączania usługi. Akceptacja: wspólny kontrakt, CI i odczyt obu repozytoriów.

Zależności: AB-25 i AB-28 przed importem/udostępnieniem przeglądarki; AB-26/27/29 przed pilotażem; AB-30–33 po bramkach bezpieczeństwa A/B oraz wspólnym kontrakcie AB-22; AB-34–36 przed wydaniem. Istniejące AB-01–24 pozostają bez zmian, nowe zadania nie są ukończone.

Powiązane PR: #219 (blueprint AI), #236 (kontrakt LLM), #237/#272 (autoryzacja narzędzi), #254 (agent formularzy), #286 (asystent/dyktowanie). Zależności planistyczne, nie polecenie zmiany istniejących gałęzi kodu; PR #285/#288 zachowują zakres animacji i nie blokują modułu przeglądarki.

## Postęp 2026-12-04
- AB-01 i AB-25: [mapa komponentów i decyzja silnika](AUTOPILOT_ANDROID_BRIDGE_AUDIT.md). Baza `c534132959d792bdec35960c1122ce509122b79c`. AB-25 nie autoryzuje importu zewnętrznego kodu; audyt nowych zależności nadal wymagany.
