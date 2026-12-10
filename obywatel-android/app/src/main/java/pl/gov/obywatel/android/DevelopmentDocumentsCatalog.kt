// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Informational roadmap entries; no runtime operations. */
internal fun developmentDocumentsSections(): List<DevelopmentMenuSection> = listOf(
    DevelopmentMenuSection("MASTER-07", "Dokumenty, finanse, podpisy i QR", "P2", listOf(
        DevelopmentMenuEntry("MENU-07-01", "Katalog JSON — grupy, dokumenty i pola", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-02", "Aktualizacje katalogu i migracje", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-03", "Widoczność dokumentów", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-04", "Dodawanie i wyszukiwanie", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-05", "Edytor pól, awers/rewers", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-06", "OCR i skanowanie", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-07", "Import PDF, DOCX, ODT i tekstu", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-08", "Import zdjęć", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-09", "Rozpoznawanie układu i tabel", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-10", "Edycja i eksport PDF/DOCX", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-11", "Druk i załączniki", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-12", "PAdES i weryfikacja podpisów", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-13", "Pochodzenie dokumentów i informacje prawne", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-14", "Dokumenty medyczne, rodzinne i kościelne", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-15", "Dokumenty akademickie, zawodowe i organizacyjne", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-16", "Dokumenty międzynarodowe i archiwum", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-17", "Przypomnienia o terminach", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-18", "Rachunki i rejestr wystawionych PDF", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-19", "Wysyłka rachunków", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-20", "Wyciągi bankowe i transakcje", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-21", "Przychody, wydatki i kategorie", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-22", "Kursy NBP i przelicznik", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-23", "Kruszce, notowania i wykresy", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-24", "Analizy i prognozy z niepewnością", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-25", "Eksport finansów i Tables", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-26", "Generator QR i grafika", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-27", "Transfer tekstu, kompresja i ramki", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-28", "Wielokanałowe QR 1×2 / 2×2", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-29", "FEC i integralność", "MASTER-07"),
        DevelopmentMenuEntry("MENU-07-30", "Test kamer i przepustowości", "MASTER-07")
    )),
    DevelopmentMenuSection("MASTER-08", "Gesty, animacje i czujniki", "P2", listOf(
        DevelopmentMenuEntry("MENU-08-01", "Ręczny start i stop neutralnej animacji", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-02", "Diagnostyka ograniczenia ruchu", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-03", "Żyroskop i akcelerometr", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-04", "Kalibracja i filtrowanie", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-05", "Tryb bez czujnika", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-06", "Cykl życia animacji", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-07", "Stosy kart i przeciąganie", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-08", "Rozdzielanie przez przytrzymanie", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-09", "Przenoszenie między grupami", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-10", "Granice gestów", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-11", "Neutralna grafika i typografia", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-12", "Pomiary CPU i GPU", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-13", "Test długotrwałej animacji", "MASTER-08"),
        DevelopmentMenuEntry("MENU-08-14", "Odbiór 24 zadań ruchu i 25 VIS", "MASTER-08")
    ))
)
