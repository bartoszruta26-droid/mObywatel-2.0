<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MAIL — lokalne wyszukiwanie bez polskich znaków

Baza: `2b2dbe8e976190ae25cd354b3e8978555190648a`.

Wyszukiwanie nagłówków rozpoznaje dziewięć polskich liter diakrytycznych także po wpisaniu ich odpowiedników ASCII. Dotyczy tylko lokalnego dopasowania, nie adresowania, tożsamości kontaktów, treści źródłowej ani transportu. Wielowyrazowe zapytanie przygotowuje się raz na filtr, a puste zapytanie nie normalizuje nagłówków. Zachowano kolejność i wszystkie dotychczasowe warunki folderu, przeczytania i kontaktu. Nie deklaruje się pomiaru wydajności ani obsługi dowolnych innych znaków Unicode.

Odbiór lokalny: Kotlin/JVM 1.9.0. Odtworzono dokładny blob modelu `8ccf5473f974ac5b74eb1bb5db4102ec1085adf5`; RED exit 1 (brak dopasowania polskich liter), GREEN exit 0 (7 sprawdzeń). Odtworzono dokładny blob filtra `3cfefa57c626563945f4cfb677aa8a95938262eb`; po zmianie 6 sprawdzeń, exit 0. Atrapa konfiguracji wyłącznie na potrzeby kompilacji; parser kontaktów nie był wywoływany w lokalnym teście filtra. Dodano test JUnit rzeczywistej integracji filtra z kontaktem, wymagający CI. Pełny Gradle i emulator lokalnie nieuruchomione. Context7: dokumentacja Kotlin; Superpowers: TDD i weryfikacja. Replit: brak pasującego projektu.

Kolejka: odbiór tego PR, weryfikacja SMTP #417, NAV #412 (1/326 testów GUI nieudany), zależny #413. Nie zmieniano nadrzędnej roadmapy podczas równoległych prac. Dalszy priorytet: funkcjonalność poczty, lokalna AI i Nextcloud.
