<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# Odłożony plan wdrożenia audytu funkcjonalnego V2

Status: backlog odłożony na później, bez rozpoczęcia implementacji. Decyzja właściciela z 2026-12-02. Niezależny od bieżącego PR #285 i harmonogramów AI. Zachowano oryginalną numerację audytu. G-01 i G-02 wyłączone z zakresu na życzenie właściciela; pozostaje związane z tym ryzyko dostępu do danych na odblokowanym urządzeniu. Nie oznacza to akceptacji bezpieczeństwa do publicznego wydania.

Przed rozpoczęciem każdego zadania porównać audyt z aktualnym main i otwartymi PR, ustalić braki, kryteria akceptacji oraz migrację. Audyt statyczny nie potwierdza aktualnego stanu działania.

## Etap A — ochrona danych i migracja
- [ ] G-03 (P0): FLAG_SECURE na ekranach wrażliwych, ochrona podglądu ostatnich aplikacji, konfiguracja pozostałych ekranów; test zrzutów.
- [ ] G-04 (P0): jawne pochodzenie i status dokumentu (prywatny, organizacyjny, importowany urzędowy, zweryfikowane poświadczenie); trwałe oznaczenia lokalnie generowanych dokumentów w UI, PDF i QR, bez sugerowania państwowego wystawcy; recenzja prawna symboli i szablonów; test nieusuwalnych oznaczeń.
- [ ] G-08 (P0): pełne i selektywne szyfrowane kopie danych, formularzy, grafik, certyfikatów i konfiguracji AI; AES-256-GCM, Argon2id lub odpowiednio skonfigurowany PBKDF2, wersjonowanie, integralność, limity importu, atomowe przywracanie; klucze nieeksportowalne obsłużyć przez ponowną aktywację. Test czystej instalacji, uszkodzenia i migracji schematu.
- [ ] G-05 (P0): niezależna marka i identyfikator pakietu; komunikat o braku powiązania z COI; zmiana applicationId dopiero po zweryfikowanej migracji G-08.
- [ ] G-14 (P0): polityka prywatności, administrator, eksport i usuwanie danych wraz z cache i kluczami, zgody sieciowe, szczególna ochrona danych dzieci i zdrowia; test usunięcia.

## Etap B — dokumenty i Android
- [ ] G-06 (P1): wspólny model wystawcy, pochodzenia, dat wystawienia i ważności, statusu, historii i podpisów; widok wygasających w 90 dni; migracja i testy granic dat.
- [ ] G-07 (P1): WorkManager, kanały i uprawnienia powiadomień, przypomnienia 90/30/7/1 dzień, certyfikaty, płatności i terminy; prywatne komunikaty, test restartu i oszczędzania baterii.
- [ ] G-09 (P1): podpisane JWS, exp, nonce, skrót treści, zaufanie wystawcy, weryfikacja QR i X.509; rozróżnienie własnych poświadczeń i państwowych; test manipulacji, wygaśnięcia i powtórzeń.
- [ ] G-10 (P1): SEND/VIEW PDF i obrazów, bezpieczna walidacja importu, skróty, widżety, deep links, udostępnianie; ograniczenie zbędnych aliasów; brak ujawniania danych wrażliwych w widżetach.
- [ ] G-11 (P1): szyfrowany indeks pełnotekstowy pól i OCR, normalizacja diakrytyków, tolerancja literówek, lokalne wyszukiwanie semantyczne AI; test trafności i braku jawnego indeksu.

## Etap C — języki, dostępność, agent
- [ ] G-12 (P1): strings.xml, PL/EN/UA i rozszerzalność, język per aplikacja, regionalne daty i waluty, tłumaczenia formularzy, OCR i głosu; lint i testy językowe. Rozpocząć przed masową rozbudową UI.
- [ ] G-13 (P1): skala tekstu do 200%, kontrast AA, TalkBack, fokus, semantyka, redukcja ruchu i wysoki kontrast; testy dostępności.
- [ ] G-18 (P1): przewodniki zdarzeń życiowych, checklisty, terminy, wzory pism i oficjalne linki; integracja z LLM, OCR, STT i TTS; zatwierdzanie przez użytkownika przed wysłaniem, bez deklarowania niedostępnego SSO.

## Etap D — architektura i jakość
- [ ] G-19 (P1): opcjonalne moduły Gradle finansów, Tor, edukacji, darowizn i innych funkcji pobocznych; zachować funkcjonalność aplikacji głównej; wariant core i pomiary rozmiaru APK.
- [ ] G-15 (P1): R8 i shrinkResources z regułami keep, Lint, detekt, SCA/Dependabot, SBOM CycloneDX, aktualizacja zależności i weryfikacja targetSdk, wersjonowanie semantyczne; test wydania i blokowanie istotnych podatności. Po modularizacji, podstawowe kontrole CI można wdrożyć wcześniej.
- [ ] G-20 (P1): lokalna diagnostyka awarii, renderowania, magazynów, modeli AI i integralności; raport przeglądalny, anonimizowany, wysyłany tylko za zgodą; domyślnie bez telemetrii.

## Etap E — interoperacyjność
- [ ] G-16 (P2): OpenID4VCI/VP, SD-JWT VC lub ISO 18013-5 stosownie do rodzaju poświadczenia, selektywne ujawnianie, QR/BLE, zgodność z EUDI po weryfikacji aktualnych standardów; test interoperacyjności.
- [ ] G-17 (P3, warunkowo): NFC e-dowodu, CAN/PIN, uwierzytelnienie i podpis osobisty wyłącznie przy dostępności odpowiednich bibliotek, uprawnień i niezależnego audytu.

## Wspólne wymagania
Każdy moduł ma osobne rozwijane ustawienia, edytory dokumentów zachowują sekcje OCR, dane, podgląd, eksport. Nie powielać istniejących funkcji. Każde zadanie realizować w odrębnym PR lub logicznym zestawie zmian, z testami jednostkowymi i GUI, udokumentowaną migracją oraz weryfikacją CI. Nie oznaczać jako ukończone bez dowodów. Brak automatycznego uruchamiania tego backlogu; rozpoczęcie na osobne polecenie właściciela.
