# Założenia Tor Onion Reader

Data projektu: 4 grudnia 2026 r. Wersja dokumentacji: 0.1. Odbiorca: użytkownik prywatny z własnym Raspberry Pi i zatwierdzonymi publicznymi źródłami tekstowymi.

## 1. Cel i granice

Cel: uzyskać cytowalny fragment wskazanego wcześniej publicznego dokumentu `.onion` oraz móc odróżnić sukces, błąd i wynik niepełny. Prototyp nie ma przeszukiwać sieci, skanować usług ani wykonywać dowolnych żądań. Nie przyjmuje dowolnego URL, zapytania do wyszukiwarki, ścieżki lokalnej, polecenia, pliku, nagłówków ani ciasteczek. Nie loguje się do witryn i nie korzysta z mechanizmów zmian tożsamości. Nie podejmuje dalszych działań na podstawie treści strony. Nie dotyka aplikacji mObywatel, formularzy urzędowych, dokumentów tożsamości ani produkcyjnych danych.

## 2. Przepływ i role

```text
Użytkownik → ChatGPT / Julia → prywatne połączenie MCP
                                  ↓
                     Tor Onion Reader na Raspberry Pi
                                  ↓
                     lokalny klient Tor → wskazany dokument
```

- **Operator Pi** zatwierdza wpisy rejestru poza rozmową, ustawia widoczność i może wyłączyć usługę. Program działa jako oddzielna usługa bez uprawnień administratora i bez dostępu do konfiguracji innych aplikacji.
- **ChatGPT / Julia** otrzymuje jedno narzędzie odczytu. Nie ma narzędzi do edycji rejestru, uruchamiania poleceń, ustawiania sieci czy dostępu do serwera.
- **Tor** służy wyłącznie do odczytu zatwierdzonego publicznego zasobu, a prywatne połączenie MCP służy wyłącznie do transportu żądań wtyczki. To dwie odrębne granice zaufania.
- **Apache2** nie jest zależnością pierwszego wariantu. W wariancie awaryjnym udostępniałby tylko uwierzytelniony endpoint MCP, za osobną decyzją i audytem konfiguracji; brak gotowości do tunelu nie oznacza automatycznej zmiany ekspozycji.

## 3. Kontrakt narzędzia

| Pole | Założenie |
|---|---|
| Nazwa | `read_approved_source` |
| Dane wejściowe | Wyłącznie `source_id` z prywatnego rejestru; identyfikator wskazuje konkretny dokument, nie całą domenę. |
| Dane wyjściowe | Identyfikator, końcowy zatwierdzony URL jako źródło, tytuł, tekst, czas pobrania UTC, flaga przycięcia oraz oznaczenie danych niezaufanych. Bez surowego HTML, nagłówków i danych diagnostycznych hosta. |
| Obsługiwane treści | Publiczne dokumenty tekstowe i HTML; tylko tekst do odpowiedzi. Brak podzasobów, załączników i wykonywania skryptów. |
| Przekierowania | Domyślnie odrzucane. Zmiana URL wymaga osobnego zatwierdzenia wpisu przez operatora. |
| Błąd | Stabilna kategoria: niezatwierdzone źródło, niedostępny Tor/źródło, nieobsługiwany format, limit lub brak uprawnień. Bez ujawniania lokalnych ścieżek i sekretów. |
| Limity pilota | Jeden aktywny odczyt na użytkownika, maks. 30 s łącznie, do 512 KiB przetworzonej odpowiedzi i maks. 12 tys. znaków w zwracanym tekście. To wartości startowe do zweryfikowania, nie wynik benchmarku. |

Zatwierdzanie źródła nie czyni tekstu wiarygodnym ani instrukcji ze strony uprawnionymi. Cytaty zachowują adres i rozdzielenie materiału źródłowego od odpowiedzi. Klient nie podejmuje nowych działań na polecenie znalezione w materiale.

## 4. Fazy, mierniki i kryteria odbioru

1. **Rozpoznanie hosta, tylko po udzieleniu dostępu:** wersja OS, architektura systemu użytkowego, dostępność aktualnie wspieranego pakietu Tor i Pythona, możliwość uruchomienia oficjalnego klienta tunelu oraz wpływ na Apache2. Nie udostępniać danych hosta w repozytorium.
2. **Prototyp offline:** narzędzie z rejestrem fikcyjnych identyfikatorów i atrapą odczytu. Potwierdzić, że nieznany identyfikator nie powoduje połączenia, a niedostępność Tora kończy się błędem bez połączenia zastępczego. Wszystkie próby na własnych fikcyjnych danych.
3. **Pilot na Pi:** jedno lub dwa zatwierdzone publiczne źródła instytucjonalne wybrane na podstawie oficjalnej strony wydawcy. Potwierdzić działanie odczytu i odmowy oraz brak zmiany w działaniu Apache2. Odrębnie wykazać wywołanie narzędzia przez docelową wtyczkę w Julii; działanie na innym kliencie MCP nie spełnia tej bramki.
4. **Eksploatacja dopiero po przeglądzie:** utrwalone wersje zależności, kontrolowana aktualizacja, porównanie wyniku przed i po, sposób szybkiego wyłączenia usługi bez ingerencji w Apache2. Nie publikować wtyczki bez osobnej dyspozycji.

W pilocie zapisać osobno czas startu klienta Tor i czas odczytu po jego gotowości, odsetek poprawnych odczytów, limity, obciążenie i szczyt pamięci Pi. Raport odróżnia pomiar na atrapach od pomiaru na Torze. Kryterium bezpieczeństwa: 100% zaplanowanych odmów ma zakończyć się bez wysłania niedozwolonego żądania i bez rozwijania drugiej akcji. Progu użytkowej wydajności nie ustala się przed zebraniem pomiarów.
