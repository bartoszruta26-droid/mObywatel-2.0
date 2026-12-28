<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
     SPDX-License-Identifier: AGPL-3.0-or-later -->

# Linki godzinowe dla Nextcloud 32

Administrator kopiuje katalog guestlinks do custom_apps/guestlinks na serwerze Nextcloud 32 i z katalogu Nextcloud uruchamia `sudo -u www-data php occ app:enable guestlinks`. Dostosuj użytkownika do instalacji. Włącz files_sharing i HTTPS. Zacznij na serwerze testowym. Moduł nie zmienia zwykłych linków. Do pracy z plikami przez WebDAV instalacja jest zbędna.

W Androidzie wybierz Pliki, plik lub „Udostępnij folder”, czas i opcjonalne hasło. Utworzenie generuje nowy publiczny udział tylko do odczytu. Link do folderu obejmuje też przyszłe pliki. Przekaż hasło osobno. Na ekranie dostępny jest ostatni link, wszystkie można cofnąć w Nextcloud. W razie zerwania połączenia sprawdź udziały przed ponowieniem. Kopie pobrane przez gości pozostają u nich.

POST /ocs/v2.php/apps/guestlinks/api/v1/links?format=json wymaga sesji użytkownika lub hasła aplikacji i nagłówka OCS-APIRequest: true. JSON zawiera path względem katalogu użytkownika, seconds (1800, 7200 lub 86400) i opcjonalne password. Serwer skraca termin po walidacji, sprawdza zapis i zwraca id, url oraz expiresAt w sekundach Unix. Nie edytuj daty w panelu WWW, gdyż zmieni to termin.

## Test odbiorczy

1. Wyślij próbny plik z Androida do podfolderu ze spacjami. Ponów i sprawdź, czy oryginał pozostał. Otwórz i pobierz kopię.
2. Utwórz link na 2 godziny. Sprawdź anonimowo stronę i /download, zamknij Androida i sprawdź odmowę po expiresAt. Powtórz dla folderu i sprawdź brak uprawnień zapisu.
3. Sprawdź hasło i natychmiastowe cofnięcie. Wyłącz guestlinks i potwierdź brak nowego udziału przy próbie utworzenia. Sprawdź również wymuszenie hasła i wyłączone linki publiczne.
