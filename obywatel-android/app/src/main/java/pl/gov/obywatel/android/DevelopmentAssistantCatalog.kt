// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Informational roadmap entries; no runtime operations. */
internal fun developmentAssistantSections(): List<DevelopmentMenuSection> = listOf(
    DevelopmentMenuSection("MASTER-01", "AI — modele i silniki", "P1", listOf(
        DevelopmentMenuEntry("MENU-01-01", "Lokalny LLM i llama.cpp", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-02", "Qwen — lekkie modele", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-03", "ONNX Runtime", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-04", "Katalog modeli i wyszukiwanie", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-05", "Pobieranie i wznawianie", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-06", "Instalacja i aktywacja", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-07", "Aktualizacja i rollback", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-08", "Usuwanie modeli", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-09", "Weryfikacja integralności", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-10", "Profil RAM i zgodności urządzenia", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-11", "CPU, GPU i NPU", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-12", "Strumieniowanie i anulowanie", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-13", "Kontekst i pamięć", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-14", "Tryby lokalny, zdalny i hybrydowy", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-15", "Benchmark ARM64 i zużycie energii", "MASTER-01"),
        DevelopmentMenuEntry("MENU-01-16", "Wspólny rejestr modeli", "MASTER-01")
    )),
    DevelopmentMenuSection("MASTER-02", "Mowa, lektor, ASR i TTS", "P1", listOf(
        DevelopmentMenuEntry("MENU-02-01", "ASR offline i online", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-02", "Dyktowanie dokumentów i poczty", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-03", "VAD i wyniki częściowe", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-04", "Polska terminologia medyczna i prawna", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-05", "Piper TTS", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-06", "Polskie głosy", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-07", "Normalizacja tekstu i prozodia", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-08", "Liczebniki i skróty", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-09", "Tempo, wysokość i barwa głosu", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-10", "Czytanie książek i dokumentów", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-11", "Odczyt korespondencji", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-12", "Eksport WAV", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-13", "Wstrzymanie i wznowienie", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-14", "Rozmowa dwukierunkowa", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-15", "Przerwanie wypowiedzi", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-16", "Polecenia głosowe", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-17", "Głosy za zgodą", "MASTER-02"),
        DevelopmentMenuEntry("MENU-02-18", "Benchmark silników", "MASTER-02")
    )),
    DevelopmentMenuSection("MASTER-03", "Asystent AI, AutoPilot i narzędzia", "P1", listOf(
        DevelopmentMenuEntry("MENU-03-01", "Rozmowa z lokalnym LLM", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-02", "Historia i domyślna rozmowa", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-03", "Projekty i kontekst", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-04", "Chmurka rozmowy", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-05", "Wybór trybu i silnika", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-06", "Analiza dokumentów i skanów", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-07", "OCR, struktura i tabele", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-08", "Tłumaczenia", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-09", "Szkice pism i formularze", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-10", "Redagowanie i streszczanie poczty", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-11", "Kalendarz, przypomnienia i kontakty", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-12", "Nextcloud oraz OpenMed", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-13", "Rejestr narzędzi i zgody", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-14", "Anulowanie operacji", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-15", "Szyfrowana historia", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-16", "Graphic Studio: logo i neutralna grafika", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-17", "AutoPilot / Julia / ChatGPT — status", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-18", "Autoryzowane parowanie i zakres dostępu", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-19", "Bezpieczna kolejka i odzyskiwanie", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-20", "Panel statusu i odwołanie zgody", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-21", "Przeglądarka — karty i zakładki", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-22", "Kontrolowane pobieranie plików", "MASTER-03"),
        DevelopmentMenuEntry("MENU-03-23", "Weryfikacja integracji i testy AB-01–36", "MASTER-03")
    ))
)
