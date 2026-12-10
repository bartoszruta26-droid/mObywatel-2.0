<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Audyt i plan refaktoryzacji katalogu rozwoju

Baza: `a60494120ca10723c2f9f6cbfba066c6d448f2b1` (main po #411). Gałąź: `refactor/development-catalog-domains-20261210`.

## Wykonane

- Podział danych katalogu na siedem plików według odpowiedzialności: Foundation, Assistant, Presentation, Medical, Documents, Connectivity, Platform. `DevelopmentMenuPlan.kt` pozostaje jedynym punktem składania, wyszukiwania i lookup.
- Plik główny: 297 → 37 linii; pliki domenowe: 18, 71, 26, 54, 56, 50, 47 linii (liczenie split LF, z końcowym pustym wierszem). To zmniejszenie rozmiaru pojedynczego pliku, nie pomiar przyspieszenia aplikacji. Łączna liczba linii wzrosła wskutek deklaracji i nagłówków.
- Odczyt kontrolny: wszystkie 242 wpisy, nazwy, identyfikatory, priorytety, grupy i kolejność są identyczne z bazą. Porównanie wpisów z nadrzędnym JSON: zgodne. Algorytm filtrowania i wyszukiwania: niezmieniony. Zaostrzono test JVM do dokładnych liczebności grup i stabilnej kolejności identyfikatorów.
- Nie zmieniono nawigacji, uprawnień, mechanizmów dokumentów, sieci ani danych medycznych. Katalog pozostaje informacyjny. Brak lokalnej kompilacji i pomiaru wydajności; wymagane CI i odbiór.

## Kolejka REF (uzupełnienie MASTER-04/11)

| ID | Zadanie | Kryterium odbioru | Stan |
|---|---|---|---|
| REF-01 | Podział katalogu rozwoju | Identyczna zawartość 242 wpisów i 12 grup, testy | Kod na gałęzi, CI wymagane |
| REF-02 | MainActivity.kt (5767 linii w bazie) | Wydzielanie niezależnych komponentów ustawień i nawigacji po integracji NAV, bez zmiany tras i zachowania | Plan |
| REF-03 | QrAndOwdScreens.kt (777 linii) | Podział formularzy i wspólnych elementów QR, bez zmiany protokołu, walidacji i świadomego uruchamiania operacji | Plan |
| REF-04 | NextcloudSettingsScreen.kt (463 linie) | Oddzielić formularz konta, moduły i Tables po NAV; utrzymać izolację sekretów i rozliczanie operacji | Plan |
| REF-05 | Poczta i AI | Wydzielić modele stanu, UI i kontrakty danych w miarę potrzeb, zachować testy oraz prywatność | Plan |
| REF-06 | Wspólny rejestr komponentów | Usunąć powielone elementy UI dopiero po porównaniu ich zachowania; bez dublowania funkcji w menu | Plan |
| REF-07 | Testy i pomiary | Porównanie przed/po na tej samej konfiguracji: czas uruchomienia, RAM, klatki, czas kompilacji. Bez deklarowania zysku bez pomiaru | Plan |

Kolejność: rozliczenie #412 i #413, następnie REF-02–04 razem z NAV-04–07. Nie stosować mechanicznego limitu linii; dzielić według odpowiedzialności i zachowywać publiczne kontrakty. Priorytet naprawy odbioru poczty i AI pozostaje. Przenosić funkcje z przygotowania dopiero po odbiorze właściwego modułu. Replit: brak projektu; Context7: dokumentacja Compose dotycząca wydzielania komponentów i stanu. Tryb pracy bezpośrednio przez GitHub z instrukcjami AutoPilot/Superpowers.
