<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 — grupy książki adresowej

Baza: `2b2dbe8e976190ae25cd354b3e8978555190648a`. Dodano wybór istniejącej grupy, współdziałanie z wyszukiwaniem, licznik widocznych kontaktów i informację o braku wyników. Dopasowanie grupy jest dokładne; etykiety zachowują oryginalną pisownię. Po zniknięciu wybranej grupy widok wraca do wszystkich kontaktów. Lista grup i pierwszy lokalny duplikat są obliczane po zmianie listy kontaktów, nie po każdej zmianie zapytania. Nie modyfikowano eksportu, synchronizacji, uprawnień, danych vCard ani deduplikacji. Eksport nadal obejmuje dotychczasową pełną książkę, a filtr dotyczy tylko widoku. Brak pomiaru wydajności na urządzeniu.

Lokalny Kotlin/JVM: kontrolny wariant bez grupowania nie przeszedł testu (exit 1), właściwy plik helpera przeszedł 7 asercji (exit 0, blob 9f8f45bb9419d2c977ec75833dcad1ab049bb6dd). Lokalna atrapa MailContact odwzorowuje pola i istniejące matches; nie testuje biblioteki ez-vcard. Dodano trzy testy JUnit wykorzystujące rzeczywisty MailContactCodec. Pełny Android i testy UI wymagają CI. Context7 Kotlin/Compose, Superpowers TDD, AutoPilot izolacja gałęzi; Replit brak projektu.

Kolejka: odbiór #420, #422, SMTP #417 i zależności nawigacji. Nie nadpisano wspólnej roadmapy; audyt jest jej uzupełnieniem.
