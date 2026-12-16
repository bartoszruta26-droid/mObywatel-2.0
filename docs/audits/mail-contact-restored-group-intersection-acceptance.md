<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Kontakty pocztowe: odtworzona grupa i nowe zapytanie

Projekt testu odbiorczego z całkowicie fikcyjną książką. **Nie wykonano próby na Androidzie.** Bez prawdziwej skrzynki ani kontaktów urządzenia.

Utwórz trzy fikcyjne pozycje: A „Próba A” w grupie `Praca`, B „Próba B” w `Praca zdalna` i C „Próba C” bez grupy. W szczególności A i B nie należą do obu grup. Uruchom Kontakty z fikcyjnej skrzynki.

| Krok | Oczekiwanie dla rozważanego odtworzenia |
| --- | --- |
| Wybierz `Praca` i odtwórz ekran przy opóźnionym wczytywaniu. | Sam brak wierszy w trakcie wczytywania nie rozstrzyga, czy grupa istnieje. Nie zapisuj surowej treści zapytania. |
| Po gotowości listy sprawdź wynik z pustym polem wyszukiwania. | Wraca dokładna grupa `Praca`, widoczna wyłącznie A. Stare zapytanie nie wraca. |
| Wpisz nowe zapytanie `zdalna` i pozostaw filtr `Praca`. | Brak wyników: tekst pasuje do B, natomiast dokładna grupa wyklucza B. Brak wyniku tekstowego nie usuwa ustawienia grupy. |
| Wymaż zapytanie bez zmiany grupy. | Ponownie widoczna jest wyłącznie A. |
| Powtórz odtworzenie i zwróć gotową listę bez grupy `Praca`, lecz z `Praca zdalna`. | Nie przełączaj filtra automatycznie na podobną nazwę. Po potwierdzeniu faktycznego braku zapisz oczekiwany powrót do wszystkich grup. |

Zapisz w wyniku fazę źródła, nazwę aktywnej grupy i **fikcyjne identyfikatory** widocznych wierszy. Sprawdzenie samej liczby pozycji nie odróżnia A od B.

Punkty odniesienia: [próba odtworzenia po wczytaniu](mail-contact-restore-after-loading-acceptance.md) i [wyszukiwanie tekstowe obok filtra grupy](mail-contact-text-versus-group-acceptance.md).
