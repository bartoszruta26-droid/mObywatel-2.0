<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# REF-05 — podział repozytorium poczty przychodzącej

Baza: `a60494120ca10723c2f9f6cbfba066c6d448f2b1`. Gałąź: `refactor/mail-models-transport-policy-20261210`.

Rozdzielono istniejące modele wiadomości, identyfikator cache i zakres stronicowania do MailIncomingModels.kt, a konfigurację IMAP/TLS i diagnostykę do MailIncomingConnectionPolicy.kt. Repozytorium zachowuje wszystkie dotychczasowe operacje. Przeniesione ciała deklaracji są identyczne; importy rozdzielone według potrzeb. Główny plik: 546 → 483 linii; modele: 29, polityka: 46. Liczenie obejmuje końcowy pusty wiersz. Nie jest to pomiar szybkości.

Dodano regresję izolacji właściwości sesji, portu niestandardowego TLS i niepoprawnych numerów portu. Weryfikacja statyczna zakresu, kompilacja i testy CI pozostają do wykonania. Nie zmieniono protokołów, weryfikacji certyfikatów, przechowywania danych, treści wiadomości ani zakresu synchronizacji. Nie testowano konta o2.

## Aktualizacja kolejki REF-05

- REF-05a: wydzielenie modeli i polityki połączeń — kod na gałęzi, oczekuje na CI.
- REF-05b: wydzielenie stanu formularzy poczty i jawnych akcji — plan.
- REF-05c: testy odbioru na autoryzowanym koncie testowym, TLS/STARTTLS, POP3/SMTP — otwarte.
- REF-05d: rozdzielenie synchronizacji, indeksu i renderowania MIME po przeglądzie zależności — plan.
- REF-05e: dalsza modularizacja AI, ASR i TTS — plan.

Ten audyt jest odrębnym uzupełnieniem nadrzędnej roadmapy; nie nadpisuje wspólnych plików MD/JSON modyfikowanych równolegle przez PR #412–414. Po ich odbiorze należy scalić odnośnik oraz status REF-05 w nadrzędnym planie. Replit nie odnalazł projektu, Context7 wykorzystano do przeglądu dokumentacji Jakarta/Angus Mail. Nie wykonano migracji dostawcy poczty ani nowego APK.
