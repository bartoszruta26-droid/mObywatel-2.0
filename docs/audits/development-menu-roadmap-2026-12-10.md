<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Audyt i plan: Centrum rozwoju — 10 grudnia 2026

## Zakres i decyzja

Baza: `087286da73ee0a6c6a9138c2884d6469f6ffd02a`. Gałąź: `feature/development-menu-roadmap-20261210`.
Zamiast tworzyć 242 osobne implementacje lub powielać nawigację, dodano osobny, informacyjny indeks rozwoju z 12 grupami MASTER i 242 pozycjami. Dostęp: Ustawienia → Plan rozwoju aplikacji → Centrum rozwoju. Nie zmieniono układu głównego okna ani dotychczasowych tras roboczych. Wyszukiwanie ignoruje wielkość liter, przy pustym zapytaniu wyświetla wszystkie grupy, a wyniki nie wymagają ręcznego rozwijania grup. Karty i ramki wykorzystują istniejące komponenty. Każda pozycja ma stabilny identyfikator MENU i ekran szczegółowy, bez uruchamiania operacji. Pozycje są grupowane według właściciela MASTER; nie odpowiadają jeden do jednego podzadaniom.

## Stan zaobserwowany

- #409: wcześniejsza głowa `6e78f4ddb9784c2988a1b7392faaef295a9b604c`, compliance success; build failure w instalacji pakietu LibreOffice Writer (runner); test ruchu: 1 nieudany z 18, niezgodność tekstu komunikatu. Korekta dokładnego tekstu w istniejących asercjach zapisana w `a2975dd81ee88e219c2d48dc152195b6073c6b7b`; nie zmieniono asercji blokady i ponownej dostępności przycisku. Nowe CI wymagane.
- #410: głowa `6584def3858aa61b3ca20bda0fe14a7a72a65e2c`, build i compliance success; GUI obserwowane w trakcie. Globalny motyw może oddziaływać na główne okno, dlatego przed odbiorem potrzebne porównanie jego wyglądu.
- Istniejący AndroidIntegrationPlan pozostaje źródłem szczegółów 93 integracji i 372 podzadań; nowe menu nie zastępuje tego katalogu.
- Istniejące pliki AI, poczty, Nextcloud, dokumentów i finansów nie zostały przepisane. Brak dowodu działającego połączenia z kontem o2, fizycznego ARM64 i klinicznego odbioru.

## Plan przyrostowy

1. P0: rozliczyć #409/#410, sprawdzić o2 na autoryzowanym koncie testowym, TLS, logowanie i pobranie INBOX; weryfikować kopie, podpis i aktualizacje bez utraty danych.
2. P1: podłączyć lokalny LLM i katalog modeli do rzeczywistej rozmowy; przeprowadzić jeden przepływ dokumentu; odbiór wspólnych komponentów UI i mowy.
3. P1: kontrolowany most AutoPilot oraz lokalny OpenMed z danymi syntetycznymi; katalog medyczny ma 12 tematycznych obszarów, nie 12 aktywnych silników.
4. P2: Nextcloud i poczta, kontakty, dokumenty, neutralne animacje; następnie prywatny OpenMed Gateway i specjalizacje.
5. P3: pozostałe integracje Androida. P0 bramek jakości dotyczy każdego wydania.

## Granice i akceptacja

- Zachować wszystkie źródłowe identyfikatory MASTER, AND, OM, AB, UI, VIS oraz kolejkę ruchu; MENU jest indeksem, a nie konkurencyjną listą wykonawczą.
- Bez dostępu do danych klinicznych, nowych uprawnień, operacji zewnętrznych, imitowania dokumentów urzędowych lub niezweryfikowanego uruchamiania funkcji z nowych ekranów.
- Testy JVM: 12 grup, co najmniej 100 pozycji, unikalność kluczy, wyszukiwanie, odrzucanie nieznanych identyfikatorów. Odbiór docelowy: testy nawigacji Compose, pełne CI i urządzenie.
- Weryfikacja statyczna odczytanego katalogu: 12 grup, 242 unikatowe identyfikatory; JSON zachowuje 36 MASTER, 93 Android, 26 OM. Nie wykonano lokalnego Gradle ani pełnego cyklu RED/GREEN. Replit nie zwrócił projektu o nazwie mObywatel; nie utworzono dodatkowej aplikacji. Context7: dokumentacja Compose; AutoPilot i Superpowers: odczytano instrukcje.
- Stan: implementacja na gałęzi, oczekuje na CI; nie scalenie, nie nowe APK.
