<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Katalog pracy w dwóch lokalnych narzędziach

| Narzędzie | Skąd czyta | Gdzie zapisuje |
| --- | --- | --- |
| [Organizator](../../organize_files.py) | Pierwszy argument. Bez niego: katalog, w którym wpisano polecenie. | Drugi argument. Bez niego: `organized` w katalogu, w którym wpisano polecenie, **nie** w zadanym katalogu wejściowym. Źródła pozostają na miejscu. |
| [Numeracja](../LOCAL_LINE_NUMBER_CLEANUP_PL.md) | Katalog z samym skryptem i podkatalogi. Polecenie `cd` nie zmienia zakresu. | Domyślnie tylko podgląd. Po `--write` przetwarza pliki w zasięgu skryptu i tworzy obok nich kopie `.bak`. |

**Bezpieczny układ próbny:** trzy osobne katalogi: wejście organizatora,
jego wynik oraz kopie do podglądu numeracji. Organizatorowi podaj obie
ścieżki jawnie. Jeśli później chcesz sprawdzić numerację jednego pliku
wynikowego, skopiuj ten plik **i skrypt numeracji** do trzeciego katalogu.
Nie uruchamiaj zapisu z poziomu skryptu w pełnym repozytorium tylko dlatego,
że katalog w terminalu wygląda na pusty.

Próba na fikcyjnym pliku `grupa__notatka.txt`: organizator kopiuje go jako
`grupa/notatka.txt`; podgląd numeracji nie zmienia pliku, nawet jeśli
pokazuje `Would clean (preview only)`.
