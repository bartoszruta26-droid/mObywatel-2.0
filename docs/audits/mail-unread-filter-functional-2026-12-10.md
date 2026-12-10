<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Funkcjonalny rozwój poczty — filtr nieprzeczytanych wiadomości

Baza: `ab19e29067c802ec4bd768580caa0310f8623496`. Gałąź: `feature/mail-unread-filter-20261210`.

## MAIL — filtr i liczniki
W istniejącym kliencie można było wyszukiwać nagłówki i zmieniać stan przeczytania, ale brakowało filtrowania według nieprzeczytanych. Dodano filtr działający równocześnie z wyszukiwaniem, zakresem folderu i historią kontaktu. Liczniki folderów pokazują liczbę nieprzeczytanych i wszystkich zapisanych lokalnie wiadomości. Wyliczanie liczników wykonuje jedno przejście po nagłówkach zamiast oddzielnego skanowania całej listy dla każdego folderu. Liczniki nie oznaczają kompletnego stanu serwera. Zmiana flagi seen i synchronizacja powodują ponowne przeliczenie. Nie zmieniono transportu, cache, automatycznego oznaczania ani przechowywania sekretów. Brak pomiaru czasu na urządzeniu.

Testy JVM obejmują składanie filtrów, kolejność i zmianę flagi. Kod oczekuje na CI; nie wykonano lokalnego Gradle ani pełnego RED/GREEN. Test rzeczywistego konta o2 nadal otwarty.

## AI — ustalenia do kolejnego przebiegu
AssistantConversationScreen.submit wywołuje wyłącznie localAssistantHelp. Istnieje LlamaCppProvider i VerifiedLlamaModelSource, ale domyślne AiSettingsScreen nie dostarcza VerifiedModelManagement; katalog pokazuje brak skonfigurowanego zaufanego katalogu. Produkcyjny LLM wymaga bieżącego podpisanego manifestu, zaufanego klucza wydania, kompatybilnego aktywnego modelu i sprawdzenia integralności. Nie wolno zastępować tej ścieżki dowolnym lokalnym plikiem ani testowym kluczem. Kolejny etap: połączenie tekstowej rozmowy z autoryzowanym runtime, osobne statusy dostępności i błędów, następnie rzeczywisty odbiór podpisanego Qwen na Androidzie. Nie oznaczono tego jako wdrożone.

Priorytet funkcjonalny zachowany: poczta, lokalna AI, Nextcloud, ASR/TTS, OpenMed; samodzielna refaktoryzacja nie jest priorytetem. Nadrzędny JSON i MD modyfikowane równolegle; odnośnik do tego audytu należy uzgodnić przy scalaniu, zamiast nadpisywać zmiany. Context7: Compose. Replit: brak pasującego projektu. Superpowers: diagnostyka i plan testów. Tryb DIRECT_GITHUB.
