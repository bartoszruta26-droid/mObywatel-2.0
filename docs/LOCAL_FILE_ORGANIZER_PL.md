<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Lokalny organizator plików: uruchomienie i wznowienie

[Organizator](../organize_files.py) kopiuje lokalne pliki. Na przykład nazwa
`notatki__przyklad.txt` tworzy ścieżkę `notatki/przyklad.txt` w katalogu
wynikowym. Oryginały pozostają w źródle. Użyj osobnego, pustego katalogu
wynikowego, najlepiej poza katalogiem źródłowym.

Z katalogu repozytorium (przykład dla powłoki POSIX i fikcyjnego pliku):

```sh
demo="$(mktemp -d)"
mkdir "$demo/wejscie"
printf 'dane testowe\n' > "$demo/wejscie/notatki__przyklad.txt"
python3 organize_files.py "$demo/wejscie" "$demo/wynik"
cmp "$demo/wejscie/notatki__przyklad.txt" "$demo/wynik/notatki/przyklad.txt"
```

Powtórne uruchomienie z tym samym katalogiem wynikowym zgłosi kolizję
i zwróci kod 1, nie nadpisując istniejącego pliku. Błąd zatrzymuje przebieg,
ale nie cofa kopii utworzonych wcześniej w tej samej próbie. Jeżeli źródło
jest nadal dostępne, najprościej ponowić próbę do nowego pustego katalogu.
Zachowaj poprzedni wynik do czasu porównania plików.

Przed kopiowaniem organizator sprawdza argumenty i katalog źródłowy:

| Komunikat | Kod wyjścia | Co zrobić |
|---|---:|---|
| `Usage: organize_files.py [source_dir] [output_dir]` | 2 | Podaj najwyżej dwie ścieżki: źródło i katalog wynikowy. Ścieżki ze spacjami ujmij w cudzysłów. |
| `Source and output directories must be different.` | 1 | Wskaż inny katalog wynikowy. Dopisek `/.` nie tworzy osobnego katalogu. |
| `Source directory does not exist:` | 1 | Sprawdź, czy podana ścieżka istnieje i czy nie ma w niej literówki. |
| `Source path is not a directory:` | 1 | Wskaż katalog zawierający pliki, nie pojedynczy plik. |

W tych przypadkach organizator nie utworzy katalogu wynikowego i niczego nie skopiuje. To inna
sytuacja niż kolizja wykryta już w trakcie kopiowania.

Kontrole CLI na plikach syntetycznych są w
[testach organizatora](../tests/test_organize_files.py).
