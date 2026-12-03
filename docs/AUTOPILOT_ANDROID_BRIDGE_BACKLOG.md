<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Super Apka — AutoPilot Android Bridge (AB-01–AB-24)

Status: plan do realizacji, wszystkie zadania otwarte. Super Apka w istniejącym module `obywatel-android/app` ma być lokalnym mostem do autoryzowanych funkcji Androida i własnych aplikacji użytkownika. Nie tworzyć osobnej aplikacji towarzyszącej bez decyzji właściciela. Nie zmieniać zakresu PR #285 (animacje). Protokół 1.0; powiązanie z planowanym AutoPilot 0.40, portfolio, Watchdog, Recovery i Artifact Transfer. Nie zakładać, że host ChatGPT ma dostęp do LAN, localhost, Binder lub ADB.

## A. Kontrakt i bezpieczeństwo — P0
- [ ] AB-01: Inwentaryzacja rzeczywistych modułów i funkcji Super Apki; mapa kodu i uprawnień, odczyt HEAD, minSdk 26 i targetSdk 35 zweryfikować ponownie. Akceptacja: mapa kodu z SHA.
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
