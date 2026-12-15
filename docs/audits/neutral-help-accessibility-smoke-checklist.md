<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: karta odbioru dostępności

Dotyczy [samodzielnej makiety Pomocy](fixtures/neutral-help-accordion.html),
nie aplikacji Android. Jeden arkusz poniżej opisuje jedną konfigurację
przeglądarki. Nie wpisuj wyniku próby ręcznej na podstawie testu statycznego.

**Konfiguracja:** wersja makiety lub commit: ___; system i przeglądarka:
___; czytnik (jeśli użyty): ___; szerokość widoku i powiększenie: ___.

| Krótka próba | Co zapisać | Wynik |
| --- | --- | --- |
| [Przejście klawiaturą](neutral-help-disclosure-keyboard-acceptance.md) | Czy oba tematy można otworzyć i zwinąć; czy kolejność Tab i Shift+Tab pozostaje czytelna. | ___ |
| [Rozróżnienie celu od fokusu](neutral-help-target-versus-focus-acceptance.md) | Fragment adresu, widoczne miejsce fokusu i kolejna kontrolka po Tab. | ___ |
| [Większa domyślna czcionka](neutral-help-default-font-size-acceptance.md) | Rozmiar tekstu przed i po oraz nazwa ewentualnie uciętej kontrolki. | ___ |
| [Wymuszone kolory](neutral-help-system-colors-acceptance.md) | Czy można wskazać osobno temat otwarty i element z fokusem. | ___ |
| [Czytnik: obszary strony](neutral-help-screen-reader-landmarks-acceptance.md) | Czy da się odnaleźć główny obszar i sekcję tematów po nazwie. | ___ |

**Gdy zgłoszenie dotyczy otwierania odsyłaczy w nowej karcie:** wykonaj też
[próbę dwóch niezależnych kart](neutral-help-second-tab-state-acceptance.md).
Zapisz adres i stan rozwinięcia tematów oddzielnie dla każdej karty. Nie
zastępuj tego wyniku próbą Wstecz/Dalej w jednej karcie.

Wpisz **zaliczone**, **niezaliczone** albo **nie sprawdzono**. Przy
niezaliczeniu dopisz: użyty klawisz lub czynność, element, oczekiwany
i zaobserwowany wynik. Przy niewykonanej próbie dopisz brakującą
konfigurację, np. czytnik lub możliwość włączenia wymuszonych kolorów.

## Przykład zapisu przy rozbieżności

Poniższy wpis jest fikcyjny, nie jest wynikiem pomiaru:

- **Czynność:** na odsyłaczu „Przejdź do tematów” nacisnąłem Enter, potem raz Tab.
- **Oczekiwany cel:** nagłówek „Tematy pomocy”. **Zaobserwowany cel:** „Tematy pomocy”, adres kończy się `#tematy`.
- **Zaobserwowany fokus po Tab:** obramowanie na odsyłaczu „Wróć na początek strony”, nie na pierwszym tytule tematu. Zapisz te dwa wyniki oddzielnie i porównaj z [próbą celu i fokusu](neutral-help-target-versus-focus-acceptance.md).
- Jeśli nie widać obramowania i nie da się ustalić miejsca fokusu, wpisz „fokus nieustalony”, nie „fokus na nagłówku”. Nie zmieniaj w tej samej próbie powiększenia ani metody wejścia.

