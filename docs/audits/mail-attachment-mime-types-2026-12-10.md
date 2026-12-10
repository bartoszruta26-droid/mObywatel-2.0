<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 — naprawa klasyfikacji MIME załączników

Baza: `75cbfd873dfe7ac36215a8efbbb50c2c458e6d73`. W istniejącej walidacji typu MIME znaleziono błędnie wstawiony fragment tekstu w wyrażeniu regularnym. Przywrócono konserwatywną składnię nazw zgodną z RFC 6838 §4.2 (https://www.rfc-editor.org/rfc/rfc6838.html#section-4.2). Zachowano limit 127 znaków dla całej wartości w aplikacji, normalizację wielkości liter, odrzucanie parametrów i typ zastępczy. Wzorzec jest tworzony raz. Nie zmieniono rozmiaru załączników, operacji na plikach, uprawnień, wysyłania ani szyfrowania. Nie jest to detekcja rzeczywistej zawartości pliku.

Lokalny Kotlin/JVM: oryginalny plik o blobie 359192cec8258ff08fe773022f468a45ecc60e46 — RED exit 1; poprawiony plik acf628312cb81792e33fd6d5741f52fa7f0ced87 — GREEN exit 0, 11 asercji. Bez atrap. Dodano dwa testy JUnit. Pełne CI Android nadal wymagane. Nie zmierzono wydajności na urządzeniu.

Kolejka: odbiór #420, #422, #423 oraz nawigacji #412/#413. Priorytet zachowania szkiców przy opuszczaniu edytora: osobne zadanie po uzgodnieniu gałęzi zmieniających MailInboxScreen; nie zmieniano tego zachowania.
