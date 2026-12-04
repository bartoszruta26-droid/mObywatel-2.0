<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# Checkpoint audytu V2 — 2026-12-05

Bazowy main: c534132959d792bdec35960c1122ce509122b79c. Gałąź: fix/audit-v2-privacy-baseline-20261205. Status: częściowa implementacja, oczekuje na CI i testy urządzenia. Nie zmieniono numeru wydania ani applicationId; nie oznaczono pełnych pozycji audytu jako zakończonych.

| Zadanie | Zapisana zmiana | Pozostałe warunki |
| --- | --- | --- |
| G-03 | FLAG_SECURE na wspólnym oknie i wyłączony obraz ostatnich aplikacji od API 33; test flagi | testy zrzutów, przełączania aplikacji, osobnych okien/dialogów i ewentualnej konfiguracji ekranów niewrażliwych |
| G-05 | jawna informacja o niezależnym prototypie i trybie demonstracyjnym; usunięcie nieużywanego pola hasła oraz pozornej informacji o KPO/wersji | odrębna marka, przegląd zasobów, migracja pakietu po G-08 |
| G-08 | wyłączenie systemowego backupu i jawne reguły wykluczenia danych z backupu/transferu Android 12+; statyczne testy XML | niezależny szyfrowany eksport/import, KDF, limity, migracja i atomowe odtwarzanie |

Zmiany nie wdrażają G-01/G-02 (odrębnie wyłączonych w planie). Tryb demonstracyjny nadal nie stanowi uwierzytelnienia; nie należy wprowadzać rzeczywistych danych osobowych do niezabezpieczonego prototypu. Ochrona FLAG_SECURE nie jest zabezpieczeniem przed każdym sposobem rejestracji obrazu.

## Weryfikacja

Odczyt po zapisie potwierdził zgodność treści plików. Kompilacja Android, testy instrumentacyjne i testy fizycznego transferu nie zostały potwierdzone. Nie publikować APK z tej gałęzi przed sprawdzeniem CI i migracji.

## Następne pakiety prac (robocze, nie numery wydania)

1. G-03: test na Androidzie 26–32 oraz 33+, dialogi, task switcher, dostępność.
2. G-04: model pochodzenia dokumentów, trwała informacja o lokalnym charakterze w UI i eksportach, testy rozróżnienia poświadczeń.
3. G-08: inwentaryzacja magazynów i wersjonowany format kopii, szyfrowanie i atomowe przywracanie z testami uszkodzenia.
4. G-14/G-20: kontrola usuwania danych, lokalna diagnostyka bez danych osobowych i telemetrii domyślnie.

Przed kolejnym zapisem sprawdzić aktualny HEAD, CI i otwarte PR; nie powielać prac z innych gałęzi.
