<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Usuwanie numerów wierszy: najpierw podgląd

**Jak odczytać wynik:** kod wyjścia `0` oznacza brak zgłoszonych błędów, a nie to, że program coś zmienił. W podglądzie `candidates` zlicza pliki zakwalifikowane do czyszczenia; po `--write` zlicza pliki, których treść faktycznie oczyszczono. `candidates=0, errors=0` znaczy, że podgląd nie wskazał plików do czyszczenia lub niczego nie oczyszczono, zależnie od trybu. Licznik `scanned` dotyczy tylko plików przekazanych do analizy treści, nie wszystkich wpisów w katalogu.

[`clean_line_numbers.py`](../clean_line_numbers.py) domyślnie pokazuje, które pliki może zmienić. **Skanuje katalog, w którym leży sam skrypt**, i jego podkatalogi. Zmiana katalogu poleceniem `cd` nie ogranicza skanowania, jeśli uruchamiasz skrypt po ścieżce z innego miejsca. Do sprawdzenia pojedynczego pliku skopiuj skrypt i kopię pliku do osobnego, pustego katalogu.

Przykład na tekstowym pliku fikcyjnym (uruchom z katalogu repozytorium):

```sh
demo="$(mktemp -d)"
cp clean_line_numbers.py "$demo/"
printf '1  alfa\n2  beta\n3  gamma\n4  delta\n5  epsilon\n' > "$demo/przyklad.txt"
python3 "$demo/clean_line_numbers.py"
```

`Would clean (preview only)` to podgląd, nie zapis. Jeśli wynik podglądu jest zgodny z oczekiwaniem, uruchom `python3 "$demo/clean_line_numbers.py" --write`. Kopia `przyklad.txt.bak` zawiera tekst sprzed czyszczenia. Jeżeli taki plik `.bak` już istnieje, skrypt nie zapisze zmian w odpowiadającym mu pliku; zachowaj kopię i ponów próbę na nowej kopii roboczej. Pomiń `--rename`, jeśli nie chcesz zmieniać nazw plików HTML.

**Przerwany zapis kopii.** Po błędzie zapisu `.bak` może istnieć, choć zawiera tylko część danych. Samo istnienie kopii nie oznacza, że nadaje się ona do odtworzenia pliku. Nie zastępuj nią pliku źródłowego. Jeśli masz niezależną kopię sprzed czyszczenia, porównaj z nią `.bak` bajt po bajcie (np. `cmp -- przyklad.txt.bak niezalezna-kopia.txt`). Do ponownej próby użyj nowej kopii roboczej w osobnym katalogu.

Skrypt rozpoznaje pełną sekwencję od 1, z co najmniej pięcioma wierszami. Nie usuwa dowolnych cyfr z tekstu.
