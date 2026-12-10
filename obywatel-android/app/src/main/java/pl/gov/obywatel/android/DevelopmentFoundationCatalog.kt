// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Informational roadmap entries; no runtime operations. */
internal fun developmentFoundationSections(): List<DevelopmentMenuSection> = listOf(
    DevelopmentMenuSection("MASTER-00", "Stabilizacja i bieżące naprawy", "P0", listOf(
        DevelopmentMenuEntry("MENU-00-01", "PR #409 i #410 — testy oraz scalanie", "MASTER-00"),
        DevelopmentMenuEntry("MENU-00-02", "Odzyskanie zaległych prac i audyt PR", "MASTER-00"),
        DevelopmentMenuEntry("MENU-00-03", "Naprawa nieaktywnych przycisków", "MASTER-00"),
        DevelopmentMenuEntry("MENU-00-04", "Spójność katalogu dokumentów", "MASTER-00"),
        DevelopmentMenuEntry("MENU-00-05", "Aktualizacja bez utraty danych", "MASTER-00"),
        DevelopmentMenuEntry("MENU-00-06", "Podpis APK i zgodność certyfikatu", "MASTER-00"),
        DevelopmentMenuEntry("MENU-00-07", "Pamięć kompilacji i CI", "MASTER-00"),
        DevelopmentMenuEntry("MENU-00-08", "Test odtworzenia danych", "MASTER-00")
    ))
)
