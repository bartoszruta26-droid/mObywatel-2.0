<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: anulowanie menu odsyłacza na ekranie dotykowym

Otwórz lokalne [neutralne DEMO](fixtures/neutral-help-accordion.html) w przeglądarce dotykowej.
Ta próba dotyczy przytrzymania odsyłacza palcem. Nie jest odpowiednikiem menu
klawiaturowego ani próby podwójnego stuknięcia z czytnikiem.

1. Na początku otwórz temat A. Zanotuj fragment adresu, widoczną część strony
   i stan obu tematów. Przewiń do „Wróć na początek strony”, nie dotykając
   jego tekstu podczas przewijania.
2. Przytrzymaj ten odsyłacz. Jeżeli przeglądarka pokaże menu albo podgląd
   odsyłacza, zamknij je przez „Anuluj”, gest powrotu lub dotknięcie poza
   panelem, jeżeli platforma tak działa. Nie wybieraj polecenia otwarcia,
   kopiowania ani udostępniania.
3. Sprawdź najpierw adres i oba tematy: samo zamknięcie nie powinno nawigować
   do `#poczatek` ani zamykać tematu A. Jeśli ekran wrócił w nieco inne miejsce,
   zapisz to osobno; pozycja przewinięcia nie dowodzi aktywacji odsyłacza.
4. Odczekaj, aż menu całkowicie zniknie. Wykonaj osobne krótkie stuknięcie
   „Wróć na początek strony”. Dopiero ten krok powinien przejść do
   `#poczatek`, bez przełączania tematów.

Zapisz urządzenie, wersję przeglądarki, rodzaj panelu i użyty sposób zamknięcia.
Jeżeli pojawia się wyłącznie zaznaczenie tekstu lub system nie obsługuje
przytrzymania dla lokalnego pliku, oznacz przypadek jako **niewykonany**.
Nie przenoś wyniku na aplikację mobilną ani na czytnik ekranu.

Kontrola źródła: odsyłacz ma lokalny cel, oba tematy mają natywne kontrolki,
a DEMO nie zawiera skryptu przechwytującego gest. Próby na urządzeniu
dotykowym nie wykonano.
