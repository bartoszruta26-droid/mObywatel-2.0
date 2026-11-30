<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Zintegrowany plan odczytu polskiego TTS

`TtsReadingPlanner` koordynuje trzy istniejące etapy: klasyfikację gatunku tekstu, normalizację polską i planowanie prozodii. Dzięki temu wybór profilu nie pozostaje odłączoną sugestią klasyfikatora.

## Przepływ

1. `TtsTextGenreClassifier` analizuje tekst źródłowy i zwraca wieloetykietową klasyfikację, rejestr, tryb wykonania, profil prozodii oraz pewność.
2. Jawny wybór użytkownika ma pierwszeństwo przed automatyczną propozycją profilu i trybu wykonania.
3. `TtsPolishTextNormalizer` rozwija obsługiwane liczby, jednostki i skróty, zachowując mapowanie UTF-16.
4. Normalizator tworzy plan segmentów przez `TtsProsodyAnalyzer`.
5. Wynik `TtsReadingPlan` przechowuje klasyfikację, znormalizowany tekst, plan prozodii i efektywne ustawienia.

## Zasady

- Klasyfikacja nie zmienia tekstu i działa lokalnie.
- Użytkownik może nadpisać automatyczny profil i tryb wykonania.
- Nierozpoznany tekst otrzymuje zachowawczy profil `GENERAL` i neutralny sposób wykonania.
- Gatunek, rejestr i sposób wykonania pozostają oddzielnymi wymiarami.
- Ten koordynator nie uruchamia modelu LLM, nie klonuje głosu i nie generuje PCM. Łączy istniejące kontrakty domenowe bez pozorowania gotowego backendu.

## Dalsza integracja

Warstwa interfejsu czytnika powinna prezentować rozpoznane gatunki i pozwalać zmienić profil oraz sposób wykonania przed syntezą. Warstwa odtwarzania powinna wykonać segmenty planu, przekazując pauzy do harmonogramu audio i opcje do adaptera silnika, który deklaruje rzeczywiste możliwości.
