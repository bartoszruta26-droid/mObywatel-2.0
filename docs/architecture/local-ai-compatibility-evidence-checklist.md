<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Lokalna AI: karta odbioru kompatybilności Androida

Uzupełnij kartę osobno dla każdego badanego APK i urządzenia. Więcej szczegółów: [audyt zgodności](llama-cpp-qwen-android-compatibility.md). Używaj syntetycznych promptów i zapisuj status kontroli oraz identyfikatory artefaktów, nie treść czatu, ścieżki prywatne ani logi z danymi.

| Dowód | Co zapisać | Czego nie potwierdza |
| --- | --- | --- |
| Kompilacja natywna | SHA kodu, SHA-256 APK, ABI i link do przebiegu | Uruchomienia JNI na fizycznym telefonie |
| [Android JNI smoke](../../obywatel-android/app/src/androidTest/java/pl/gov/obywatel/android/ai/assistant/data/LlamaNativeSmokeTest.kt) | API i ABI emulatora; liczba wykonanych i pominiętych testów | Udanej generacji z poprawnym modelem |
| [Test hostowy z modelem](../../obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/data/LlamaCppNativeIntegrationTest.kt) | Platforma hosta, SHA-256 i kwantyzacja modelu, wynik generacji | Zachowania Androida, aktywacji modelu w aplikacji ani wydajności telefonu |
| Próba na urządzeniu | API, ABI, SHA-256 użytego APK i modelu, sposób aktywacji, odpowiedź na syntetyczne polecenie | Innego urządzenia, innego modelu ani innego APK |

Próbę urządzenia rozpocznij na ekranie ustawień: wybierz testowy model z zaufanego katalogu w buildzie, który rzeczywiście pozwala go aktywować. Otwórz lokalną rozmowę i wyślij neutralne polecenie „Podaj trzy nazwy kolorów”. Zapisz osobno wynik aktywacji i wynik odpowiedzi. Jeśli ekran oferuje tylko pomoc lub brakuje katalogu testowego, wpisz „nie zweryfikowano”; nie zastępuj tego wynikiem hosta ani nie omijaj weryfikacji modelu.

Przykład: „Kompilacja arm64-v8a: zaliczona; smoke x86_64: zaliczony; telefon arm64-v8a: nie zweryfikowano”. Wniosek: nadal nie ma dowodu wykonania na telefonie ARM64.
