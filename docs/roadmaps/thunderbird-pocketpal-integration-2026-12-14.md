<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->
# Thunderbird i PocketPal AI — kolejka integracji 2026-12-14

Baza: `5033552d7b6589c898b29f266d8c0ca4ec9de55a`. Istniejąca warstwa poczty jest opisana w [mail-imap-client](../architecture/mail-imap-client.md); kontrakt LLM w [llm-domain-contract](../architecture/llm-domain-contract.md). Nie zastępować działających modułów ani osłabiać TLS lub ochrony danych.

Źródła: [Thunderbird Android](https://github.com/thunderbird/thunderbird-android) (metadane GitHub: Apache-2.0), [PocketPal AI](https://github.com/a-ghorbani/pocketpal-ai) (MIT). Audyt licencji konkretnych plików, zależności i SHA jest wymagany przed przejęciem kodu. Context7 dostarczył dokumentację PocketPal dotyczącą zarządzania kontekstem i GGUF, nie potwierdził indeksu Thunderbird. Nie kopiowano kodu obu projektów.

| ID | Zadanie | Kryterium odbioru | Stan |
| --- | --- | --- | --- |
| A01 | Inwentaryzacja istniejącej poczty i LLM | Wskazanie aktualnych kontraktów i wersji | Rozpoznanie dokumentacji wykonane |
| A02 | Diagnostyka DSN i ENHANCEDSTATUSCODES | Wyłącznie wartości z listy dozwolonej, bez tekstu odpowiedzi | Kod i test zapisane, CI niepotwierdzone |
| A03 | Porównanie konfiguracji kont Thunderbird | Macierz host/port/TLS/metoda bez sekretów | Oczekuje |
| A04 | Ocena modułów pocztowych i licencji | Przypięte źródła, zgodność zależności | Oczekuje |
| A05 | Odbiór poczty na koncie testowym | IMAP/SMTP bez automatycznych prób logowania lub wysyłki | Oczekuje |
| A06 | Audyt PocketPal i obecnego runtime | Porównanie cyklu życia modelu z istniejącym LlmProvider | Oczekuje |
| A07 | Budżet zasobów modelu | Limit kontekstu i pamięci, odmowa zrozumiała dla użytkownika | Oczekuje |
| A08 | Pobieranie i instalacja modelu | Weryfikacja integralności, anulowanie, brak częściowej aktywacji | Oczekuje |
| A09 | Odbiór lokalnej inferencji | Anulowanie, zwolnienie pamięci, brak transmisji bez zgody | Oczekuje |
| A10 | Regresja i integracja | CI na dokładnym SHA i sprawdzenie urządzenia | Oczekuje |

Nie rejestrować haseł, odpowiedzi serwerów, treści rozmów ani danych osobowych. Nie nadawać lokalnemu LLM uprawnienia do wykonywania działań zewnętrznych. Funkcje dopuszczać do wydania dopiero po testach. Rozpoznanie dokumentacji nie jest pełną integracją.
