<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 — podpowiadanie adresatów

Baza: `f85f1798e549686b4b4da295a3fae614ce608ea1`. Zastąpiono zachłanne tworzenie list sekwencją kończącą się po ośmiu różnych dopuszczalnych adresach. Zachowano kolejność, warunki wyszukiwania, limit i pomijanie już wpisanych odbiorców. W Compose wyniki Do/DW/UDW są pamiętane względem listy kontaktów i właściwego pola adresowego, zamiast liczone przy każdej zmianie treści wiadomości. Bez zmian transportu, adresów, danych vCard i synchronizacji.

Test lokalny Kotlin/JVM na wyodrębnionej funkcji z prostą atrapą kontaktu i parsera: RED exit 1 (10000 wywołań matches zamiast 8), GREEN exit 0 (7 asercji, 8 wywołań dla syntetycznej listy 10000 pasujących kontaktów). Nie jest to pomiar czasu ani pamięci na Androidzie. Dodano dwa testy JUnit wykorzystujące rzeczywisty kodek vCard. Pełny Android i testy UI wymagają CI. Context7: Kotlin sequences i Compose remember. Superpowers: TDD i procedury delegowania; brak wykonawcy subagentów. Replit: brak pasującego projektu.

Kolejka: odbiór #420, #422, #423, #425 i nawigacji #412/#413. Nie nadpisano wspólnej roadmapy.
