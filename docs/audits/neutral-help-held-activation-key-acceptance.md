<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: pojedyncze naciśnięcie a przytrzymanie klawisza

Otwórz lokalnie [samodzielne demo](fixtures/neutral-help-accordion.html).
Zacznij z adresem kończącym się na `#tematy` i zamkniętymi tematami.
Klawiszem **Tab** ustaw fokus na **Rozmiar czcionki (temat A)**.
Użyj klawiatury fizycznej. Nie zmieniaj ustawień powtarzania w systemie;
jeśli jest wyłączone, zanotuj to i nie wyciągaj wniosków o powtórzeniach.

| Próba | Co zapisać |
| --- | --- |
| Naciśnij i puść **Enter**, a potem naciśnij i puść go ponownie. | Pierwsze naciśnięcie otwiera A, drugie zamyka. Fokus pozostaje na tytule A; adres się nie zmienia. |
| Z tego samego stanu przytrzymaj **Enter**, po czym puść. | Czy stan zmienia się tylko raz, czy zmienia się jeszcze podczas przytrzymania? Zapisz także stan końcowy po puszczeniu. |
| Powtórz osobno dla **Spacji**, od nowa zaczynając z zamkniętym A. | Oddziel efekt krótkiego naciśnięcia od efektu przytrzymania. Nie zakładaj, że Enter i Spacja zachowają się identycznie we wszystkich przeglądarkach. |
| Po puszczeniu klawisza naciśnij **Tab**, a potem **Shift+Tab**. | Fokus przechodzi do tytułu B i wraca do A; nie wymaga ponownego kliknięcia ani przeładowania. |

Dla przytrzymania zanotuj osobno: przeglądarkę i system, klawisz,
czy widać powtarzanie, stan po puszczeniu, fokus i fragment adresu.
Nie traktuj samej różnicy liczby przełączeń jako błędu makiety.
Zgłoś utratę fokusu, niezamierzoną zmianę adresu albo brak możliwości
ponownej obsługi pojedynczym naciśnięciem. Makieta używa natywnego
`details` i nie przechwytuje klawiszy skryptem. To procedura odbioru,
nie wynik testu klawiatury ani czytnika.
