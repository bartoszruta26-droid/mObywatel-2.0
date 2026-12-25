<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: powrót z menu kontekstowego bez aktywacji

Otwórz lokalnie [neutralne DEMO](fixtures/neutral-help-accordion.html).
Chodzi o zamknięcie **menu przeglądarki**, a nie o użycie Esc w samej
stronie. Nie wybieraj żadnego polecenia z menu.

| Punkt startu | Otwórz i zamknij | Oczekiwany wynik w DEMO |
| --- | --- | --- |
| Fokus na „Przejdź do tematów”, oba tematy zwinięte | Otwórz menu klawiszem Menu lub Shift+F10, potem naciśnij Esc | Adres i stan tematów nie zmieniły się. Następny osobny Enter dopiero przechodzi do `#tematy`. |
| Fokus na tytule rozłożonego tematu, fragment `#tematy` | Otwórz menu i zamknij je przez Esc | Temat pozostaje otwarty i adres się nie zmienia. Dopiero kolejna osobna Spacja przełącza temat, jeżeli fokus nadal jest na jego tytule. |

Przed każdym otwarciem zanotuj fokus, fragment i stan **obu** tematów.
Po Esc najpierw sprawdź stan, potem widoczny fokus, bez użycia Tab.
Jeżeli fokus jest poza dokumentem, odnotuj to osobno i przywróć go
klawiaturą przed próbą kolejnej aktywacji. Nie myl utraty fokusu
z uruchomieniem odsyłacza lub zwinięciem tematu.

Zapisz wersję systemu i przeglądarki oraz użyty klawisz. Jeżeli platforma
nie pozwala otworzyć menu z klawiatury, oznacz przypadek jako
**niewykonany**, nie jako zaliczony. Nie podstawiaj menu wywołanego myszą,
które może samo zmienić fokus.

Sprawdzono tylko źródło: cele prowadzą do lokalnych nagłówków, a tematy
mają natywne kontrolki bez skryptów obsługujących klawisze. Zachowania
przeglądarki i czytnika ekranu nie testowano.
