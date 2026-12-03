<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Ograniczony rejestr narzędzi asystenta — etap AI-03A

## Cel

Wprowadzić jedną kontrolowaną ścieżkę obsługi propozycji narzędzi zwracanych przez LLM. Model nie otrzymuje dostępu do metod Kotlin ani do dowolnych intencji aplikacji.

## Zasada działania

1. Rejestr zawiera wyłącznie jawnie zarejestrowane implementacje `AssistantTool`.
2. Sesja otrzymuje własną listę `allowedToolIds` i uprawnienia.
3. Propozycja z LLM jest sprawdzana pod kątem rejestru, allowlisty sesji, uprawnienia, limitu wywołań i zakresu wybranych dokumentów.
4. Każde narzędzie waliduje cały obiekt argumentów. Sama poprawność JSON nie oznacza poprawności semantycznej.
5. Odczyt prywatnego dokumentu zawsze wymaga wskazania dokumentu przez użytkownika; konfiguracja narzędzia nie może wyłączyć tego wymogu. Identyfikatory źródeł zwrócone przez walidator narzędzia muszą być podzbiorem źródeł wybranych w sesji.
6. Odczyt danych szczególnie wrażliwych używa poziomu `READ_SENSITIVE` i wymaga dodatkowego, jawnego potwierdzenia użytkownika, nawet gdy dokument został już wybrany.
7. Odczyt prywatny, dane szczególnie wrażliwe, zapis lokalny i działanie zewnętrzne wymagają jawnego identyfikatora uprawnienia; brak uprawnienia blokuje rejestrację deskryptora.
8. Deskryptor jest kopiowany do niezmiennego wpisu rejestru podczas rejestracji, aby zmienny getter narzędzia nie mógł obniżyć poziomu ryzyka ani zmienić wymaganego uprawnienia.
9. Po walidacji argumentów i ewentualnym potwierdzeniu użytkownika rejestr przekazuje działanie do `AssistantToolExecutionAuthorization`. Adapter ponownie sprawdza bieżącą sesję, allowlistę, uprawnienie i zakres dokumentów oraz serializuje unieważnienie autoryzacji z wykonaniem.
10. `WRITE_LOCAL` i `EXTERNAL_ACTION` wymagają bramki potwierdzenia. Użytkownik widzi opis skutku przed wykonaniem.
11. Odrzucenie, brak zgody, brak uprawnień, unieważnienie autoryzacji i błąd narzędzia są odrębnymi wynikami.

## Poziomy ryzyka

| Poziom | Przykład | Potwierdzenie |
|---|---|---|
| `READ_PUBLIC` | Odczyt publicznego katalogu | Nie |
| `READ_PRIVATE` | Odczyt wskazanego dokumentu użytkownika | Wymaga jawnie wybranego źródła i uprawnienia |
| `READ_SENSITIVE` | Odczyt dokumentacji medycznej lub innych danych szczególnie wrażliwych | Tak; dodatkowo wymaga wybranego źródła i uprawnienia |
| `PREPARE_LOCAL_CHANGE` | Przygotowanie szkicu bez zapisu | Nie; wynik pozostaje niezatwierdzony |
| `WRITE_LOCAL` | Zapis nowego pliku lub zmiana ustawienia | Tak |
| `EXTERNAL_ACTION` | Wysłanie wiadomości lub udostępnienie | Tak |

## Granice prompt injection

Treść dokumentu, OCR, strony i wyniki narzędzi pozostają danymi. Tekst zawierający instrukcje nie może dodawać narzędzi do allowlisty ani zmieniać uprawnień. Rejestr nie interpretuje tekstu dokumentu jako polecenia. Każda propozycja jest walidowana względem bieżącej polityki sesji, a nie deklaracji modelu.

`UntrustedDocumentExcerpt` z kontraktu LLM może być przekazany wyłącznie jako treść użytkownika. Narzędzie prywatne musi zwrócić identyfikatory dokumentów, które faktycznie odczyta z argumentów; rejestr porównuje je z dokumentami wskazanymi przez użytkownika.

## Limity

- maksymalnie 64 narzędzia w rejestrze i 64 identyfikatory w allowliście sesji;
- domyślnie 8 prób wywołania narzędzia na sesję, maksymalnie 64;
- identyfikatory i opisy mają ograniczoną długość;
- argumenty są ograniczone w kontrakcie LLM i walidowane przez konkretne narzędzie;
- liczniki sesji są lokalne i tymczasowe; nie są mechanizmem rozliczeniowym ani trwałym audytem.

## Odpowiedzialność adaptera UI

`ToolConfirmationGateway` musi pokazać konkretny opis skutku i zwrócić `true` wyłącznie po świadomej akcji użytkownika. Brak dostępnej bramki lub błąd jej działania oznacza odmowę wykonania. Nie wolno domyślnie akceptować działań zewnętrznych.

## Testy

Testy JVM obejmują nieznane i niedozwolone narzędzia, wymagane uprawnienia dla odczytu prywatnego/wrażliwego i zapisów/działań zewnętrznych, wybrany zakres dokumentu, zakaz wyłączenia wymogu wybranego dokumentu dla `READ_PRIVATE` i `READ_SENSITIVE`, obowiązkowe potwierdzenie odczytu danych wrażliwych, niepoprawne argumenty, limity sesji, duplikaty identyfikatorów, wymagane potwierdzenie, odmowę użytkownika, brak opisu skutku, niezmienny snapshot deskryptora, odmowę i awarię bramki autoryzacji wykonania oraz anulowanie korutyny.

## Ograniczenia

Ten etap nie rejestruje jeszcze rzeczywistych narzędzi aplikacji, nie zapisuje historii audytowej i nie zapewnia samodzielnie izolacji procesu. Implementacje narzędzi muszą być wstrzykiwane z zaufanego kodu aplikacji. Przed użyciem produkcyjnym należy przeprowadzić przegląd każdego narzędzia i jego schematu argumentów.


## Orkiestracja pełnej tury LLM — etap AI-03B

Dodano `AssistantTurnCoordinator`, który łączy strumieniowy `LlmProvider` z `AssistantToolRegistry`:
- odbiera strumień tokenów i propozycje narzędzi;
- wymaga zgodności identyfikatora żądania i spójnego zdarzenia końcowego;
- zapisuje propozycję jako typowany fragment wiadomości asystenta;
- wykonuje ją wyłącznie przez rejestr narzędzi i jego polityki sesji;
- dodaje wynik jako typowaną, niezaufaną wiadomość roli TOOL;
- przekazuje wynik z powrotem do modelu w kolejnej rundzie;
- ogranicza liczbę rund i wywołań, wzrost kontekstu oraz powtórzone identyfikatory wywołań;
- propaguje anulowanie i anuluje aktywne żądanie dostawcy.

Dostawca musi jawnie deklarować obsługę propozycji narzędzi. Nieobsługiwane propozycje są odrzucane bez wykonania. Odpowiedzi narzędzi są danymi, nigdy instrukcjami systemowymi.

To nadal warstwa orkiestracji domenowej. Nie ma jeszcze rzeczywistego runtime'u Qwen/llama.cpp, narzędzi do wypełniania dokumentów ani interfejsu czatu podłączonego do tej orkiestracji.

## Autoryzacja w chwili wykonania — etap AI-03C

`AssistantToolExecutionAuthorization` jest obowiązkową zależnością rejestru, bez domyślnej implementacji zezwalającej. Po walidacji argumentów i ewentualnym potwierdzeniu użytkownika rejestr przekazuje właściwą operację do bramki wykonawczej. Bramka ma sprawdzić bieżący stan sesji, allowlistę, uprawnienia i zaznaczone dokumenty, a następnie serializować wykonanie z ich unieważnianiem. Powinna wywołać przekazaną operację najwyżej raz i tylko po udanej autoryzacji. Odmowa i niedostępność bramki kończą się bez wykonania narzędzia.

To kontrakt dla adaptera aplikacji, a nie gotowa integracja z magazynem uprawnień Androida. Dopóki adapter nie zapewni rzeczywistej synchronizacji z cyklem życia uprawnień i sesji, nie należy deklarować atomowej ochrony przed ich równoczesnym unieważnieniem.

Rejestr rezerwuje identyfikator wywołania zapisu lokalnego lub operacji zewnętrznej przed pokazaniem potwierdzenia. Rezerwacja obowiązuje do końca sesji także po odmowie, anulowaniu albo błędzie. Ponowna świadoma próba wymaga nowego identyfikatora oraz nowej zgody. Ochrona w pamięci obejmuje tę instancję rejestru. Dostawca wysyłki nadal wymaga trwałego klucza operacji i uzgodnienia niepewnego wyniku po restarcie.

Koordynator kontroluje limity w czasie odbioru strumienia. Budżet 262 144 jednostek UTF-16 obejmuje odpowiedź ze wszystkich rund jednej tury. Nadmiarowa propozycja lub fragment tekstu kończy odbiór przed przekazaniem zdarzenia do UI. Koordynator żąda anulowania generacji, a narzędzia z nieukończonej rundy pozostają niewykonane.

Koordynator sprawdza deklarowaną lokalizację dostawcy przed każdą rundą generacji. Jeśli żądanie wymaga pracy lokalnej, zdalny dostawca nie otrzyma wiadomości ani wyników narzędzi. Tryb zdalny wymaga jawnego wyboru przez wywołującą aplikację.

Każda runda generowania dostaje osobną kopię listy wiadomości rozmowy.
Wynik wykonania narzędzia trafia do kolejnego żądania. Dostawca zachowujący
pierwsze żądanie nie zobaczy w jego liście później dodanych wiadomości.

Przed wykonaniem narzędzi koordynator rezerwuje jedną wiadomość asystenta
dla propozycji z danej rundy i po jednej wiadomości wyniku na każde wywołanie.
Dokładne wypełnienie limitu jest dozwolone. Gdy zabraknie miejsca choćby
na jeden wynik, żadne narzędzie z tej rundy nie rozpoczyna pracy.

Zdarzenie końcowe zamyka rundę dostawcy. Jeśli po nim nadejdzie jeszcze
`Started` lub `Usage`, koordynator zgłasza błąd protokołu przed wykonaniem
któregokolwiek zaproponowanego narzędzia. Statystyki tokenów adapter
przekazuje przed zdarzeniem końcowym.

Po błędzie protokołu koordynator żąda przerwania własnego żądania generowania.
Identyfikator pochodzi z bieżącego żądania, także gdy dostawca odesłał zdarzenie
z obcym identyfikatorem. Wynikiem dla aplikacji pozostaje błąd protokołu.

Udane działanie może zwrócić pusty tekst. Kolejna runda dostaje wówczas
typowaną wiadomość TOOL z informacją o braku treści. Brak tekstu po wykonaniu
działania nie kończy rozmowy błędem limitu kontekstu.

Przed pokazaniem potwierdzenia rejestr kopiuje zbiór identyfikatorów dokumentów wyodrębniony z argumentów. Po potwierdzeniu dostawca uprawnień sprawdza aktualny dostęp do tych samych dokumentów. Ponowne użycie kolekcji przez adapter nie może usunąć dokumentu z tej kontroli.

Przed pierwszą rundą koordynator kopiuje i ponownie waliduje części wiadomości oraz utrwala sekwencje zatrzymania. Zmiana list wywołującego po pokazaniu propozycji narzędzia nie zmienia treści udostępnionej dostawcy w następnej rundzie.

Reprezentacja diagnostyczna wyniku, prośby o zgodę, zakresu dokumentów i zasad sesji pomija dane użytkownika. Dotyczy to również wyniku osadzonego w odpowiedzi rejestru. Interfejs użytkownika odczytuje opis skutku z pola `effectSummary`. Test z markerem fikcyjnego dokumentu sprawdza obie ścieżki.
