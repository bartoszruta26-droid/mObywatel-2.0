<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# AB-01 / AB-25 — inwentaryzacja i decyzja architektoniczna

Stan odczytu: 2026-12-04. Baza Android: `c534132959d792bdec35960c1122ce509122b79c` (main), kompletne drzewo, bez odczytu zawartości prywatnych dokumentów lub magazynów poświadczeń. Ta mapa identyfikuje pliki; sama obecność pliku nie dowodzi dostępności funkcji na urządzeniu.

## Mapa istniejących komponentów

| Ścieżka w repozytorium | Blob SHA |
|---|---|
| `obywatel-android/app/build.gradle.kts` | `b8754f2045b6915071bf48d47bb3ea4c8b9ffa46` |
| `obywatel-android/app/src/androidTest/AndroidManifest.xml` | `d5187ba95e020360390c7f1b5b2d9139e099e61b` |
| `obywatel-android/app/src/main/AndroidManifest.xml` | `11286c60bd58f24412ef8d46066d39de9fb16ab3` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/DocumentOriginalAttachments.kt` | `3ab0c380639a3fb99a2c8cd0f3ff2d23b5c64693` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/DocumentRouteRegistry.kt` | `125946c02126877b57db88308ecbf14c376ba66e` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/LocalPadesSigner.kt` | `2b642d14b6b303733d4b0ef1bba4af90a329b476` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/MainActivity.kt` | `2f092507a1c60df3eb00c896efa243ae029379ba` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/OfficialDocumentStore.kt` | `12dfb0160dc84dcff624aa3f18fe30ff0cff6b74` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/OwdReplayStore.kt` | `24ca1226502298fccf0cd35c91aca29552261e02` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/PublicServicesBrowserScreen.kt` | `76fd9d031e70a2643fb19f7d10c9238005a4acb4` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/data/ImportedDocumentStore.kt` | `d8602e74ba15a2ef310a1612b0dd2cd830f5f320` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/documentprocessing/DocumentOcrFieldExtractor.kt` | `65c43a12e4dc6947ba3683c42ad80e2f788a0126` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/documentprocessing/DocumentProcessingContracts.kt` | `02c109043a971d8c90e4d94721c57d2b431d45da` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/documentprocessing/DocumentProcessingEngine.kt` | `c94427ae8fd2503522f569a2664888cb82427bf0` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/documentprocessing/EditableDocxExporter.kt` | `ef5e66ebb535dc4ff5229e7e8dee203efe15f3e0` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/network/studiaonline/StudiaOnlineCredentialStore.kt` | `564861cdb700b496a0ff2a1d7442d600cbaebc38` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/network/tor/StudiaOnlineSafStore.kt` | `d7601dd8a9e59bde936c0ec2778ae16530f2b0e7` |
| `obywatel-android/app/src/main/java/pl/gov/obywatel/android/network/tor/TorClientSettingsScreen.kt` | `994a4cc484fb547204ced41325cecb9cd31b68ef` |

### Potwierdzone odczytem treści

- `app/build.gradle.kts` (b8754f2045b6915071bf48d47bb3ea4c8b9ffa46): namespace pl.gov.obywatel.android, applicationId pl.gov.obywatel.android.prototype, minSdk 26, targetSdk 35; istnieje lifecycle-runtime-ktx 2.8.7. Wersję AndroidX WebKit ustalić dopiero, gdy okaże się wymagana; podstawowy WebView jest w SDK Android.
- `AndroidManifest.xml` (11286c60bd58f24412ef8d46066d39de9fb16ab3): INTERNET; FileProvider o authorities ${applicationId}.ocrfiles, exported=false, grantUriPermissions=true; MainActivity nieeksportowana, istnieją aliasy launchera. Nie rozszerzać eksportu aktywności, uprawnień, FileProvider ani dostępu do plików.
- `PublicServicesBrowserScreen.kt` (76fd9d031e70a2643fb19f7d10c9238005a4acb4): wyszukiwanie, kategorie, ulubione w preferences public_services_browser; kliknięcie używa ACTION_VIEW i startActivity. To katalog linków, nie osadzony silnik przeglądarkowy. Zachować zewnętrzną ścieżkę logowania; nowy ekran przeglądarki ma być oddzielny.
- Brak plików o nazwie Bridge w drzewie tego SHA. Brak dowodu działającego transportu AutoPilot, połączenia urządzenia albo autoryzacji sieciowej.

## Decyzja AB-25: silnik i pochodzenie

| Kandydat | Odczytane dowody | Decyzja |
|---|---|---|
| [Via](https://github.com/tuyafeng/Via/tree/b74f5931189592bfe1cbe4ea5f1b847a8ebd862b) | publiczny opis repo: localization; GitHub nie zwraca licencji repozytorium | NO-GO dla importu kodu/zasobów/aplikacji; wyłącznie funkcjonalna inspiracja |
| [Lightning](https://github.com/anthonycr/Lightning-Browser/tree/ac0f22200d72023fca00e2065586f881558c5b7e) | metadane GitHub MPL-2.0 | warunkowy kandydat; bez importu do czasu audytu licencji poszczególnych plików i zależności |
| Własny Android WebView | API systemowe, minSdk projektu 26 | GO dla własnego ograniczonego prototypu; bez zewnętrznego kodu/zasobów; wymagane testy bezpieczeństwa |

Nie dodano żadnej biblioteki ani pliku binarnego; SBOM nowych zależności = brak nowych zależności na tym etapie. Przed dodaniem AndroidX WebKit lub innej biblioteki obowiązuje osobny audyt wersji, licencji, CVE oraz SBOM.

## Granice wykonania

- Manualny moduł WWW: oddzielny ekran, widoczny adres, nie przekazuje dokumentów, certyfikatów, danych medycznych, haseł i OTP; brak automatycznego logowania, zdalnej powłoki, prywatnego DOM, ciasteczek i dowolnego JS bridge.
- Pierwszy protokół Bridge: syntetyczne health/capabilities, nie jest usługą sieciową. Przed transportem obowiązują AB-03–06; rzeczywiste połączenie wymaga osobnego parowania, relay i zgody.
- Zewnętrzny mechanizm systemowy pozostaje ścieżką dla usług wymagających uwierzytelnienia. Nie modyfikować dokumentów, ich oznaczeń ani grafiki; nie deklarować statusu urzędowego.
- AB-01: mapa potwierdzona; AB-25: decyzja GO dla własnego prototypu, NO-GO import Via, audyt jakiejkolwiek nowej zależności pozostaje bramką.
