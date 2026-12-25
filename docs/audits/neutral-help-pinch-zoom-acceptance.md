<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: powiększanie gestem bez aktywowania tematu

Otwórz [samodzielną makietę](fixtures/neutral-help-accordion.html) lokalnie
w zwykłej karcie przeglądarki. Użyj ekranu dotykowego i gestu dwoma
palcami, jeśli przeglądarka go obsługuje. Nie zmieniaj ustawień czytnika
ekranu ani powiększenia systemowego. Nie zastępuj tej próby testem układu
przy 320 pikselach CSS ani przyciskiem powiększenia na pasku przeglądarki.

1. Stuknij **Przejdź do tematów**, rozwiń tylko **Rozmiar czcionki
   (temat A)** i zanotuj, że adres kończy się na `#tematy`. Temat B
   powinien być zamknięty. Na treści A rozsuń dwa palce bez stukania.
2. Jeśli strona rzeczywiście się powiększyła, zanotuj skalę albo zmianę
   widocznego obszaru. Sprawdź, czy A pozostał otwarty, B zamknięty,
   a fragment adresu się nie zmienił. Spróbuj przewinąć do obu tytułów
   i odsyłacza powrotnego. Zapisz osobno przewinięcie widoku i aktywację
   kontrolki. Przy powiększeniu gestem możliwe jest przesuwanie
   powiększonego widoku, co samo nie oznacza błędu układu.
3. Zsuń palce, aby wrócić do wcześniejszej skali, bez odświeżania.
   Następnie zwykłym stuknięciem rozwiń B i użyj **Wróć na początek
   strony**. Te dwie czynności stanowią próbę kontrolną: B ma się
   rozwinąć, a odsyłacz ma prowadzić do `#poczatek`.

Zapisz urządzenie, wersję przeglądarki i to, czy sam gest był rozpoznany.
Jeśli nie daje się go użyć w tej karcie lub w środowisku testowym,
oznacz próbę jako niewykonaną. Nie wnioskuj o stanie fokusu klawiatury
na podstawie powiększenia lub przewijania widoku.

**Zakres potwierdzenia:** sprawdzono statycznie metadane widoku, oba
tematy i cele odsyłaczy. Nie wykonano gestu w przeglądarce ani testu
aplikacji Android.
