<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Odbiór listy poczty: odtworzenie widoku a treść filtra

Użyj testowego profilu z fikcyjną lokalną skrzynką. Nie podłączaj
zewnętrznego konta i nie wysyłaj wiadomości. Wystarczą trzy fikcyjne
nagłówki: różne daty, co najmniej jeden przeczytany i jeden nieprzeczytany.

| Próba | Oczekiwanie |
| --- | --- |
| Wybierz starsze wiadomości na początku i filtr nieprzeczytanych. Odtwórz aktywność. | Filtr i kolejność pozostają takie jak przed odtworzeniem. |
| Przed odtworzeniem wpisz nieosobisty tekst, np. `DEMO-NIE-ZAPISUJ`, w polu wyszukiwania. | Tekst wpisany w polu nie jest odtwarzany razem z ustawieniami widoku. Oceń samą zawartość pola, nie jedynie liczbę wyników. |
| W testowej oprawie wyzeruj preferencje widoku i odtwórz aktywność jeszcze raz. | Domyślnie widoczne są wszystkie wiadomości, od najnowszych. |

Rozróżnij odtworzenie aktywności od restartu całego procesu i od
ponownego pobrania wiadomości. Zapisz osobno filtr, kolejność i stan pola.
Nie umieszczaj tematów, adresów ani treści wiadomości w raporcie.

[Punkt odniesienia: istniejący test Compose odtwarzania preferencji](../obywatel-android/app/src/androidTest/java/pl/gov/obywatel/android/MailInboxViewPreferencesTest.kt).
Ta karta nie jest dowodem zaliczenia na emulatorze lub urządzeniu.
