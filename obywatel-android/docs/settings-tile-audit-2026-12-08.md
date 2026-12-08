<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Audyt kafelków ustawień i zakładki Więcej

Data: 2026-12-08. Zakres: kod Compose w gałęzi fix/dashboard-login-settings-20261208; nawigacja od MainActivity, menu Więcej i ustawienia oraz ekrany potomne. To audyt statyczny, nie odbiór urządzenia.

## Zasada
- Kafelki prowadzące do osobnego dokumentu lub ekranu pozostają odnośnikami.
- Rozbudowane grupy opcji i katalogi domyślnie zwinięte; operacje zapisu i komunikaty błędów dostępne bez zbędnych przejść.
- Nie zmieniać statusu, pochodzenia ani podpisów dokumentów podczas zmian układu.
- Nie przechowywać ustawień rozwinięcia jako danych dokumentu.

## Wyniki
| Obszar | Stan w kodzie |
|---|---|
| Więcej / Ustawienia | Pięć zwijanych grup, skróty do ekranów |
| Powiadomienia | Oddzielny widok ostatnich wpisów, historia i konfiguracja w sekcjach |
| AI | Rozdzielone rozmowa i konfiguracja, historia/projekty/domyslna rozmowa, modele |
| Poczta | Zwijane sekcje konta, POP3/SMTP, uwierzytelnianie; szkielet |
| Nextcloud | Zwijana konfiguracja i moduły; nowy moduł Tables |
| Wygląd aplikacji i legitymacji | Zwijane panele globalne i indywidualne, pojedynczy podgląd w edytorach |
| Biblioteka grafiki | Zwijane kategorie, podkategorie, import i katalog |
| Widoczność dokumentów | Zwijane ustawienia ikon i stylu oraz grupy dokumentów |
| Katalog edycji dokumentów | Zwijane grupy; osobne ekrany formularzy |
| Kopie automatyczne | Trzy osobne poddokumenty konfiguracji, stanu i odzyskiwania |
| Pomoc | Tematy zwinięte przy wejściu |
| Informacje prawne | Kafelki odnośników do odrębnych dokumentów; nie zwijać treści otwartego dokumentu |
| Historia działań | Filtry, zarządzanie i lista zdarzeń w sekcjach |
| Tłumaczenia | Zwijane pobieranie automatyczne i katalog modeli |
| Tor | Zwijane ustawienia trasy, regionu, User-Agent, profili, dodawania klienta i instrukcji |
| Certyfikaty | Zwijane dane generatora, podpis i pieczęć, zasoby, zarządzanie podpisami, X.509 |
| Rachunki | Zwijane ustawienia wydruku i katalogu PDF |
| Rachunki płatnicze | Wykresy nie są domyślnie rozwinięte |
| Darowizny | Zwijane dodawanie wpisu i ewidencja |
| Niepełnosprawność | Zwijane grupy danych, źródła, stopnia, wsparcia i oceny |
| Kościelne, rodowe, podmiotowe, urzędowe | Zwijane katalogi według kategorii |
| Katalog indywidualnego wyglądu | Grupowanie i zwijanie danych, fotografii, pól i podglądu |

## Dalsza weryfikacja
Przejrzano również kod podpisanych PDF, importowanych plików, projektanta układu, załączników, archiwum materiałów, historii chorób i formularzy JSON. Nie wszystkie wewnętrzne formularze tych ekranów zostały przebudowane. Należy sprawdzić w szczególności długie formularze specjalistyczne, rozbudowane zakładki projektanta i biblioteki podpisów, sekcje konfiguracji archiwum materiałów oraz zachowanie przewijania i fokusu. Pozostawić dostępne przyciski operacji trwających, błędy i nawigację. Testować również stan po zwinięciu, nieutracone dane robocze, zmianę orientacji i duże czcionki.

## Nextcloud Tables
Odczyt tabel przez OCS API v2, kolumn przez OCS API v2, wierszy przez API v1 z limit/offset po 50. Źródło kontraktów: nextcloud/tables, appinfo/routes.php i kontrolery ApiTablesController, ApiColumnsController, Api1Controller. Istniejące HTTPS, hasło aplikacyjne, zakaz przekierowań i limit odpowiedzi 2 MiB pozostają w mocy. Brak zapisu na serwerze i synchronizacji offline. Dane tabel pozostają w pamięci widoku, bez przekazywania do AI. Testy parsera dodane; wymagany odbiór na faktycznej instancji Tables.

Status: zmiany oczekują na kompilację i weryfikację CI; bez deklaracji kompletnego odbioru wizualnego.


## Kontynuacja audytu — drugi przebieg

- Biblioteka podpisów: osobne sekcje importu, rysowania i zapisanych podpisów; stan roboczy utrzymany w nadrzędnym komponencie.
- Projektant dokumentów: sekcje danych podmiotu i dokumentu, grafiki, projektowania układu, szablonów i eksportu. W projektancie rozdzielono dekoracje, właściwości elementu i zarządzanie stronami.
- Archiwum materiałów: rozdzielono diagnostykę Tor, konto, trasę oraz zakres i katalog pobierania. Postęp i przyciski zatrzymania nie są ukrywane w sekcjach.
- Rachunki: oddzielne dane rachunku, pozycje (każda osobno), osoba wystawiająca oraz zapisane PDF. Suma i akcja zapisu pozostają dostępne.
- PDF i podpisy: zwijana sekcja objaśnienia walidacji; nie zmieniono mechanizmów walidacji ani statusu podpisów.
- Załączniki oryginalne: zwijana sekcja.
- Formularze ewidencyjne: zwijane dane w trybie edycji; zwykły odczyt zachowany.
- Wspólny komponent: minimalny obszar dotyku 48 dp, semantyka przycisku i opis stanu dla technologii asystujących.
- Testy: dodano przypadek wielopoziomowego zwijania, ponownego otwarcia i zachowania danych roboczych przechowywanych ponad sekcjami; dostosowano testy nawigacji do aktualnej hierarchii i przycisku logowania.

Ograniczenia: audyt dotyczy kodu. Nie jest potwierdzeniem działania każdego formularza, zachowania każdego lokalnego stanu po zwinięciu ani poprawnego renderowania na urządzeniu. Wymagane są zakończone CI, testy emulatora i sprawdzenie fizyczne. Poprzednie przebiegi CI były anulowane przy kolejnych zmianach. Nie scalać na podstawie wyników starszego SHA.


## Aktualizacja bazy JSON z GitHub
- Źródło: publiczne repozytorium bartoszruta26-droid/mObywatel-2.0, gałąź main, katalog app/src/main/assets/content/documents/official w module obywatel-android.
- Zweryfikowano 255 plików dokumentów i indeks v5 na main oraz gałęzi PR, bez braków i duplikatów.
- Ustawienia: kontrola ręczna, opcjonalny harmonogram WorkManager co 24 h, domyślnie sieć nielimitowana, przywracanie katalogu wbudowanego.
- Źródło przypięte do SHA commitu; kontrola Git blob SHA-1, ograniczenia wielkości i ścisły parser JSON; zapis atomowy całego zgodnego zestawu. Jest to kontrola spójności plików po HTTPS, nie podpis kryptograficzny wydawcy.
- Odczyt aktualizacji przez OfficialDocumentContentRepository: zgodne wartości domyślne i sugestie. Nie zmieniamy tytułów, kolejności pól, identyfikatorów, ostrzeżeń prawnych, tras ani mechanizmów podpisu. Nowe typy wymagają APK. Niezgodne wpisy zachowują poprzedni zgodny wariant. Dane osobowe, dokumenty użytkownika i własne szablony nie są wysyłane do GitHub.
- Automatyczne aktualizacje są domyślnie wyłączone. Brak gwarancji dokładnej godziny wykonywania zadania na Androidzie.
- Testy jednostkowe polityki dodano; potrzebna weryfikacja rzeczywistego pobrania i powrotu do poprzedniego katalogu na emulatorze. Nie deklarować pomyślnego CI przed uzyskaniem wyniku dla aktualnego SHA.
