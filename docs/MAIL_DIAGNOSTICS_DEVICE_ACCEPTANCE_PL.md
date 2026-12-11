<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Diagnostyka poczty: odbiór poprawek na urządzeniu

## Zakres i stan

Instrukcja odnosi się do main 4be6cb6c837705675f7208eb7cb5885d2db952c7.
PR #580, #581, #582, #584 są scalone. Dalsze funkcje #583, #585,
#587, #588, #589, #591, #592, #594 wymagają osobnego potwierdzenia CI
i integracji. Nie należy traktować funkcji z otwartego PR jako wydanej.

## Bezpieczne wykonanie testu poczty

1. Ustal wersję zainstalowanego APK, SHA źródłowy i zgodność podpisu aktualizacji.
2. Otwórz Więcej → Pomoc i informacje → Debug, wybierz VERBOSE i wyczyść rejestr.
3. Otwórz ustawienia poczty z menu lub skrzynki. Oba wejścia powinny
   korzystać z jednego formularza i tego samego zaszyfrowanego konta.
4. Porównaj adres serwera, port, tryb TLS i metodę logowania z działającym
   klientem pocztowym. Hasła nie kopiuj do zgłoszenia błędu ani do raportu.
5. Wprowadź hasło w aplikacji, pozostawiając wszystkie jego znaki bez zmian.
   Nie przekazuj go osobie diagnozującej. Jeżeli dostawca wymaga hasła
   aplikacji, użyj go zgodnie z ustawieniami dostawcy.
6. Uruchom test poczty przychodzącej. Nie wysyła on wiadomości.
7. Uruchom osobno test SMTP bez wysyłania. Wysyłka rzeczywistej wiadomości
   wymaga osobnego świadomego działania.
8. Wróć do Debug i skopiuj raport po sprawdzeniu jego treści. Do zgłoszenia
   dołącz wersję aplikacji, wynik testu, protokół i kategorię błędu.
   Nie dołączaj sekretów, wiadomości, zrzutów formularza z danymi osobowymi
   ani pełnych transkrypcji protokołu.
9. Po zakończeniu diagnozy ustaw ERROR lub OFF i wyczyść rejestr.

## Interpretacja rejestru

- CONNECT_AND_AUTH: wspólny etap połączenia i uwierzytelnienia; sam START
  nie potwierdza ani udanego TLS, ani zalogowania.
- OPEN_INBOX: otwarcie lub uzyskanie folderu.
- READ_INBOX: odczyt informacji ze skrzynki, np. liczby wiadomości.
- SUBMIT: przekazanie wiadomości do transportu SMTP. Błąd po rozpoczęciu
  wysyłki nie jest automatycznym dowodem niedostarczenia.
- AUTHENTICATION: biblioteka zgłosiła błąd uwierzytelniania; nie przesądza,
  czy przyczyną jest hasło, mechanizm logowania, wymóg hasła aplikacji
  albo ograniczenie konta.
- TLS, DNS, TIMEOUT, CONNECTION: odpowiednio kategorie błędów szyfrowania,
  rozwiązywania nazwy, przekroczenia czasu lub połączenia.
- CONFIGURATION: błąd konfiguracji. Dodatkowe rejestrowanie przygotowania
  formularza przed połączeniem jest przedmiotem #594.

Nie wyłączaj sprawdzania certyfikatu, nie przechodź na nieszyfrowane
połączenie ani nie wykonuj automatycznych serii prób logowania.
Zdarzenia mają znaczniki UTC, numery porządkowe i opcjonalne czasy operacji.
Rejestr procesu przechowuje maksymalnie 300 zdarzeń; restart usuwa historię.

## Macierz odbioru

| ID | Próba | Kryterium | Dowód |
| --- | --- | --- | --- |
| M01 | Wejście do ustawień z obu miejsc | Ten sam formularz i zapis konta | Zrzut bez danych osobowych / test GUI |
| M02 | Syntetyczne hasło zawierające spacje i Unicode | Dokładny zapis i odczyt | Test jednostkowy i instrumentalny |
| M03 | Test poprawnej konfiguracji IMAP | CONNECT_AND_AUTH OK, następnie odczyt skrzynki | Lokalny raport |
| M04 | Test SMTP bez wysyłki | Wynik połączenia bez SUBMIT | Lokalny raport |
| M05 | POP3 na własnym koncie, jeśli obsługiwany | Odczyt skrzynki przez TLS | Lokalny raport |
| M06 | Brak hasła w izolowanym koncie testowym | Brak próby połączenia; po #594 wpis CONFIGURATION | Test syntetyczny |
| M07 | Błędy TLS/DNS/timeout | Rozróżnienie kategorii bez treści wyjątków | Testy syntetyczne |
| M08 | OFF | Brak nowych wpisów, niezmieniony wynik operacji | Test bufora |
| M09 | Nextcloud/CardDAV po #583 | Wynik HTTP i czas bez adresów oraz treści | Testy syntetyczne |
| M10 | Filtry po #589 i ustawienie poziomu po #591 | Filtry nie kasują historii, restart zachowuje poziom, nie historię | Test GUI i ponowne uruchomienie |

## Zasady odbioru pozostałych prac

Rozwijany edytor należy sprawdzić pod kątem przewijania, zapisu i
przywracania adnotacji. Stałe oznaczenia nieurzędowego charakteru lokalnych
dokumentów muszą pozostać widoczne niezależnie od treści własnej adnotacji.
W diagnostyce ruchu odróżniać ograniczenie systemowe od niedostępnego
obserwatora; zachować ustawienia dostępności i jawne działanie użytkownika.
Ekran zarządzania modelami AI nie może umożliwiać usunięcia aktywnego
modelu ani działań na niepotwierdzonej liście instalacji.

Odbiór wersji: dokładny SHA, komplet wymaganych kontroli CI, niezależne
sprawdzenie zintegrowanego main, poprawny APK i próby na urządzeniu.
Nie oznaczać nieuruchomionego testu jako zaliczonego.
