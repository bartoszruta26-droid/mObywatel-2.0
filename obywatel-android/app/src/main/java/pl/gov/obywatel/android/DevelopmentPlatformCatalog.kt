// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Informational roadmap entries; no runtime operations. */
internal fun developmentPlatformSections(): List<DevelopmentMenuSection> = listOf(
    DevelopmentMenuSection("MASTER-10", "Integracje systemowe Androida", "P3", listOf(
        DevelopmentMenuEntry("MENU-10-01", "AND-01 — udostępnianie dokumentów", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-02", "AND-02 — odbieranie plików", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-03", "AND-03 — DocumentsProvider", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-04", "AND-04 — druk", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-05", "AND-05 — podpis i weryfikacja PDF", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-06", "AND-06 — SAF, OCR, aparat", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-07", "AND-07 — kontakty", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-08", "AND-08 — kalendarz", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-09", "AND-09 — skróty", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-10", "AND-10 — widżety", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-11", "AND-11 — szybkie ustawienia", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-12", "AND-12 — biometria i Keystore", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-13", "AND-13 — WorkManager i powiadomienia", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-14", "AND-14 — Autofill i Credential Manager", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-15", "AND-15 — BLE, NFC i Quick Share", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-16", "AND-16 — odnośniki", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-17", "AND-17 — ASR/TTS", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-18", "AND-18 — integracje własnych usług", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-19", "AND-19 — aplikacje zewnętrzne", "MASTER-10"),
        DevelopmentMenuEntry("MENU-10-20", "AND-20 — kontrolowana wymiana danych", "MASTER-10")
    )),
    DevelopmentMenuSection("MASTER-11", "Optymalizacja i wydanie", "P0 stale", listOf(
        DevelopmentMenuEntry("MENU-11-01", "Audyt architektury i duplikatów", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-02", "Rozmiar APK i zależności", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-03", "Czas uruchomienia", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-04", "RAM, CPU, GPU i bateria", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-05", "Operacje sieciowe i synchronizacja", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-06", "Testy jednostkowe", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-07", "Testy integracyjne", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-08", "Testy interfejsu", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-09", "Telefon, tablet i wersje Androida", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-10", "Licencje i SBOM", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-11", "Prywatność i bezpieczeństwo", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-12", "Migracja oraz rollback", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-13", "Scalenie zatwierdzonych PR", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-14", "Kompilacja main", "MASTER-11"),
        DevelopmentMenuEntry("MENU-11-15", "Podpis i publikacja APK bez ZIP", "MASTER-11")
    ))
)
