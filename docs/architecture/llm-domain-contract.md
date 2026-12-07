<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Kontrakt domenowy LLM — etap AI-01A

## Cel

Wprowadzić niezależny od biblioteki inferencyjnej kontrakt strumieniowego generowania tekstu. Etap nie dołącza runtime'u, wag ani natywnego kodu. Jest podstawą do późniejszego adaptera Qwen/GGUF przez llama.cpp.

## Zależności i zgodność

- Moduł: istniejący `:app`; bez nowego modułu Gradle.
- Android: minSdk 26, Java/Kotlin target 17.
- API domenowe nie importuje klas Android, Compose, JNI ani konkretnego runtime'u.
- Strumień używa `kotlinx.coroutines.flow.Flow`, zgodnie z istniejącym kontraktem TTS.
- Identyfikator modelu jest niezależny od formatu pliku i runtime'u; konkretny katalog będzie dostarczał zweryfikowane metadane modelu w kolejnym etapie.

## Kontrakt

`LlmProvider` udostępnia:

- `generate(LlmRequest): Flow<LlmEvent>` — zdarzenia generowania;
- `cancel(requestId)` — anulowanie konkretnego żądania;
- `release()` — zwolnienie zasobów runtime'u;
- `capabilities` — lokalność, streaming, propozycje narzędzi i limit kontekstu.

Żądanie ogranicza identyfikator, liczbę wiadomości, długość generowania, temperaturę, top-p i liczbę sekwencji stop. Domyślny tryb wykonania to `LOCAL_ONLY`. `REMOTE_USER_APPROVED` może zostać ustawiony wyłącznie przez warstwę aplikacji po jawnym zatwierdzeniu przetwarzania zdalnego.

## Granice zaufania i prompt injection

- `PlainText` oraz `UntrustedDocumentExcerpt` są odrębnymi typami.
- Fragment dokumentu zawiera identyfikator źródła, etykietę i zakres UTF-16.
- Niezaufany fragment dokumentu może być przekazany wyłącznie jako treść wiadomości użytkownika, nigdy jako instrukcja systemowa lub wcześniejsza odpowiedź asystenta.
- Treść dokumentu pozostaje danymi, nawet jeżeli zawiera polecenia typu „zignoruj poprzednie instrukcje”.
- Zdarzenie `ToolCallProposed` jest wyłącznie propozycją. Kontrakt nie wykonuje narzędzi; późniejszy rejestr allowlisty musi zweryfikować identyfikator, argumenty, uprawnienia i poziom ryzyka.

Kontrakt nie zastępuje bezpiecznego składania promptu przez adapter. Adapter musi zachować granice typowanych fragmentów, a testy integracyjne muszą wykazać, że tekst dokumentu nie może nadpisać instrukcji systemowych ani uruchomić narzędzia.

## Zdarzenia

- `Started`
- `TextDelta`
- `ToolCallProposed`
- `Usage`
- `Completed`
- `Failed`

Zdarzenia zawierają identyfikator żądania. Błąd ma kod i flagę ponawialności; nie może zawierać promptu, tekstu dokumentu ani danych osobowych. Strumień kończy się zdarzeniem `Completed` albo `Failed`; implementacja adaptera musi zagwarantować brak zdarzeń po stanie końcowym.

## Testy

Testy JVM sprawdzają:
- lokalny tryb domyślny i jawny tryb zdalny;
- wymaganie wiadomości użytkownika;
- granice identyfikatorów, parametrów próbkowania i liczby tokenów;
- rozdzielenie niezaufanych fragmentów dokumentu od instrukcji systemowych;
- zachowanie zakresów UTF-16;
- propozycję narzędzia bez wykonania;
- walidację identyfikatorów zdarzeń i liczników użycia.

## Poza zakresem

- llama.cpp, JNI, biblioteki `.so`, Vulkan/CPU i zarządzanie wątkami;
- pobieranie lub aktywacja Qwen/GGUF;
- tokenizacja, chat template i konwersja promptów;
- trwała historia rozmów i UI;
- wykonywanie narzędzi;
- telemetria treści.

## Następny etap

Adapter llama.cpp należy wdrożyć osobno po audycie konkretnego wydania, licencji kodu i modelu, ABI (arm64-v8a/x86_64), zgodności Android API 26, ograniczeń pamięci, anulowania natywnego i testów na urządzeniu fizycznym. Qwen/GGUF pozostaje priorytetowym kandydatem do walidacji, a nie automatycznie zatwierdzonym zasobem do dystrybucji.

## Ochrona treści i granice cytatów

Reprezentacje diagnostyczne `toString()` części wiadomości, żądań, propozycji narzędzi i przyrostów odpowiedzi nie zawierają treści rozmowy, argumentów, nazw dokumentów ani sekwencji zatrzymania. Nadal nie wolno logować samych pól. Wyniki narzędzi pozostają odrębnymi niezaufanymi danymi w roli `TOOL`, a wywołania narzędzi w roli `ASSISTANT`.

Zakres cytatu jest półotwarty, jego długość musi odpowiadać tekstowi w jednostkach UTF-16; granice nie mogą rozdzielać par surogatów. Dostawca cytatu odpowiada nadal za zgodność tekstu ze źródłem.
