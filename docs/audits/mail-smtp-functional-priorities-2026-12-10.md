<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Audyt i kolejka funkcjonalna — poczta SMTP, 10 grudnia 2026

Baza: `ab19e29067c802ec4bd768580caa0310f8623496`. Gałąź: `feature/mail-smtp-connection-test-20261210`.

## Wykryty brak i poprawka
Dotychczas przycisk diagnostyczny sprawdzał tylko odbiór IMAP/POP3. Dodano oddzielny jawny test SMTP bez wysyłania wiadomości, używający aktualnie wpisanej konfiguracji. Wspólna polityka połączenia z wysyłką: obowiązkowe uwierzytelnienie, TLS lub wymagany STARTTLS, weryfikacja nazwy serwera, limity czasu. Test nie zapisuje konfiguracji, nie tworzy wiadomości, nie zmienia skrzynki ani nie wyświetla surowych odpowiedzi serwera. Ponowne użycie zapisanego hasła w tym teście wymaga niezmienionego serwera SMTP, portu, trybu TLS i dotychczasowej tożsamości konta; zmiana wymaga jawnego wpisania hasła. Nie zmieniono mechanizmu zapisywania konta ani wysyłania poza współdzieleniem identycznej polityki transportu.

Dodano testy JVM polityki TLS i ponownego użycia hasła. Odbiór CI, rzeczywiste logowanie na autoryzowanym koncie oraz test UI pozostają wymagane. Nie użyto prywatnych danych logowania.

## Zmiana priorytetów zgodnie z poleceniem użytkownika
1. P0: odbiór i wysyłka poczty, diagnostyka, odbiór rzeczywistego konta o2, aktualne regresje nawigacji i CI.
2. P1: działający lokalny LLM/Qwen i rozmowa; katalog modeli oraz rzeczywista aktywacja.
3. P1: działający ASR/TTS, Nextcloud Tables/Files/Contacts/Calendar i synchronizacja.
4. P1/P2: OpenMed na danych syntetycznych, z walidacją i odrębnymi zabezpieczeniami; pozostałe funkcje.
5. REF-02–07: refaktoryzacja tylko jako część wdrażania funkcji, nie samodzielny priorytet. Rozliczyć gotowe PR-y #412–416 bez osłabiania bramek. NAV-08: promować funkcje po odbiorze.

Kolejka uzupełnia nadrzędny plan; wspólnych plików MD/JSON nie nadpisano w oczekiwaniu na uzgodnienie równoległych zmian. Context7: Jakarta Mail. Replit: brak pasującego projektu. Superpowers: diagnostyka i plan testów. Tryb DIRECT_GITHUB. Status: implementacja na gałęzi, oczekuje na CI, nie gotowe wydanie.
