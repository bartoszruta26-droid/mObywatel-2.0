<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Audyt i plan: rozwijane ustawienia, QR oraz funkcje w przygotowaniu

## Baza i decyzja

Baza zależna: PR #411, `84699976095ea24365ab93dd336870847e16e580`. Main podczas rozpoczęcia: `087286da73ee0a6c6a9138c2884d6469f6ffd02a`.
Wybór architektury: rozwijane pozycje w istniejącym menu, bez otwierania osobnych tras na poziomie pierwszego kliknięcia. Nie zmieniono głównego okna ani dziedzinowej logiki, schematów QR, bezpieczeństwa, uprawnień, szyfrowania czy pochodzenia dokumentów.

## Ustalenia i wykonany zakres

- Ustawienia: wcześniejsze karty i kafelki wyłączały widok ustawień i przełączały flagi lub `activeService`. Po zmianie wszystkie 22 jawne pozycje oraz 6 narzędzi AI używają `InlineMenuEntry` (28 pozycji); statyczny odczyt nie wykazał pozostałych `ProfileActionCard` ani `MoreResourceTile` w tym menu. Sekcje główne pozostają rozwijane.
- QR: usunięto przełącznik `activeGenerator`; 6 sekcji (wizytówka, oferta OWD, odbiór oferty, transfer plików, vCard, adres URL) rozwijanych niezależnie. Generowanie oferty, skaner, import i eksport nadal wymagają osobnego działania. Nie zmieniono protokołów ani walidacji.
- Katalog rozwoju: 242 wpisy i 12 grup MASTER zachowane; każdy wpis rozwija treść w miejscu. Katalog 93 integracji Androida również obsługuje rozwijane szczegóły. Oba pozostają informacyjne.
- Wspólny komponent: zaokrąglona karta, semantyka rozwinięcia, klucz stanu, domyślnie zwinięta, montowanie treści po rozwinięciu.
- Kompatybilność: starsze złożone formularze osadzono w ograniczonym wysokością widoku. To etap przejściowy, nie docelowe pojedyncze przewijanie wszystkich formularzy. Poziom menu nie zmienia ekranu, lecz niektóre wewnętrzne operacje wciąż korzystają z odrębnych tras (np. wybór dokumentu, podpisany PDF, rejestr darowizn, skrót ustawień poczty, szczegóły modeli i Nextcloud). Nie wolno usuwać wymaganych potwierdzeń, systemowego wyboru pliku ani skanera.
- Zwijanie zwalnia kompozycję treści; niezapisane lokalne szkice i sesje mogą się zakończyć. Wymaga to odbioru i przeniesienia odpowiedniego stanu bez utrwalania haseł. Nie oznaczać tego jako zakończone.

## Kolejka dalszych prac (MASTER-04 i MASTER-09)

| ID | Zakres | Kryterium |
|---|---|---|
| NAV-01 | Wspólny komponent i menu ustawień | 28 pozycji głównych rozwija się niezależnie, zachowany widok nadrzędny |
| NAV-02 | Menu QR | 6 sekcji, bez automatycznego uruchomienia skanera/transferu; test zwinięcia i wznowienia |
| NAV-03 | Katalog rozwoju i Android | 242 i 93 wpisy, wyszukiwanie i szczegóły w miejscu |
| NAV-04 | Zastąpić zagnieżdżone widoki przewijania | Jeden nadrzędny scroll dla formularzy tam, gdzie możliwe; bez błędu nieograniczonej wysokości |
| NAV-05 | Głębokie podmenu AI, Nextcloud, dokumentów, finansów i kopii | Rozwijane w miejscu, bez zbędnych tras i bez naruszania autoryzacji |
| NAV-06 | Stan formularzy i cykl życia | Zachowanie niesensytywnych szkiców, świadome przerwanie operacji, brak sekretów w stanie zapisywanym przez system |
| NAV-07 | Testy dostępności i wydajności | TalkBack, duży tekst, orientacja, tablet, powrót systemowy, pomiar klatek i RAM |
| NAV-08 | Przeniesienie odebranych funkcji | Dopiero po dowodzie implementacji, CI, odbiorze funkcjonalnym i właściwych bramkach; jeden rzeczywisty wpis w menu działającym, usunięcie tylko odpowiadającej pozycji informacyjnej, zachowanie identyfikatora roadmapy |

NAV-01–03: kod na gałęzi, oczekuje na CI i odbiór; NAV-04–08: otwarte. Włączenie funkcji nie może zależeć jedynie od oznaczenia w JSON. Nie przeniesiono żadnej nowej funkcji medycznej ani AI do działających bez dowodu.

## Weryfikacja i aktualne PR

- #409: kompilacja, compliance i specjalistyczny test ruchu po korekcie przeszły; GUI w toku podczas odczytu.
- #410: wszystkie trzy przebiegi CI zakończone sukcesem podczas odczytu; kontrola wyglądu na urządzeniu pozostaje odrębna.
- #411: kompilacja i compliance sukces; GUI w toku podczas odczytu.
- Odczyt statyczny: 22 jawne pozycje i 6 narzędzi AI, 6 QR, 242 MENU. Dodano testy Compose rozszerzania, braku automatycznego generowania oferty, zachowania katalogu i wyszukiwarki. Nie wykonano lokalnego Gradle ani pełnego cyklu RED/GREEN; nowa gałąź wymaga CI.
- GitHub użyty bezpośrednio; odczytano instrukcje AutoPilot i Superpowers, Context7 dostarczył dokumentację Compose dotyczącą stanu i przewijania. Replit: brak projektu o podanej nazwie; nie tworzono zastępczej aplikacji.


## Naprawa NAV-04/07 po nieudanym GUI #412

Źródło: `73abb758f1ee7e35aec93c125fc9c754a12934c0`, workflow 48566305473, job 149229332569. Natywny smoke LLM zakończony sukcesem, instrumentacja Androida: 326 testów, 9 nieudanych, wszystkie BankAccountsNavigationTest. Siedem braków węzła po rozwinięciu sekcji, jeden timeout i jeden błąd widoczności. Zagnieżdżone przewijanie jest hipotezą wspólnej przyczyny, a nie potwierdzonym wynikiem pomiaru na urządzeniu. Usunięto wewnętrzne viewporty trzech formularzy: ogólne ustawienia wyglądu aplikacji, widoczność dokumentów, katalog edycji dokumentów. W trybie osadzonym przycisk Wstecz zwija formularz; samodzielny ekran zachowuje dotychczasowe przewijanie i nawigację. Test Wstecz weryfikuje teraz zwinięcie i pozostawienie otwartego menu, zamiast ponownego otwierania grupy. Pozostałe asercje funkcjonalne pozostają niezmienione. Nie zmieniano treści, pochodzenia, autentyczności ani grafiki dokumentów. Pozostałe viewporty i możliwe konflikty obsługi Wstecz przy kilku otwartych formularzach wymagają odbioru. Nie stwierdzono jeszcze naprawy dziewięciu testów; nowy SHA wymaga pełnego CI. PR #413 zależy od tej gałęzi i wymaga uzgodnienia z nową rewizją.


## Kontynuacja NAV-04/05 — wspólne przewijanie AI i Nextcloud

Baza #412: `9a9ac18c65fa375ea5c593eaf2be5e61da4af331`. Gałąź: `fix/inline-scroll-nextcloud-20261210`.
- Sześć narzędzi AI oraz Nextcloud w ustawieniach korzystają z nadrzędnego przewijania, bez ograniczonego wewnętrznego viewportu. Zachowano wariant samodzielnego ekranu.
- Nextcloud: lista modułów nie jest zastępowana ekranem wybranego modułu. Jedna sekcja modułu rozwijana w danym momencie; przełączenie czyści listę i komunikat poprzedniego modułu. Podczas operacji obsługiwanej przez rodzica przełączanie jest zablokowane. Zmiana konta wymaga zwinięcia modułu. Brak automatycznego pobierania danych na skutek kliknięcia nagłówka; dotychczasowe jawne akcje pozostają.
- Dodano dwa testy Compose: przełączanie i zwijanie modułów z widoczną listą oraz narzędzie TTS w przewijanym rodzicu. Odczyt kodu potwierdza zakres; nie przeprowadzono kompilacji lokalnej ani pełnego cyklu RED/GREEN.
- Nie zmieniono transportu, sekretów, magazynu, uprawnień, operacji na Tables ani integracji medycznej. Nie zapisano sekretów i treści użytkownika w stanie systemowym. Zwijanie nadrzędnej sekcji wciąż może kończyć aktywną kompozycję; blokada zagnieżdżonych operacji Tables i zachowanie szkiców wymagają odrębnego NAV-06. Nie uznano NAV-04/05 za ukończone.
- Context7: potwierdzenie jednego nadrzędnego przewijania oraz cyklu życia rememberCoroutineScope. Replit: brak projektu mObywatel-2.0.


## Kontynuacja REF-04 — podział Nextcloud

Baza pakietu #413: `412a3c62f4167e644504039b3c280a8fff46020e`. Wydzielono `NextcloudTablesPanel.kt` (237 linii) oraz `OfficialDeadlinePanel.kt` (82 linie, wraz z istniejącym OfficialDeadlinePlan). `NextcloudSettingsScreen.kt`: 469 → 180 linii. Liczenie obejmuje końcowy pusty wiersz. Zmieniła się organizacja kodu, nie liczba operacji ani zachowanie. Porównanie odczytanych treści trzech komponentów z bazą: identyczne po uwzględnieniu zmiany widoczności dwóch funkcji private → internal oraz importów. Nie zmieniono protokołów, magazynowania sekretów, mutacji Tables, walidacji terminów ani zabezpieczeń. Wymagane CI i testy na urządzeniu. Nadal otwarte: wydzielenie formularza połączenia, NAV-06 (cykl życia i szkice) oraz dalsze testy nawigacji. Nie deklaruje się poprawy szybkości bez pomiarów.


## Uzgodnienie #413 z poprawioną bazą #412

Zachowano oba zestawy zmian: bazę `7796596f5b0b73167de49b8f060aa1fbf09a7fb0` i wcześniejszy HEAD #413 `d4b9e2cea0c05b94cdb9b7817595b8035cab704a`. Pełne trzy inwentarze drzew Git bez obcięcia: 12 zmienionych ścieżek, 2 nakładające się. W MainActivity dwie zmiany osadzenia AI i Nextcloud nałożono na aktualną bazę; odwrócenie tych dwóch zmian odtwarza bazę bajtowo w odczytanym tekście. Zachowano oba uzupełnienia audytu, trzy rozłączne poprawki z #412 i siedem pozostałych zmian #413. Nie zmieniono treści dokumentów ani funkcji sieciowych. Nowy commit wymaga CI; brak lokalnego uruchomienia emulatora i Gradle. Context7: zalecenia Compose o współdzielonym przewijaniu.
