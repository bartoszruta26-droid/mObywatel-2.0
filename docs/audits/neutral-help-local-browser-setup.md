<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: przygotowanie próby w przeglądarce

Otwórz kopię lokalną [pliku HTML](fixtures/neutral-help-accordion.html)
z konkretnego commitu. Użyj polecenia otwarcia pliku w przeglądarce;
nie sprawdzaj interakcji w widoku kodu na GitHubie ani w edytorze tekstu.

1. W świeżej karcie bez fragmentu adresu sprawdź, czy przeglądarka pokazuje
   nagłówek **DEMO: neutralna pomoc**, a nie znaczniki HTML. Adres lokalnego
   pliku będzie zaczynać się od `file:`. Do otwarcia makiety nie potrzeba
   serwera, konta ani aplikacji Android.
2. Przed oceną nawigacji potwierdź, że oba tematy są widoczne i zwinięte.
   Przejdź do jednego tematu klawiszem **Tab** i otwórz go klawiszem
   **Enter** albo **Spacja**. Jeśli widzisz kod zamiast strony albo plik
   w ogóle się nie otwiera, zapisz to jako problem z uruchomieniem próby,
   nie jako błąd klawiatury.
3. Zapisz sprawdzony commit, system, wersję przeglądarki i wynik.
   Następnie możesz wykonać [próbę odsyłaczy](neutral-help-direct-link-acceptance.md)
   albo [próbę zgodności grupy tematów](neutral-help-disclosure-compatibility.md).

## Gdy Tab nie trafia do treści makiety

Rozróżnij fokus paska adresu lub przycisków przeglądarki od fokusu
w dokumencie. Jeśli pierwszy Tab porusza się w obrębie przeglądarki,
zapisz to jako stan początkowy, nie jako pominięty element makiety.

Aby rozpocząć próbę od treści strony, kliknij zwykły akapit obok
nagłówka, z dala od odsyłaczy i tytułów tematów, i wróć do klawiatury.
Zapisz w raporcie tę metodę wejścia. Klawiszem Tab sprawdź, czy obrys
jest w dokumencie. Jeśli zacząłeś od pośredniego miejsca na stronie,
nie używaj tego przebiegu jako dowodu kolejności od początku strony.

Jeżeli widać obrys w dokumencie, ale Tab nadal omija konkretny odsyłacz
lub tytuł tematu, zapisz kolejno: ostatni element z fokusem, pominięty
element, następny element i ustawienia nawigacji klawiaturą w przeglądarce,
jeśli są widoczne. Nie zmieniaj tych ustawień w trakcie tej samej próby.
Bez widocznego fokusu lub potwierdzenia jego położenia wpisz „fokus
nieustalony”. Zobacz [różnicę między celem a fokusem](neutral-help-target-versus-focus-acceptance.md).

[Test offline](../../tests/test_neutral_help_offline.py) sprawdza kod
HTML i brak zależności od zasobów zewnętrznych. Nie zastępuje otwarcia
makiety w przeglądarce ani próby klawiatury.
