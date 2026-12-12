<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: co sprawdzić, gdy oba tematy zostają otwarte

Na [samodzielnej makiecie](fixtures/neutral-help-accordion.html) otwórz
temat A, po czym otwórz B, nie przeładowując strony. Oczekiwane zachowanie
grupy to zamknięcie A i pozostawienie otwartego B. Jeśli oba pozostaną
otwarte, sprawdź osobno:

1. Wróć klawiszem **Shift+Tab** do kontrolki A. Zwiń A klawiszem **Enter**
   lub **Spacja**. Temat B nie powinien się wtedy zamknąć.
2. Sprawdź, czy nadal można przejść klawiszem **Tab** do odsyłacza
   **Wróć na początek strony** i użyć go bez zwijania B.
3. Zapisz wersję przeglądarki i wyniki osobno: automatyczne zamykanie
   grupy, ręczne zamykanie i nawigacja odsyłaczem. Jeżeli ręczna obsługa
   działa, jej nie oznaczaj jako nieudanej tylko z powodu wyniku grupy.

Makieta korzysta z dwóch natywnych kontrolek `details` o tej samej nazwie,
bez skryptu. Nie sprawdzono tu zachowania konkretnej przeglądarki.
