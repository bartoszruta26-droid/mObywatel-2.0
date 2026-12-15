<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Poczta: wyjście z lokalnego szkicu po błędzie zapisu

Próba dla emulatora lub testowej oprawy ekranu tworzenia wiadomości. Użyj neutralnej treści „Szkic próbny”, bez kontaktów, załączników i adresata. Wyłącz automatyczny zapis, aby odróżnić go od przycisku **Zapisz i wyjdź**. Nie loguj się do prawdziwej skrzynki ani nie naciskaj **Wyślij**.

1. Zmień treść szkicu i wybierz **Wstecz**. Sprawdź, czy zamiast zamknięcia ekranu otwiera się okno **Niezapisane zmiany**.
2. W oprawie testowej ustaw, by lokalny zapis najpierw pozostawał w toku, a potem zwrócił odmowę. Kliknij **Zapisz i wyjdź**. W trakcie oczekiwania ma być widoczne **Zapisywanie szkicu…**; ponowne użycie **Wstecz** nie powinno zamknąć edytora. Nie wywołuj usterki na kopii użytkownika.
3. Po odmowie sprawdź komunikat **Nie zapisano szkicu** oraz to, czy okno nadal jest otwarte. Wybierz **Kontynuuj edycję** i sprawdź, czy wpisany tekst pozostał. Nie traktuj go jako zapisanego tylko dlatego, że nadal go widać.
4. Osobno pozwól oprawie zaakceptować nową próbę. Wybierz ponownie **Wstecz → Zapisz i wyjdź**. Zapisz, czy ekran opuścił edytor dopiero po potwierdzeniu. Otwórz lokalny szkic i porównaj jego treść. Jeśli oprawa tylko zwraca sukces bez prawdziwego lokalnego zapisu, wynik odczytu oznacz jako **niewykonany**.

Odmowę, ręczne ponowienie i ponowny odczyt raportuj osobno. [Kod ekranu](../obywatel-android/app/src/main/java/pl/gov/obywatel/android/MailComposeScreen.kt) i [reguła wyjścia](../obywatel-android/app/src/main/java/pl/gov/obywatel/android/MailDraftExitPolicy.kt) potwierdzają oczekiwane decyzje, nie zaś wynik próby na Androidzie.
