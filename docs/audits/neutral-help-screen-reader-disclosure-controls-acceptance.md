<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: znajdowanie kontrolek rozwijania czytnikiem

Otwórz [neutralne DEMO](fixtures/neutral-help-accordion.html) w świeżej
karcie. To próba odnajdywania i uruchamiania kontrolek, nie test listy
nagłówków, listy linków ani odczytu ukrytych akapitów.

1. Jeżeli czytnik oferuje listę lub skok do przycisków albo elementów
   interaktywnych, spróbuj znaleźć „Rozmiar czcionki (temat A)” oraz
   „Nawigacja klawiaturą (temat B)”. Zapisz, w której kategorii występują
   i jak czytnik je nazywa. Nie wymagaj etykiety roli „przycisk”, jeśli
   para przeglądarka–czytnik opisuje natywną kontrolkę inaczej.
2. Wybierz A i uruchom go poleceniem czytnika. Zapisz osobno trzy wyniki:
   nazwę kontrolki, komunikat o zmianie stanu oraz widoczność akapitu.
   Uruchom tę samą kontrolkę ponownie i sprawdź, czy akapit znika.
3. Powtórz dla B. Jeżeli lista nie obsługuje wyboru lub nie pokazuje
   którejś kontrolki, powtórz próbę przez przejście Tabem i aktywację
   klawiaturą. Brak w konkretnej kategorii zapisz oddzielnie od braku
   dostępu do kontrolki lub braku komunikatu o jej stanie.

**Zapis próby:** system i wersja przeglądarki; nazwa i wersja czytnika;
sposób dotarcia do A i B; zapowiedziana nazwa, rola i stan; skutek
aktywacji. Jeśli stan nie został odczytany, zapisz „brak zapowiedzi”,
nawet gdy akapit był widoczny. Przy braku odpowiedniej funkcji listy
zapisz „lista niedostępna”, nie „niezaliczone”.

Źródło HTML zawiera dwa nazwane podsumowania jako pierwsze elementy
swoich tematów; nie przypisuje im ręcznie roli. Rzeczywista kategoria
czytnika, zapowiedzi i działanie w przeglądarce pozostają do sprawdzenia.
