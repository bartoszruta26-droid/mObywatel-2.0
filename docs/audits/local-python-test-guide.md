<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Izolowane testy lokalnych narzędzi i Pomocy DEMO

Uruchamiaj poniższe polecenia z katalogu głównego repozytorium. Użyj Pythona 3.12, tej samej wersji co w [kontroli GitHub Actions](../../.github/workflows/python-regression.yml). Zacznij od `python3 --version`; jeśli `python3` wskazuje inną wersję, uruchom poniższe polecenia interpreterem 3.12. Nie potrzebujesz Android SDK, konta ani danych użytkownika. Nie uruchamiaj samych narzędzi z opcją zapisu na katalogu repozytorium; testy tworzą własne próbki w katalogach tymczasowych.

```sh
python3 -m unittest discover -s tests -p 'test_organiz*.py' -q
python3 -m unittest discover -s tests -p 'test_clean_line_numbers*.py' -q
python3 -m unittest discover -s tests -p 'test_neutral_help_*.py' -q
```

| Polecenie | Co sprawdza |
|---|---|
| `test_organiz*.py` | Kopiowanie i raporty błędów w [organizatorze plików](../LOCAL_FILE_ORGANIZER_PL.md). Wzorzec obejmuje nazwy zaczynające się od `test_organize` i `test_organizer`. |
| `test_clean_line_numbers*.py` | Podgląd, zachowanie oryginałów i zapis kopii w [narzędziu numeracji](../LOCAL_LINE_NUMBER_CLEANUP_PL.md). |
| `test_neutral_help_*.py` | Statyczną strukturę i reguły CSS w [samodzielnej Pomocy DEMO](fixtures/neutral-help-accordion.html). |

Po każdym poleceniu sprawdź zarówno `Ran … tests`, jak i `OK`. Jeśli wynik zawiera `skipped=…`, zapisz tę liczbę oddzielnie: pominięty test nie potwierdza zachowania. Użyj `-v` zamiast `-q`, aby zobaczyć, które testy pominięto i dlaczego. Jeśli liczba testów wynosi zero, najpierw sprawdź katalog i wzorzec nazwy. W raporcie podaj sprawdzony commit, uruchomione grupy, liczbę testów i stan CI osobno. Testy DEMO nie potwierdzają renderowania w przeglądarce, nawigacji z czytnikiem ekranu ani zachowania aplikacji Android.
