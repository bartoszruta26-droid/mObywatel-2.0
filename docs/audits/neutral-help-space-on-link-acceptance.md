<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Próba odbioru: Spacja na odsyłaczu Pomocy

Zakres: tylko [samodzielne DEMO](fixtures/neutral-help-accordion.html).
Ta próba porównuje odsyłacz z kontrolką rozwijania. Samo przesunięcie
strony po Spacji nie oznacza otwarcia odsyłacza.

| Krok na klawiaturze | Oczekiwane zachowanie |
| --- | --- |
| Otwórz DEMO bez fragmentu adresu. Klawiszem **Tab** ustaw fokus na „Przejdź do tematów”. Naciśnij **Spację**. | Adres nie zyskuje `#tematy`, żaden temat się nie otwiera i fokus nie przechodzi do nagłówka. Jeśli strona jest wyższa od okna, może się przewinąć. |
| Bez zmiany fokusu naciśnij **Enter**. | Odsyłacz ustawia `#tematy`. Tematy pozostają zwinięte. |
| Klawiszem **Tab** przejdź do tytułu pierwszego tematu i naciśnij **Spację**. | Temat się rozwija, a fragment adresu pozostaje bez zmiany. |
| Przejdź do „Wróć na początek strony”. Naciśnij **Spację**, potem **Enter**. | Spacja nie zmienia `#tematy` ani stanu tematu. Dopiero Enter ustawia `#poczatek`. |

Pierwszą próbę wykonuj bez czytnika ekranu i bez narzędzi przechwytujących
klawisze. Jeśli sprawdzasz także czytnik, zapisz jego tryb i wynik oddzielnie:
może on przejąć Spację zamiast przekazać ją przeglądarce. Zanotuj osobno
fragment URL, stan tematów, fokus i przewinięcie.

**Stan weryfikacji:** statycznie potwierdzono oba natywne odsyłacze,
ich cele oraz kontrolki `summary`. Próby klawiaturowej w przeglądarce
i próby z czytnikiem jeszcze nie wykonano.
