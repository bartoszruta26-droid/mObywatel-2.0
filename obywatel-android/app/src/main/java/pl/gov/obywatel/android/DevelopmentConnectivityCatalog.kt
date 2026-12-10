// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Informational roadmap entries; no runtime operations. */
internal fun developmentConnectivitySections(): List<DevelopmentMenuSection> = listOf(
    DevelopmentMenuSection("MASTER-09", "Nextcloud, poczta, kontakty i kopie", "P2 (awaria poczty P0)", listOf(
        DevelopmentMenuEntry("MENU-09-01", "IMAP — połączenie z o2 i diagnostyka", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-02", "POP3 i SMTP", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-03", "TLS i STARTTLS", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-04", "Profile dostawców i autodetekcja", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-05", "OAuth2 i wiele kont", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-06", "Analiza bibliotek pocztowych", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-07", "Foldery i nagłówki IMAP", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-08", "Treść, HTML i MIME", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-09", "Załączniki", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-10", "Wysyłanie, odpowiedzi i przekazywanie", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-11", "DW i UDW", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-12", "Szkice, przenoszenie i flagi", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-13", "Potwierdzenia odbioru", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-14", "Spam i kosz", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-15", "Wyszukiwanie lokalne i serwerowe", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-16", "Historia i synchronizacja przyrostowa", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-17", "IMAP IDLE i praca w tle", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-18", "Powiadomienia i monitor korespondencji", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-19", "Szyfrowany magazyn i offline", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-20", "Odzyskanie połączenia i duże skrzynki", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-21", "Nextcloud — konfiguracja i test", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-22", "Files — przeglądanie, pobieranie i wysyłanie", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-23", "Katalogi, synchronizacja i konflikty", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-24", "Tables — tabele, rekordy i filtry", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-25", "CalDAV — wydarzenia, zadania i przypomnienia", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-26", "Notes, Passwords i Deck", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-27", "ETag i przyrostowa synchronizacja", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-28", "CardDAV dwukierunkowy", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-29", "Kontakty Android i Nextcloud", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-30", "vCard 2.1 / 3.0 / 4.0", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-31", "Podpowiadanie odbiorców", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-32", "Zapisywanie kontaktu z wiadomości", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-33", "Duplikaty, grupy i QR", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-34", "Historia korespondencji", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-35", "Integracja poczty i AI", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-36", "Szyfrowane kopie lokalne i Nextcloud", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-37", "Generacje i integralność kopii", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-38", "Odtworzenie po reinstalacji", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-39", "PIN, biometria i Keystore", "MASTER-09"),
        DevelopmentMenuEntry("MENU-09-40", "Oddzielna polityka danych klinicznych", "MASTER-09")
    ))
)
