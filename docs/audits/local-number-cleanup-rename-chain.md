<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Co z nazwą z dwiema końcówkami .html?

[Samodzielne narzędzie do czyszczenia numeracji](../LOCAL_LINE_NUMBER_CLEANUP_PL.md) planuje zmianę nazw na podstawie stanu katalogu przed przemianowaniem. Ścieżka zajęta na początku nie staje się celem innej zmiany w tym samym przebiegu, nawet jeśli pierwsza zmiana ją zwolni.

Przykład na dwóch fikcyjnych plikach bez numeracji, w osobnej kopii roboczej:

```sh
set -eu
demo=$(mktemp -d)
cp clean_line_numbers.py "$demo/"
printf 'Pierwsza fikcyjna treść.\n' > "$demo/notatka.txt.html"
printf 'Druga fikcyjna treść.\n' > "$demo/notatka.txt.html.html"
python3 "$demo/clean_line_numbers.py" --rename
python3 "$demo/clean_line_numbers.py" --rename --write
python3 "$demo/clean_line_numbers.py" --rename
```

- Pierwszy podgląd pokazuje wyłącznie `notatka.txt.html -> notatka.txt`.
- Po zapisie `notatka.txt` zawiera pierwszą treść. Druga nadal ma nazwę `notatka.txt.html.html`. Dopiero następny podgląd pokaże, że druga może otrzymać nazwę `notatka.txt.html`.
- Zatrzymaj się na drugim podglądzie, jeżeli oczekiwany był tylko pierwszy krok. Nie wykonuj polecenia w pętli. Skrypt nie przeniesie kolejnego pliku na zajętą ścieżkę `notatka.txt`.
- W tym przykładzie nie powstaje `.bak`, bo tekst nie ma numeracji. W trybie zapisu kopia `.bak` chroni zmienianą treść, nie samą dawną nazwę. Przy rzeczywistych plikach zachowaj osobną kopię źródłową.

Przykład sprawdzono lokalnie na fikcyjnych plikach: oba teksty pozostały identyczne bajtowo we wskazanych miejscach. Nie sprawdzano plików użytkownika.
