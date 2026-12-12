<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Lokalny organizator: plik blokujący utworzenie katalogu

W [organizatorze](../../organize_files.py) nazwa `grupa__podgrupa__przyklad.txt`
oznacza docelowe `grupa/podgrupa/przyklad.txt`. Samo istnienie katalogu
`grupa` nie jest błędem. Błąd występuje, gdy pod tą nazwą jest zwykły plik.

| Komunikat | Co sprawdzić przed ponowieniem |
| --- | --- |
| `Output path is not a directory:` | Ścieżka podana jako cały katalog wynikowy wskazuje plik. Wybierz inny katalog, nie nadpisuj pliku. |
| `A file blocks creation of the destination directory:` | Sprawdź również katalogi nadrzędne wskazanej ścieżki. Np. przy ścieżce `wynik/grupa/podgrupa` blokujący plik może znajdować się już w `wynik/grupa`. |
| `Refusing to overwrite existing file:` | Zajęta jest końcowa ścieżka kopii. Zachowaj oba pliki i użyj nowego katalogu wynikowego, jeśli kolizja pochodzi ze starego wyniku. |

Jeżeli źródło zawiera jednocześnie pliki `grupa` i
`grupa__podgrupa__przyklad.txt`, ich docelowe ścieżki są niezgodne
także w pustym katalogu wynikowym. Na kopiach wejścia rozdziel je
na dwa przebiegi albo zmień kolidującą nazwę. Nie przenoś ani nie
kasuj oryginałów, żeby wymusić powtórkę. Błąd nie cofa wcześniejszych kopii.

Komunikaty i zachowanie porównano z kodem i istniejącymi testami
syntetycznymi. Nie uruchamiano narzędzia na rzeczywistych plikach.
