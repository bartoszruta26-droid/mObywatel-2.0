<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Próba odtworzenia pliku z kopii zapasowej

Ta próba dotyczy samodzielnego [narzędzia numeracji](../LOCAL_LINE_NUMBER_CLEANUP_PL.md), nie aplikacji Android. Uruchom ją w powłoce POSIX z katalogu repozytorium. Katalog z plikiem kontrolnym jest obok katalogu roboczego, żeby skrypt nie skanował obu kopii.

```sh
set -eu
root="$(mktemp -d)"
mkdir "$root/roboczy" "$root/kontrola"
cp clean_line_numbers.py "$root/roboczy/"
printf '1  alfa\n2  beta\n3  gamma\n4  delta\n5  epsilon\n' > "$root/kontrola/przed.txt"
cp "$root/kontrola/przed.txt" "$root/roboczy/przyklad.txt"
python3 "$root/roboczy/clean_line_numbers.py"
test ! -e "$root/roboczy/przyklad.txt.bak"
python3 "$root/roboczy/clean_line_numbers.py" --write
cp "$root/roboczy/przyklad.txt.bak" "$root/kontrola/odtworzony.txt"
cmp "$root/kontrola/przed.txt" "$root/kontrola/odtworzony.txt"
printf 'alfa\nbeta\ngamma\ndelta\nepsilon\n' > "$root/kontrola/oczekiwany.txt"
cmp "$root/kontrola/oczekiwany.txt" "$root/roboczy/przyklad.txt"
```

Oba polecenia `cmp` powinny zakończyć się bez komunikatu, z kodem 0: pierwsze potwierdza, że odtworzony plik jest identyczny z niezależną kopią sprzed czyszczenia, drugie sprawdza wynik usunięcia numeracji. Plik po czyszczeniu pozostaje pod swoją nazwą; odtworzenie trafia do osobnego pliku.

Nie podstawiaj kopii `.bak` automatycznie za oryginał po błędzie zapisu. Najpierw sprawdź, czy kopia jest kompletna, porównując ją z niezależną kopią wejściową, jeśli ją masz.
