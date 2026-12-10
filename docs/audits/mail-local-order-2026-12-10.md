<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 — kolejność lokalnej poczty

Baza: `2b2dbe8e976190ae25cd354b3e8978555190648a`. Użytkownik może zmieniać kolejność pobranych wiadomości: najnowsze (istniejący porządek repozytorium), najstarsze, nieprzeczytane najpierw. Nie zmieniono indeksu, danych serwera, uprawnień, transportu ani sortowania przy synchronizacji. Przy sortowaniu od najstarszych brak daty trafia na koniec; przy grupowaniu nieprzeczytanych brak daty trafia na koniec swojej grupy. Identyczne daty zachowują kolejność wejścia. Domyślna kolejność nie alokuje dodatkowej listy. Zmiana kolejności nie uruchamia ponownie filtrowania; brak pomiaru czasu na urządzeniu.

Weryfikacja lokalna: kontrolny wariant zwracający listę bez zmian nie przeszedł asercji kolejności najstarszych (exit 1). Właściwy kod sortowania: pięć asercji, exit 0. Użyto modelu z #420, którego pola MailHeader są zgodne z bazą; atrapę konfiguracji wykorzystano wyłącznie do kompilacji JVM. Nowy plik sortowania blob ed105bc9c8ff4f305e914fbf0af5ee77bc148f2e. Dodano trzy testy JUnit. Interfejs Compose nie był uruchamiany lokalnie; wymagany pełny CI. Context7 Kotlin i Compose; Superpowers TDD; GitHub bezpośrednio, Replit nie odnalazł projektu.

Kolejka: odbiór #420, #417 i zależności nawigacji #412/#413; testy nowej funkcji. Nie nadpisano współdzielonego pliku roadmapy.
