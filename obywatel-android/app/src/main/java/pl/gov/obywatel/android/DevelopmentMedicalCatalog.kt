// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Informational roadmap entries; no runtime operations. */
internal fun developmentMedicalSections(): List<DevelopmentMenuSection> = listOf(
    DevelopmentMenuSection("MASTER-05", "OpenMed — lokalne centrum medyczne", "P1", listOf(
        DevelopmentMenuEntry("MENU-05-01", "Analiza kliniczna — ekstrakcja i podgląd", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-02", "Pacjenci — kartoteki i zgody", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-03", "Skanowanie i OCR", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-04", "Farmakologia", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-05", "Fizjoterapia i masaż", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-06", "Biofeedback", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-07", "Medycyna integracyjna", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-08", "Wiedza medyczna", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-09", "Dokumentacja", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-10", "Nextcloud Tables — plan rejestrów", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-11", "Prywatność", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-12", "Modele AI", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-13", "Audyt upstream OpenMed i licencji (OM-001)", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-14", "Kontrakty (OM-002)", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-15", "Język polski (OM-019)", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-16", "Rejestr modeli (OM-022)", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-17", "Lokalny OpenMedKit i ONNX (OM-010/012)", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-18", "Tryb OFFLINE i dane syntetyczne (OM-020)", "MASTER-05"),
        DevelopmentMenuEntry("MENU-05-19", "Izolacja magazynu i ocena ryzyka (OM-024)", "MASTER-05")
    )),
    DevelopmentMenuSection("MASTER-06", "OpenMed — serwer i specjalizacje", "P2", listOf(
        DevelopmentMenuEntry("MENU-06-01", "Gateway i silnik (OM-003)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-02", "Uwierzytelnianie i izolacja (OM-004)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-03", "Wtyczka ChatGPT/Codex (OM-005)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-04", "Bezpieczne narzędzia MCP (OM-006)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-05", "Adapter Tables (OM-007)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-06", "Magazyn kliniczny i Files (OM-008)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-07", "Nextcloud ExApp (OM-009)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-08", "Klient REST (OM-011)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-09", "Biofeedback (OM-013)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-10", "Fizjoterapia i masaż (OM-014)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-11", "Medycyna integracyjna (OM-015)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-12", "Farmakologia i wiedza (OM-016)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-13", "Magic Moodle Course Maker (OM-017)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-14", "Book Parser X (OM-018)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-15", "Tryby Nextcloud, ChatGPT i Hybrid (OM-020)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-16", "FHIR, OMOP i klasyfikacje (OM-021)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-17", "ARM64/x86 (OM-023)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-18", "Prywatność i zgodność (OM-024)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-19", "Testy i walidacja (OM-025)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-20", "Wydanie techniczne (OM-026)", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-21", "Profilaktyka, pielęgnacja i higiena", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-22", "Rehabilitacja i dietetyka", "MASTER-06"),
        DevelopmentMenuEntry("MENU-06-23", "Wiedza o metodach konwencjonalnych, komplementarnych i tradycyjnych", "MASTER-06")
    ))
)
