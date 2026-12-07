<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Lokalny podgląd WAV z polskiego TTS

Wywołanie `engine.renderWavePreview(text, options, context.cacheDir)` zbiera strumień już załadowanego silnika i zwraca nowy plik WAV po zakończeniu syntezy. Próbki PCM S16LE są zapisywane porcjami. Pierwsza porcja ustala częstotliwość i liczbę kanałów, a każda następna musi zachować format i ciągłość numeracji. Domyślny budżet danych audio wynosi 128 MiB. Pusta synteza, przerwa sekwencji, zmiana formatu, przekroczenie limitu lub anulowanie kończą zapis i usuwają rozpoczęty plik.

Katalog musi należeć do prywatnej pamięci podręcznej aplikacji. Gotowym plikiem zarządza wywołujący. Dalsza integracja z czytnikiem wymaga odrębnego wyboru miejsca zapisu przez użytkownika i obsługi osieroconych plików po zamknięciu procesu. Test JVM porównuje cały plik stereo z oczekiwanymi bajtami. Dane pochodzą z fikcyjnego silnika.

[Format PCM i pola nagłówka](https://learn.microsoft.com/en-us/windows/win32/api/mmreg/ns-mmreg-waveformatex)

Długi dokument jest dzielony istniejącym segmenterem na żądania do 420 punktów kodowych. Eksporter zapisuje próbki kolejno do jednego pliku i utrzymuje wspólny limit bajtów. Numeracja bloków PCM może zaczynać się od nowa przy następnym fragmencie. Brak próbek w dowolnym fragmencie, zmiana formatu lub przerwanie strumienia powodują usunięcie roboczego pliku. Testy wykorzystują syntetyczne PCM stereo i tekst ze znakiem spoza BMP.
