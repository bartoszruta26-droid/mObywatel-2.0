# OXR — opcjonalny czytnik dokumentów

**[Powered by SoMark OXR](https://github.com/SoMarkAI/OXR)**

Status: adapter Kotlin i testy kontraktu; brak aktywacji w interfejsie, wdrożenia serwera oraz potwierdzonego wyniku kompilacji.

## Architektura

- Zachować obecne lokalne silniki OCR (PP-OCR i ML Kit). Nie zmieniać ich domyślnych ustawień.
- OXR działa na osobnym, zaufanym serwerze Linux/NVIDIA; dokumentacja projektu wskazuje 24 GB VRAM jako minimum do testów i 48 GB jako zalecenie do dłuższych dokumentów i większej współbieżności.
- Adapter przesyła tylko wybrany plik PDF/PNG/JPEG po indywidualnej zgodzie do skonfigurowanego endpointu HTTPS kończącego się na /v1/parse/sync. Nie ma domyślnego serwera publicznego. Własny serwer za uwierzytelnionym reverse proxy TLS.
- Wynik Markdown i JSON (pages) przeznaczony jest do niezależnego czytnika ogólnych dokumentów; nie jest dowodem autentyczności ani źródłem do generowania lub modyfikowania dokumentów urzędowych.
- Używać wyniku jako niezaufanego tekstu, bez aktywnego HTML i automatycznego pobierania zasobów. Brak zapisu i logowania treści oraz klucza API w adapterze. Limit wejścia i odpowiedzi 16 MiB, wyłączone przekierowania i ponawianie połączenia. Wywoływać poza wątkiem UI.
- Przed udostępnieniem interfejsu dodać wybór pliku, wyświetlenie nazwy serwera, osobne potwierdzenie wysyłki, anulowanie, obsługę błędów, bezpieczne przechowywanie klucza i widoczny odnośnik z atrybucją.

## Weryfikacja

Kontrakt sprawdzono względem README, oxr/server/routes.py, oxr/server/schemas.py oraz oxr/pipeline/orchestrator.py projektu OXR. Testy JVM adaptera nie wymagają sieci. Uruchomienie z katalogu obywatel-android: `./gradlew :app:testDebugUnitTest --tests '*OxrDocumentReaderTest'`. Dalsza weryfikacja na własnym serwerze wyłącznie z syntetycznymi plikami: PDF, PNG, JPEG, polskie znaki, tabele, błędy API, rozmiary odpowiedzi i brak zgody.

## Licencja

OXR Open Source License jest oparta na Apache 2.0, ale zawiera dodatkowe postanowienia. Przy udostępnianiu osobom trzecim należy zapewnić widoczne „Powered by SoMark OXR” wraz z odnośnikiem; próg finansowania lub przychodu 2 mln USD może wymagać osobnej licencji komercyjnej, z wyjątkami dla użytku osobistego i badań niekomercyjnych. Przed dystrybucją sprawdzić pełne warunki: https://github.com/SoMarkAI/OXR/blob/main/LICENSE. Adapter nie zawiera wag ani kodu źródłowego OXR.
