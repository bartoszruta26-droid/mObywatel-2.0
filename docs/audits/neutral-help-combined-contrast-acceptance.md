<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: fokus przy dwóch ustawieniach kontrastu

Otwórz lokalnie [DEMO](fixtures/neutral-help-accordion.html). Zacznij od
osobnych prób [wymuszonych kolorów](neutral-help-system-colors-acceptance.md)
i [większego kontrastu](neutral-help-preferred-contrast-acceptance.md).
Ta próba sprawdza ich współdziałanie, nie zgodność całej aplikacji.

1. W otwartej karcie ustaw klawiszem Tab fokus na tytule tematu A. Zanotuj
   stan obu tematów i fragment adresu. Nie odświeżaj strony między próbami.
2. Włącz oba ustawienia, jeśli środowisko pozwala je połączyć. Powtórz
   przejście między tytułami A i B oraz odsyłaczem powrotnym. Sprawdź, czy
   obrys pozostaje widoczny i idzie za fokusem, a nie za otwartym tematem
   ani wyróżnionym celem odsyłacza. Zmiana ustawień sama nie powinna
   otwierać ani zwijać tematów.
3. Odczytaj w narzędziach przeglądarki obliczoną szerokość i kolor obrysu
   aktywnej kontrolki. Kod DEMO ustawia grubszy obrys przy większym
   kontraście, a w wymuszonych kolorach korzysta z systemowego koloru
   `Highlight`. Nie porównuj go z jednym stałym kolorem RGB.
4. Jeżeli narzędzie lub ustawienia systemu pozwalają sprawdzić jedynie
   jeden tryb na raz, zapisz wyniki osobno i oznacz połączenie jako
   **nie sprawdzono**. Zapisz też, czy były to preferencje systemu,
   czy ich emulacja w przeglądarce.

Potwierdzono statycznie obecność obu reguł w makiecie oraz działające
odsyłacze do prób. Nie wykonano wspólnej próby w przeglądarce ani testu
czytnikiem. Materiał nie opisuje ekranu aplikacji.
