<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Kopia ustawień: odbiór komunikatu bez treści pliku

Pracuj w pustym profilu instancji testowej. Użyj wyłącznie testowej oprawy i dwóch fikcyjnych preferencji. Nie twórz dokumentu ani nie używaj PIN-u, haseł lub pliku użytkownika.

1. W kontrolowanej kopii wstaw do uszkodzonej sekcji testowej znacznik `SYNTH-RESTORE-42`. Po próbie przywrócenia zanotuj, czy komunikat na ekranie pozwala wskazać sekcję, ale nie pokazuje znacznika ani surowej treści pola.
2. Jeśli ta sama informacja jest ogłaszana przez czytnik ekranu, zapisz odczytaną treść osobno. Bez czytnika odnotuj „nie sprawdzono”; brak znacznika na ekranie nie jest dowodem wyniku czytnika.
3. Potwierdź, że dwie fikcyjne preferencje pozostały bez zmian. Nie dodawaj do zgłoszenia kopii pliku ani pełnego zrzutu logów. Do opisu wystarczą sekcja, etap i obecność lub brak znacznika.

[Test walidacji wstępnej](../../obywatel-android/app/src/test/java/pl/gov/obywatel/android/RestoreArchivePreflightTest.kt) sprawdza brak syntetycznej wartości w treści wyjątku. To punkt odniesienia, nie dowód zachowania komunikatu interfejsu ani czytnika. [Próba nieobsługiwanej wersji](settings-restore-version-acceptance.md) i [próba przerwanego zapisu](settings-restore-warning-acceptance.md) odpowiadają na inne pytania.
