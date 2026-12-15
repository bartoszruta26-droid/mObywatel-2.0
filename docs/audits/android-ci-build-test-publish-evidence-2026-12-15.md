<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Android CI: rozróżnienie kompilacji, testów i publikacji

Stan z 15 grudnia 2026. Ta notatka porządkuje dowody. Nie zmienia reguł CI, nie zleca kompilacji i nie upoważnia do publikacji.

| Stan | Dowód | Wniosek |
| --- | --- | --- |
| Kompilacja `4009175` | [Android prototype build](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49527667298) | Kompilacja się powiodła. |
| Testy `4009175` | [Testy emulatora](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49527667366/job/152486300564) i [test API 26](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49527667366/job/152486300565) | Obie kontrole przeszły; nie dowodzą odbioru na fizycznym telefonie. |
| Publikacja `4009175` | [Odmowa publikacji](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49527667366/job/152492785073) | Bramkę uruchomiono po zmianie głowy `main`; wynik starego SHA nie został opublikowany w tym przebiegu. |
| Nowszy `0e2b3fc` | [Kontrola zgodności](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49529194624) | Commit zmienił tylko dokumentację; dla tego dokładnego SHA nie ma nowego przebiegu Androida. |

## Jak odnotowywać podobny przebieg

1. Zapisz pełny SHA dla kompilacji i testów oraz stan osobnego kroku publikacji. Nie utożsamiaj niepowodzenia kroku publikacji z niepowodzeniem testów.
2. Przy kolejnej głowie sprawdź, czy zmienił się kod lub wejścia kompilacji, oraz czy dla **tego SHA** istnieje właściwy przebieg. Nie przenoś automatycznie wyniku na nowszy commit.
3. Jeżeli nie ma aktualnego dowodu publikacji, pozostaw wydanie jako niepotwierdzone. Nie wyłączaj kontroli aktualności źródła, nie ponawiaj publikacji poprzedniego SHA i nie udostępniaj artefaktu na podstawie tej notatki.

Szczegóły kierunku prac: [plan kompilacji i CI](../plans/2026-12-15-five-tracks/05-ci.md).
