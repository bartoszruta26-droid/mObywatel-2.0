<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Karta odbioru ostrzeżenia po przerwanym imporcie ustawień

Tylko kopia z fikcyjnymi ustawieniami na emulatorze albo urządzeniu
testowym. Zachowaj osobny plik kopii. Nie używaj prawdziwych dokumentów,
haseł, PIN-u ani danych osobowych. To plan prób, nie dowód ich wykonania.

| Stan kontrolowany | Co obserwować | Czego nie wnioskować |
| --- | --- | --- |
| W testowej oprawie odrzucono kopię przed pierwszym zapisem, bez starego znacznika | Ustawienia testowe pozostały bez zmian. Nie pojawiło się nowe ostrzeżenie o przerwanym imporcie. | Sam brak ostrzeżenia nie potwierdza pełnego importu. |
| W testowej oprawie przerwano po rozpoczęciu zapisu i otwarto ustawienia po restarcie | Widoczne jest ostrzeżenie o niepotwierdzonym zakończeniu. Zanotuj wskazany etap i stan dwóch wcześniej zapisanych ustawień testowych. | Etap nie wskazuje, które dane na pewno zapisano. Nie nastąpiło automatyczne cofnięcie. |
| Ukończono nowy import tej samej fikcyjnej kopii | Zapisz komunikat końcowy, osobno sprawdź oba ustawienia po restarcie i czy zniknęło wcześniejsze ostrzeżenie. | Zniknięcie ostrzeżenia nie jest dowodem porównania wszystkich magazynów. |

Nie ustawiaj znacznika ręcznie na telefonie użytkownika i nie publikuj treści pliku testowego.
Punkty odniesienia: [przygotowanie odczytu](audit-v2-restore-preflight-2026-12-05.md)
i [znacznik przerwania](audit-v2-restore-interruption-marker-2026-12-05.md).
