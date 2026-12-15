<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Qwen Coder — kandydat do katalogu instalacyjnego

Stan weryfikacji metadanych: 14 grudnia 2026 r. To zapis źródłowy, nie podpisany manifest, nie dowód instalacji ani uruchomienia na Androidzie.

| Pole | Wartość |
| --- | --- |
| Repozytorium wydawcy | Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF |
| Rewizja | bf1da6ca8f02b444067db175f02a14e74f49c5c0 |
| Plik | qwen2.5-coder-0.5b-instruct-q4_k_m.gguf |
| Kwantyzacja | Q4_K_M |
| Rozmiar w bajtach według Git LFS | 491400064 |
| SHA-256 według Git LFS | 1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32 |
| Licencja deklarowana w karcie modelu | Apache-2.0 |
| Status | Kandydat; wagi niepobrane, brak odbioru na urządzeniu |

Źródła:
- [Commit wydawcy z metadanymi pliku](https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/commit/bf1da6ca8f02b444067db175f02a14e74f49c5c0)
- [Karta modelu i licencja](https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF)
- [Metadane pliku](https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/blob/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf)

Domyślne publiczne odnośniki aplikacji są przypięte do pełnego commitu; identyfikator preferencji pozostaje niezmieniony. Pozostałe odnośniki nadal są odkrywcze i mogą wskazywać ruchomą gałąź. Odkrywczy identyfikator zawierający ukośnik nie jest identyfikatorem instalacyjnym manifestu.

## Warunki włączenia do zaufanego katalogu

1. Zweryfikować rzeczywiste bajty artefaktu według rozmiaru i SHA-256; sprawdzić metadane GGUF, licencję i szablon rozmowy.
2. Uzgodnić odrębny stabilny identyfikator instalacyjny zgodny z parserem manifestu oraz wersję; nie zmieniać publicznej preferencji w dowód instalacji.
3. Zmierzyć rzeczywiste wymagania RAM i zgodność ABI na urządzeniu; rozmiar GGUF nie jest wymaganiem RAM.
4. Przygotować autoryzowany podpis manifestu i aktualny zaufany checkpoint istniejącym mechanizmem; nie używać materiałów testowych w produkcji.
5. Użyć istniejącej ścieżki weryfikacji i instalacji, a następnie wykonać lokalny test generowania na fizycznym Androidzie. Nie rozszerzać uprawnień MCP.

Nie dołączono wag do APK ani repozytorium. Nie wprowadzono obejścia weryfikacji podpisów.

## Lokalna kontrola pobranego pliku

Po niezależnym pobraniu dokładnego pliku z przypiętej rewizji, uruchom w katalogu repozytorium:

```sh
python3 scripts/verify_qwen_coder_artifact.py /ścieżka/do/modelu.gguf
python3 -m unittest discover -s tests -p test_verify_qwen_coder_artifact.py
```

Weryfikator wyłącznie czyta lokalne bajty i porównuje je z rozmiarem oraz SHA-256 z powyższej tabeli. Wynik MATCH i kod wyjścia 0 nie są podpisem manifestu ani dowodem inferencji. Każda odmowa zwraca kod 1. Nie pobiera wag, nie ładuje JNI i nie modyfikuje pliku. Kontrola zmiany pliku w trakcie odczytu jest dodatkowym lokalnym sprawdzeniem, nie gwarancją niezmienności po zakończeniu.

## Odczyt nagłówka GGUF

```sh
python3 scripts/inspect_qwen_gguf_header.py /ścieżka/do/modelu.gguf
python3 -m unittest discover -s tests -p test_inspect_qwen_gguf_header.py
```

Inspektor odczytuje wyłącznie pierwsze 24 bajty wariantu little-endian GGUF v2/v3. Wynik HEADER_OBSERVED oznacza tylko rozpoznany nagłówek i deklarowane liczby tensorów oraz metadanych. Nie potwierdza pełnej struktury, zawartości metadanych, autentyczności ani zgodności modelu z urządzeniem. Weryfikacja skrótu SHA-256 pozostaje oddzielnym krokiem.

## Korpus oceny odpowiedzi polskojęzycznych

Plik [qwen-polish-evaluation-fixtures.json](qwen-polish-evaluation-fixtures.json) zawiera dziesięć syntetycznych poleceń, bez danych osobowych i dokumentów użytkownika. Nie uruchamia modelu ani nie stanowi oceny jakości.

Każde polecenie należy uruchomić w osobnej pustej rozmowie, dla tego samego zweryfikowanego modelu, profilu i liczby wątków. Zapisać wersję aplikacji, wersję modelu, klasę urządzenia i parametry generowania. Porównywać odpowiedź z polem expected po usunięciu wyłącznie białych znaków na początku i końcu; nie normalizować znaków wewnętrznych ani polskich znaków diakrytycznych. Odpowiedź niepełna lub zakończona limitem pozostaje odrębnym wynikiem.

Raportować liczbę zgodnych odpowiedzi na 10, liczbę błędów i przerw oraz osobno czas do pierwszego tekstu, czas pełnej odpowiedzi i obserwowane zużycie pamięci. Wyniki nie zastępują testów bezpieczeństwa ani weryfikacji podpisanego katalogu. Nie przedstawiać danych syntetycznych jako pomiarów fizycznego Androida.

### Obliczenie wyników prób

Zapisz wyniki syntetycznych prób w osobnym lokalnym pliku JSON, jako tablicę obiektów zawierających dokładnie pola id, status i text. Identyfikatory to PL-01 do PL-10; status to COMPLETE, LIMIT, ERROR albo CANCELLED. Brakująca próba jest klasyfikowana jako MISSING.

```json
[{"id":"PL-01","status":"COMPLETE","text":"56"}]
```

```sh
python3 scripts/score_qwen_polish_evaluation.py docs/architecture/qwen-polish-evaluation-fixtures.json results.json
```

Kod wyjścia 0 oznacza wszystkie dziesięć zgodnych wyników, 1 oznacza co najmniej jedną niezgodną, przerwaną lub brakującą próbę, a 2 oznacza nieprawidłowe wejście. Narzędzie odczytuje zwykłe lokalne pliki, ogranicza rozmiar każdego do 256 KiB i nie wypisuje treści odpowiedzi. Wynik nie jest dowodem pochodzenia odpowiedzi z modelu.

Raport zawiera fixtureFingerprintFormat oraz fixtureSha256. W formacie SORTED_CASES_ASCII_JSON_V1 przypadki są sortowane według id, klucze JSON leksykograficznie, bez dodatkowych odstępów, z kodowaniem znaków jako ASCII. Skrót SHA-256 obejmuje pełny zwalidowany korpus (polecenia i oczekiwane odpowiedzi), nie treść uzyskanych odpowiedzi. Porównuj wyniki tylko dla identycznego formatu i skrótu korpusu oraz odnotowanych warunków pomiaru. Skrót nie potwierdza pochodzenia korpusu ani wykonania modelu.

### Ograniczony odczyt metadanych skalarnych Qwen2

```sh
python3 -m scripts.inspect_qwen_gguf_metadata /ścieżka/do/modelu.gguf
python3 -m unittest discover -s tests -p test_inspect_qwen_gguf_metadata.py
```

Odrębne narzędzie odczytuje najwyżej 2 MiB i 4096 wpisów od początku pliku GGUF v2/v3 little-endian. Zatrzymuje się przed zawartością pierwszej tablicy, więc pola za tablicami mogą pozostać nieodczytane. Wynik PREFIX_OBSERVED zawiera przyczynę zatrzymania, liczbę odczytanych wpisów i bajtów oraz wyłącznie rozpoznaną architekturę Qwen2 (lub OTHER) i dostępne deklarowane wymiary z ograniczonej listy kluczy. ALL_ENTRIES oznacza odczyt wszystkich deklarowanych wpisów skalarnych, a nie walidację całego pliku. Kod 0 oznacza obserwację prefiksu, również częściową; kod 1 oznacza błąd.

Liczby te nie stanowią jeszcze estymatora pamięci RAM. Nie odczytuje się zawartości tablic tokenizatora ani tensorów. Nie zastępuje to weryfikacji rozmiaru, SHA-256, podpisanego katalogu i pomiarów natywnych na urządzeniu.

### Obliczeniowy rozmiar gęstej pamięci KV

Moduł `scripts/estimate_qwen_kv_payload.py` udostępnia funkcję `estimate_kv_payload(report, context_tokens, key_bytes=2, value_bytes=2)`. Przyjmuje raport inspektora metadanych i oblicza wyłącznie rozmiar nieupakowanego, gęstego ładunku kluczy i wartości, przy założeniu jednakowej geometrii każdej warstwy.

Bajty na token = liczba bloków × liczba głowic KV × (wymiar klucza × bajty elementu klucza + wymiar wartości × bajty elementu wartości). Rozmiar ładunku = bajty na token × długość kontekstu.

Dla niepełnego prefiksu wymagane są jawne wymiary kluczy i wartości oraz liczba głowic KV. Standardowe wartości domyślne GGUF stosuje się wyłącznie, gdy odczytano wszystkie deklarowane wpisy. Kod ogranicza kontekst do 4096 tokenów i deklarowanego maksimum modelu. Syntetyczny przypadek 24 bloków, 2 głowic KV, wymiaru klucza i wartości po 64 oraz elementów dwubajtowych daje 12288 bajtów na token, czyli 24 MiB dla 2048 tokenów.

Nie jest to rzeczywisty rozmiar alokacji llama.cpp ani całkowite wymaganie RAM: brak tu wag, wyrównania pamięci, buforów roboczych, narzutów wykonawczych oraz właściwości konkretnego formatu kwantyzacji cache. Wyniku nie wolno używać jako dowodu gotowości urządzenia ani uprawnienia do instalacji.

```sh
python3 -m unittest discover -s tests -p test_estimate_qwen_kv_payload.py
```
