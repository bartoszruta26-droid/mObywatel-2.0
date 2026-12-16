<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Kontakty pocztowe: odtworzenie grupy po wczytaniu

Projekt testu odbiorczego dla fikcyjnych danych. **Nie wykonano próby na Androidzie.** Nie podłączaj prawdziwej skrzynki ani kontaktów urządzenia. Źródło testowe powinno pozwalać opóźniać odpowiedź i rozróżniać profile A i B bez poświadczeń.

Dla A przygotuj grupę `Zespół testowy` i jeden kontakt poza grupą. Dla B przygotuj osobne rekordy, także z nazwą grupy `Zespół testowy`. W ten sposób ta sama etykieta nie ukryje błędnego przejęcia filtra z A.

| Czynność w oprawie testowej | Oczekiwanie dla rozważanej zmiany |
| --- | --- |
| Na profilu A otwórz Kontakty ze skrzynki, wybierz grupę, odtwórz aktywność. Wstrzymaj odpowiedź źródła. | Ekran kontaktów się odtwarza; trwa wczytywanie. Chwilowo pusta lista nie kasuje wyboru grupy. |
| Zakończ odczyt A z istniejącą grupą. | Wraca dokładna grupa A, a nie wszystkie kontakty. |
| Powtórz odtworzenie A, ale zwróć zakończony odczyt bez tej grupy. | Po zakończeniu odczytu filtr wraca do wszystkich grup; nie uznawaj samego stanu wczytywania za brak grupy. |
| Zamiast odtwarzać A, przełącz testowy profil na B. | Nie przenoś filtra A, nawet gdy B ma grupę o tej samej nazwie. |
| Wpisz fikcyjne zapytanie przed odtworzeniem lub przełączeniem. | Sprawdź oddzielnie, że surowe zapytanie nie jest trwale zapisywane ani przenoszone do innego profilu. |

W raporcie zanotuj fazę wczytywania, etykietę grupy, liczbę i fikcyjne identyfikatory widocznych pozycji. Porównanie samego licznika nie wystarcza.

Punkty odniesienia: [odtworzenie widoku skrzynki](../MAIL_INBOX_VIEW_STATE_ACCEPTANCE_PL.md), [wyszukiwanie i wybór grupy](mail-contact-text-versus-group-acceptance.md) i [stan grupy w kodzie](../../obywatel-android/app/src/main/java/pl/gov/obywatel/android/MailContactsScreen.kt).
