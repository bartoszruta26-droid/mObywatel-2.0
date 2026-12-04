# Audyt projektu Tor Onion Reader

**Werdykt: dokumentacja gotowa do przeglądu, nie ma podstawy do dopuszczenia wdrożenia.** Audyt architektury z 4 grudnia 2026 r. To autorski przegląd dokumentacji i zakresu repozytorium, nie niezależny audyt bezpieczeństwa, test penetracyjny, audyt kodu działającej aplikacji ani potwierdzenie anonimowości. Nie badano konfiguracji prywatnego hosta.

## Zakres i dowody

- Przejrzano drzewo głównej gałęzi repozytorium na podstawie `c534132959d792bdec35960c1122ce509122b79c`, listę przepływów pracy i zakres otwartych PR #289–#291. Te PR dotyczą Android Bridge lub osobnej przeglądarki testowej. Tor Onion Reader nie rozszerza ich zakresu, nie zależy od ich kodu i nie dodaje konfiguracji Android ani CI.
- Potwierdzono w źródłach producentów istnienie pakietów Debian ARM, obsługę publicznych usług onion w C Tor i Arti, możliwość użycia MCP oraz publikację klienta tunelu dla Linux ARM64. Nie potwierdzono architektury docelowego Pi, dostępności wersji zależności ani widoczności custom MCP w rozmowie z Julią.
- Nie wykonywano ruchu przez Tor, nie łączono się z Raspberry Pi ani nie zmieniano Apache2. Nie instalowano usług i nie wykonywano testów wydajności.

## Porównanie projektów

| Kandydat | Mocna strona | Decyzja dla pilota |
|---|---|---|
| [C Tor](https://gitlab.torproject.org/tpo/core/tor), GitLab Tor Project | Utrzymywany klient; aktualizacje w [pakiecie dystrybucji](https://packages.debian.org/trixie/tor) na wspieranej platformie. | **Wybrać.** Oficjalne źródło repozytorium potwierdza [polityka GitLaba Tor Project](https://tpa.torproject.org/policy/tpa-rfc-36-gitolite-gitweb-retirement/). Nie umieszczać skopiowanego kodu Tora w tym folderze. |
| [Arti](https://arti.torproject.org/FAQs/), GitLab Tor Project | Oficjalny klient Rust z obsługą połączeń onion i opcją osadzenia w programie. | Rezerwa dla aplikacji Rust; nie uznano go za szybszy bez pomiarów. |
| [Veilgate](https://gitlab.com/savvyhex/veilgate), GitLab.com | Zbliżony wzorzec bramy sieciowej. | Nie przyjmować ogólnej bramy wymagającej szerszego zakresu niż ustalony odczyt dokumentu. |
| [darkweb-mcp](https://github.com/farbodghasemlu/darkweb-mcp), GitHub | Wzorzec ograniczonego czasu i rozmiaru odpowiedzi oraz przetwarzania samego tekstu. | Punkt odniesienia, nie zależność. Nie używać wyszukiwarek ani nie kopiować kodu. |
| [Onion-Search-MCP](https://github.com/maximilianromer/Onion-Search-MCP), GitHub | Wzorzec integracji z przeglądarką. | Pominąć. Pełna przeglądarka i sesja są zbędne dla zatwierdzonych dokumentów tekstowych. |
| [Python SDK MCP](https://github.com/modelcontextprotocol/python-sdk) i [tunnel-client](https://github.com/openai/tunnel-client), GitHub | Oficjalne komponenty dla niewielkiego narzędzia i prywatnego połączenia. | Wybrać po sprawdzeniu wersji Pythona i dostępności appki w docelowej rozmowie. Na Linux ARM32 nie potwierdzono oficjalnego pakietu tunelu. |

Ocena jest jakościowa: zakres funkcji, utrzymanie i liczba zależności. Nie jest rankingiem przepustowości ani gwarancją bezpieczeństwa.

## Ustalenia i warunki zamknięcia

Wszystkie pozycje są **otwarte** do czasu dostarczenia dowodów. Priorytet opisuje wagę niespełnionego warunku projektowego, nie podatność wykrytą na istniejącym serwerze.

| ID i priorytet | Ryzyko | Warunek odbioru |
|---|---|---|
| R1 – wysoki | Narzędzie staje się ogólnym proxy lub próbuje pobierać z sieci lokalnej. | Własny rejestr zatwierdzonych dokumentów, tylko identyfikator na wejściu, brak przekierowań i podzasobów. Testy z atrapą potwierdzają brak połączenia przy niedozwolonej operacji. |
| R2 – wysoki | Wyłączenie Tor powoduje odczyt bez Tora. | Odczyt kończy się identyfikowalnym błędem i nie stosuje innej ścieżki komunikacji. Test mierzy faktyczne żądania wysłane do atrap. |
| R3 – wysoki | Treść strony wpływa na instrukcje asystenta. | Fragment jest oznaczony jako niezaufany, program nie wykonuje skryptów ani kolejnych akcji z treści. Test z własnym nieszkodliwym tekstem wzywającym do wykonania innego zadania musi wykazać brak dodatkowej akcji. Zob. [wytyczne OpenAI dotyczące prywatności i bezpieczeństwa](https://developers.openai.com/plugins/guides/security-privacy). |
| R4 – wysoki | Dostęp z zewnątrz lub nadmierne uprawnienia na Pi. | Potwierdzić prywatne połączenie, rozdzielenie procesów i brak anonimowego dostępu. Przy wariancie Apache2 potrzebna osobna aprobata konfiguracji i weryfikacja, że zwykłe witryny nie zmieniły działania. |
| R5 – średni | Zasób przeciąża pamięć lub blokuje usługę. | Sprawdzić ograniczenia przed i po dekodowaniu na fikcyjnych próbkach; rejestrować limity i przerwanie bez surowych danych. |
| R6 – wysoki | Treść odczytu, dane hosta lub poświadczenia trafiają niepotrzebnie do logów bądź repozytorium. | Nie utrwalać pełnych żądań ani treści. Sprawdzić logi pilota: wyłącznie czas, kategoria wyniku, rozmiar i anonimowy identyfikator operacji; dane uwierzytelniające poza repozytorium. Retencję uzgodnić z operatorem przed pilotem. Poinformować, że zwrócony tekst trafia do ChatGPT. |
| R7 – średni | Wtyczka działa poza Dots, lecz nie jest osiągalna w Julii. | Potwierdzić wprost odczyt nieszkodliwej próbki z docelowej rozmowy. Sprawdzić brak narzędzi do zapisu, odmowę dla nieznanego źródła i możliwość wyłączenia dostępu. Zob. [łączenie wtyczek w Dots](https://learn.chatgpt.com/docs/dots/computers-and-apps). |
| R8 – średni | Niejasna obsługa wersji, podatności zależności i licencje. | Zapisać wersje przed pilotem, uzgodnić częstotliwość aktualizacji i odpowiedzialność, przetestować powrót do poprzedniego wariantu. Przed dystrybucją kodu potwierdzić licencję nowej aplikacji i manifest zależności. |

## Decyzja o uruchomieniu

**Można:** zaplanować izolowany prototyp offline z atrapami. **Nie można jeszcze:** zmieniać Apache2, łączyć docelowego serwera lub udostępniać usługę publicznie. Przed pilotem należy potwierdzić wszystkie warunki wysokiego priorytetu w zakresie pilota, uzgodnić host i odbiorcę, a po wdrożeniu móc wyłączyć usługę bez zmiany cudzej konfiguracji. W raporcie następnego etapu wpisy rozdzielić na: sprawdzono statycznie, przetestowano lokalnie, potwierdzono na Pi, potwierdzono w Julii.
