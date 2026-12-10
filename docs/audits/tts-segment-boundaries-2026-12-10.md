<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# TTS — granice segmentów i koszt krótkich tekstów

Baza: `f85f1798e549686b4b4da295a3fae614ce608ea1`. Naprawiono pozostawianie końcowych separatorów na granicach segmentów i na końcu źródła. Nie zmieniono separatorów wewnętrznych ani znaków niebiałych. Granice nadal odpowiadają dokładnym zakresom UTF-16 źródła. Pętla wyznaczania końca przerywa po osiągnięciu końca źródła, zamiast wykonywać pozostałe iteracje limitu. Brak zmian silnika audio i normalizacji językowej.

Weryfikacja lokalna Kotlin/JVM na pełnym pliku o blobie 9a6b4cb6eb4c782268d882870bd559a7a9b8cb79: RED exit 1 przy kilku separatorach. Pierwsze GREEN wykazało błędne oczekiwanie dla limitu 5; doprecyzowano zachowanie wewnętrznych separatorów (nie wolno ich usuwać). Ponowny GREEN exit 0, 15 asercji, blob 59f55c73b660499cf0ac897d96fc6cce712e1909. Bez atrap. Nowy test JUnit obejmuje trzy limity, w tym Int.MAX_VALUE, znaki spoza BMP, NBSP i dokładne zakresy. Pełny Android i testy integracyjne wymagają CI. Brak pomiaru czasu na urządzeniu.

Zadanie niezależne od poczty i nawigacji. Superpowers: TDD i weryfikacja; AutoPilot: kontrolowany zapis oraz izolacja gałęzi.
