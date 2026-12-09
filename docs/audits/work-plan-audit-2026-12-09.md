<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Audyt listy prac mObywatelska 2.0 — 2026-12-09

**Stan źródeł: 2026-12-09 19:15:33 CET (2026-12-09T18:15:33Z).** Baza: [`e44ec4300dbc4c54419b333b421b80a1b2e9a3d4`](https://github.com/bartoszruta26-droid/mObywatel-2.0/tree/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4); Android/UI: otwarty [PR #383](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/383), głowa `51174103cf98c9afbbf242574a3882c80faf9206`.

## Wniosek

Największym ograniczeniem jest brak zamkniętego, zweryfikowanego przepływu od istniejących fundamentów do działającej funkcji. Lista mieszała stan planu, historyczne deklaracje, kod w otwartych PR i odbiór na main. Najpierw trzeba usunąć wspólną regresję katalogu, potem połączyć zaufany katalog modeli, rzeczywisty silnik i aktualny interfejs AI. Kolejne kontrakty i listy same nie zamykają tej luki.

Wprowadzona [lista nadrzędna](../roadmaps/master-development-roadmap.md) zachowuje 36 ID MASTER oraz źródłowe identyfikatory. Każde zadanie ma własny warunek odbioru, stan i zależności. Nie nadano żadnemu MASTER statusu ukończenia na podstawie samego audytu.

## Zakres i granice

- Odczyt najnowszej listy z #385, trzech otwartych PR, 50 ostatnio aktualizowanych zamkniętych PR oraz wybranych historycznych rozliczeń.
- Porównanie mapowań Android/UI/OpenMed/Bridge, blueprint AI i odłożonego V2; odzyskanie historycznych ID VIS.
- Odczyt aktualnych wyników Actions i logów nieudanego GUI, ze wskazaniem rzeczywiście testowanych commitów.
- Statyczny przegląd wybranych implementacji AI i źródeł ich testów. Nie wykonano nowej kompilacji Androida, emulatora ani pomiarów telefonu.
- Nie wykonano pełnego audytu bezpieczeństwa, prawnego lub klinicznego ani porównania każdej zmiany wszystkich historycznych PR. Nie weryfikowano ponownie zewnętrznego upstream OpenMed; przypięcie z dokumentacji jest kandydatem do odbioru OM-001.
- Zmieniono dokumentację planu. Nie implementowano opisanych napraw, nie scalano historycznych gałęzi i nie aktywowano usług.

## Ustalenia i decyzje

| ID | Waga dla planu | Potwierdzony problem | Korekta / właściciel |
|---|---|---|---|
| PLAN-01 | P0 | Trzy PR zatrzymuje ta sama regresja SplitOfficialAssetsTest. | Jedno wspólne zadanie MASTER-00-02; ponowny odbiór każdego aktualnego połączenia z bazą. |
| PLAN-02 | P0 | Brak Actions dla dokładnego e44ec430; sukces kompilacji PR nie oznacza poprawnego main. | MASTER-00-03 z pełnym SHA, testami i APK. Brak wyniku odróżniony od porażki. |
| PLAN-03 | P1 | Roadmapa nazywa #384 niescalonym i podaje nieaktualne głowy PR oraz konflikt #379. | Odświeżono źródła i rejestr; #384/#385 scalone, trzy PR scalalne technicznie, lecz GUI czerwone. |
| PLAN-04 | P1 | Każde z 36 zadań miało identyczne ogólne acceptance; grupy były wszystkie planned_review_required. | Konkretne kryteria i statusy na zadaniach. Role pozostają bez automatycznego przydzielenia osoby. |
| PLAN-05 | P1 | OM-011 w lokalnym MASTER-05 czeka na gateway z późniejszego MASTER-06; całe OM-020 też wymaga serwera. | OM-011 i końcowy odbiór OM-020 przeniesione do MASTER-06; lokalny 05 odbiera tylko OFFLINE. |
| PLAN-06 | P1 | Brak jawnego źródła 12 UI; trzy checkboxy ukończone są tylko w #383. | Dodano przypięty plik źródłowy UI i rozróżnienie PR/main. |
| PLAN-07 | P1 | Istniejące kontrakty/instalator AI mogą zostać pomylone z działającym runtime lub pracą od zera. | Status częściowy, dowody poniżej; pierwszeństwo kompletnego przepływu. |
| PLAN-08 | P2 | Sformułowanie 24 zadania animacji nie odtwarza źródłowego rejestru. | Odnaleziono 25 VIS-*; 24 to target partii. Osobno kolejka 05–24 z #288. |
| PLAN-09 | P2 | Nakładające się OCR/PAdES/Nextcloud/ASR/TTS mogą prowadzić do drugiej implementacji. | Zachowano właściciela integracji i dodano reuseFrom dla wspólnych modułów. |
| PLAN-10 | P2 | Brak jawnego rozliczenia 26 pozycji blueprint i odłożonego V2. | Mapowanie ID i zachowanie priorytetów; 18 G pozostaje odłożonych, G-01/02 wyłączone. |

## Bieżące PR i dowody CI

| PR | Głowa źródłowa | Faktycznie testowane połączenie | GUI aplikacji | Dowód |
|---|---|---|---|---|
| [#379](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/379) | `4d0e610fbd6bbd9aa064c8cb4b9f4eb7ee62491a` | `818274566ee41407bd2de97e498c1aba9f99185e` | 293 testów, 1 porażka | [run 48366823602](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366823602) |
| [#381](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/381) | `f0528b9e88fa23b4bcf31ea8d4a6edb0edb59622` | `a29f3d3913695aed7ece8470d9dc3e91ae6a9cfe` | 293 testów, 1 porażka | [run 48366503186](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366503186) |
| [#383](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/383) | `51174103cf98c9afbbf242574a3882c80faf9206` | `d4e26af03a36b55ddcbd55cf8dd83afed9d96dab` | 295 testów, 1 porażka | [run 48366324198](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48366324198) |

Wszystkie trzy mają zaliczoną kompilację i REUSE, a kroki testów JVM zakończyły się sukcesem. Porażka emulatora to `SplitOfficialAssetsTest.splitAssetsMatchLegacyFixture`: `Different content for common_rights_nonparliamentary_competency_scheme`. Test porównuje zachowany agregat z rozdzielonymi zasobami. Przed zmianą trzeba wyjaśnić pełną różnicę danych; usunięcie asercji albo podmiana całego wzorca nie jest poprawnym kryterium naprawy.

#379 i #381 sprawdzano z bazą e44ec430; #383 z c7387b58. Wszystkie trzy miały `mergeable=true` i `mergeable_state=unstable`. Pustych kolejek kontroli aplikacji claude/cursor nie utożsamiać z działającym lub nieudanym GitHub Actions.

Dla dokładnego main `e44ec4300dbc4c54419b333b421b80a1b2e9a3d4` API zwróciło **0 przebiegów Actions**. Ostatni wcześniejszy przebieg push/main dla `7cc17ea46c0ec36292a7157bbb28a76cf85e9a9a` również miał błąd tego testu, ale dla innego rekordu: `common_rights_nonparliamentary_mandate_act` ([run 48365597120](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/48365597120)). Nie sprowadzać naprawy do jednego pierwszego komunikatu; sprawdzić wszystkie rozbieżności.

Źródła: [bieżące Actions](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions), [test na badanej bazie](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/androidTest/java/pl/gov/obywatel/android/SplitOfficialAssetsTest.kt), [PR #385](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/385). Wynik dla starszego SHA nie jest dowodem odbioru obecnej bazy.

## AI: implementacja a pełny odbiór

### AI-AUDIT-01 — Interfejs asystenta nie wykonuje inferencji LLM

Powiązane zadania: MASTER-01-01, MASTER-03-01.

**Potwierdzone w źródłach:** LlmProvider definiuje żądania, Flow zdarzeń, limity, anulowanie i zwolnienie. AssistantTurnCoordinator obsługuje strumień i pętlę narzędzi.

**Pozostały brak:** AssistantConversationScreen.submit() wywołuje localAssistantHelp(question); ekran jawnie pokazuje brak aktywnego silnika. Test koordynatora używa FakeProvider. Brak dowodu działającego runtime lokalnego lub zdalnego w tym przepływie.

**Warunek odbioru:** Podłączyć zweryfikowany provider do ekranu; test od instalacji modelu przez odpowiedź strumieniową do anulowania i zwolnienia pamięci na zadeklarowanym ABI/minAPI. Zmierzyć czas pierwszego tokenu, przepustowość i RAM; raport musi wskazywać SHA, model i urządzenie.

Dowody: [AssistantConversationScreen.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AssistantConversationScreen.kt); [LlmProvider.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/LlmProvider.kt); [AssistantTurnCoordinator.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantTurnCoordinator.kt); [AssistantTurnCoordinatorTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantTurnCoordinatorTest.kt); [llama-cpp-qwen-android-compatibility.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/llama-cpp-qwen-android-compatibility.md).

### AI-AUDIT-02 — Instalator i rejestr modeli mają rzeczywistą implementację

Powiązane zadania: MASTER-01-02.

**Potwierdzone w źródłach:** VerifiedAiModelCatalog ma prywatny konstruktor i weryfikację aktualnego podpisanego manifestu; ModelInstallationCoordinator ponownie weryfikuje zaufanie i SHA-256 przed instalacją oraz aktywacją. FileInstalledModelRegistry utrzymuje aktywny model osobno dla każdego zadania. Istnieje pobieranie z wznawianiem i atomowy magazyn plików.

**Pozostały brak:** To gotowe fundamenty domenowe, ale nie dowód skonfigurowanego katalogu wydaniowego, realnej aktywacji ani benchmarku. Kotwice świeżości/anti-rollback wymagają produkcyjnej konfiguracji i dowodów.

**Warunek odbioru:** Zachować istniejące klasy i testy. Dołączyć źródło podpisanego katalogu oraz produkcyjny trust/freshness anchor; wykazać odrzucenie złej sumy, cofniętej rewizji, odwołanego klucza i zmiany artefaktu po instalacji, oraz bezpieczny powrót do poprzedniego wyboru modelu.

Dowody: [VerifiedAiModelCatalog.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/catalog/VerifiedAiModelCatalog.kt); [ModelInstallationCoordinator.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/catalog/ModelInstallationCoordinator.kt); [ModelCatalogInfrastructure.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/catalog/ModelCatalogInfrastructure.kt); [ModelCatalogInfrastructureTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/catalog/ModelCatalogInfrastructureTest.kt); [ai-platform-implementation-blueprint.md](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/docs/architecture/ai-platform-implementation-blueprint.md).

### AI-AUDIT-03 — Domyślna ścieżka interfejsu katalogu nie ma podłączonego zarządzania

Powiązane zadania: MASTER-01-02.

**Potwierdzone w źródłach:** VerifiedModelManagement daje operacje install/activate i wymaga runtimeReady(model). Istnieje przeciążenie ekranu z zarządzaniem.

**Pozostały brak:** Publiczny AiModelCatalogScreen(onBack) wywołuje AiModelCatalogContent(null, onBack). AiSettingsScreen przy management == null używa tego wariantu; pokazuje brak zaufanego katalogu. Zapis preferowanego Qwen nie oznacza instalacji.

**Warunek odbioru:** Dostarczyć VerifiedModelManagement przez punkt kompozycji aplikacji dopiero po katalogu i runtime; test UI musi pokazać przejście dostępny → pobierany → zweryfikowany → zainstalowany → aktywny oraz kontrolowaną odmowę przy niedostępnym runtime.

Dowody: [AiModelCatalogScreen.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/catalog/AiModelCatalogScreen.kt); [AiSettingsScreen.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AiSettingsScreen.kt).

### AI-AUDIT-04 — Ochrona przed niejawnym przejściem do chmury istnieje w domenie

Powiązane zadania: MASTER-01-03.

**Potwierdzone w źródłach:** LlmRequest i AsrRequest domyślnie LOCAL_ONLY. AssistantTurnCoordinator odrzuca zdalnego providera dla żądania lokalnego; AsrExecutionPolicyEngine blokuje zdalny ASR przed udostępnieniem audio. Istnieją testy tych odmów.

**Pozostały brak:** Ustawienia LLM_ONLY/LLM_AUTOPILOT/AUTOPILOT_ONLY są preferencją, a nie wspólną polityką wykonawczą lokalny/zdalny/hybrydowy. DocumentDraftAssistantWorkflow odrzuca obecnie także tryb REMOTE_USER_APPROVED. Brak dowodu całej ścieżki zgody i utraty sieci w rzeczywistym providerze.

**Warunek odbioru:** Powiązać UI z jednolitą polityką sesji; wykazać, że lokalne żądanie nigdy nie wywołuje klienta sieciowego, a odwołanie zgody blokuje transfer. Testy trybu hybrydowego i utraty sieci bez cichego fallbacku. Zachować obecne guardy.

Dowody: [LlmProvider.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/LlmProvider.kt); [AssistantTurnCoordinator.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantTurnCoordinator.kt); [AsrEngine.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/speech/asr/AsrEngine.kt); [AiSettingsScreen.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AiSettingsScreen.kt); [DocumentDraftAssistantWorkflow.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/DocumentDraftAssistantWorkflow.kt); [AssistantTurnCoordinatorTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantTurnCoordinatorTest.kt); [AsrEngineContractTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/speech/asr/AsrEngineContractTest.kt).

### AI-AUDIT-05 — Jest lokalne dyktowanie Android; pełny ASR i rozmowa głosowa wymagają integracji

Powiązane zadania: MASTER-02-01, MASTER-02-03.

**Potwierdzone w źródłach:** OnDeviceDictation używa createOnDeviceSpeechRecognizer na Android S/API31+, pl-PL, końcowego wyniku i destroy() w finally. AsrEngine i AsrExecutionPolicyEngine zapewniają kontrakt, walidację audio, ograniczenia i identyfikator sesji.

**Pozostały brak:** Dyktowanie zależy od dostępności usługi i polskiego modelu na urządzeniu, wyłącza wyniki częściowe. Sam kontrakt ASR i testowy provider nie dowodzą offline ASR na API26, VAD, online ASR ani rozmowy dwukierunkowej.

**Warunek odbioru:** Ująć macierz API26/31+, model dostępny/brak, zgoda/odmowa mikrofonu, anulowanie i utrata audio focus; dla docelowego silnika dodać test polskiego korpusu oraz opóźnienie/WER. Osobno zweryfikować pełny przepływ mikrofon → LLM → audio i przerwanie wypowiedzi.

Dowody: [OnDeviceDictation.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/speech/dictation/OnDeviceDictation.kt); [AsrEngine.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/speech/asr/AsrEngine.kt); [AsrEngineContractTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/speech/asr/AsrEngineContractTest.kt); [AssistantConversationScreen.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AssistantConversationScreen.kt).

### AI-AUDIT-06 — Polskie przetwarzanie tekstu i eksport WAV istnieją; nie potwierdzają syntezy głosu

Powiązane zadania: MASTER-02-02, MASTER-02-03.

**Potwierdzone w źródłach:** TtsPolishTextNormalizer realizuje normalizację z mapowaniem do źródła, TtsReadingPlanner planuje tekst, TtsVoiceProfile obejmuje politykę zgód, renderWavePreview zapisuje PCM do WAV z limitami i sprzątaniem plików. Testy normalizatora zawierają rzeczywiste asercje odmiany i offsetów; test WAV porównuje dokładne bajty.

**Pozostały brak:** TtsEngine jest interfejsem. TtsWaveExportTest dostarcza silnik engineId=synthetic z gotowymi bajtami. Nie jest to dowód działającego głosu, jakości prozodii, klonowania ani pełnej rozmowy audio.

**Warunek odbioru:** Zintegrować konkretny zweryfikowany silnik i głos bez ponownego pisania normalizacji. Raport odsłuchu polskiego korpusu, test od tekstu do odsłuchiwalnego WAV w trybie offline, anulowanie, zużycie pamięci i zgoda na profil głosu. Zachować mapowanie źródła.

Dowody: [TtsEngine.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/tts/domain/TtsEngine.kt); [TtsPolishTextNormalizer.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/tts/domain/TtsPolishTextNormalizer.kt); [TtsReadingPlanner.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/tts/domain/TtsReadingPlanner.kt); [TtsVoiceProfile.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/tts/domain/TtsVoiceProfile.kt); [TtsWaveExport.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/tts/domain/TtsWaveExport.kt); [TtsPolishTextNormalizerTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/tts/domain/TtsPolishTextNormalizerTest.kt); [TtsWaveExportTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/tts/domain/TtsWaveExportTest.kt).

### AI-AUDIT-07 — Koordynator narzędzi i szkice dokumentów mają logikę do wykorzystania

Powiązane zadania: MASTER-03-01, MASTER-03-02.

**Potwierdzone w źródłach:** AssistantToolRegistry waliduje uprawnienia, zakres dokumentów, argumenty, potwierdzenia, ponowną autoryzację i powtórzone skutki. DocumentDraftAssistantWorkflow składa żądanie z wybranych źródeł, ogranicza wynik, parsuje szkic i anuluje na błędach. GovernmentLoginGate jest lokalną bramką potwierdzenia z limitem bezczynności.

**Pozostały brak:** Aktualny ekran rozmowy używa pomocy deterministycznej; testy koordynatora używają FakeProvider/FakeTool. GovernmentLoginGate jawnie nie obsługuje poświadczeń/MFA/sesji dostawcy. Nie traktować tego jako kompletnej integracji z urzędem.

**Warunek odbioru:** Test syntetyczny UI → rzeczywisty provider → zatwierdzony szkic → jawny zapis, z odrzuceniem nieautoryzowanego źródła i cofniętej zgody; test anulowania bez zapisu. Oddzielny test usługi zewnętrznej bez przechowywania hasła/MFA w modelu.

Dowody: [AssistantToolRegistry.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantToolRegistry.kt); [AssistantTurnCoordinator.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantTurnCoordinator.kt); [DocumentDraftAssistantWorkflow.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/domain/DocumentDraftAssistantWorkflow.kt); [GovernmentLoginGate.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/ai/assistant/auth/GovernmentLoginGate.kt); [AssistantTurnCoordinatorTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/domain/AssistantTurnCoordinatorTest.kt); [DocumentDraftAssistantWorkflowTest.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/test/java/pl/gov/obywatel/android/ai/assistant/domain/DocumentDraftAssistantWorkflowTest.kt).

### AI-AUDIT-08 — AutoPilot ma lokalny model kontraktu, nie transport zdalny

Powiązane zadania: MASTER-03-04.

**Potwierdzone w źródłach:** BridgeLocalSessionModel serializuje zgodę, zegar, status, odwołanie i wywołania lokalne. Istnieje lokalny endpoint i manifest.

**Pozostały brak:** Manifest ma profile LOCAL_MODEL, transport NONE, health/capabilities MODEL_ONLY. Klasa jawnie wymaga zaufanego lokalnego harnessu i nie uwierzytelnia użytkownika ani nie otwiera kanału zdalnego. UI też pokazuje transport: brak.

**Warunek odbioru:** Zachować kontrakty AB; wdrożyć i osobno zweryfikować transport, uwierzytelnianie, kolejkę, idempotencję, cofnięcie zgody i odzyskanie. Test pełnego round-trip z potwierdzeniem obu końców i braku wykonania po anulowaniu; żaden test lokalny nie może sam zamykać zadania transportu.

Dowody: [BridgeLocalSessionModel.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/BridgeLocalSessionModel.kt); [BridgeLocalEndpoint.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/BridgeLocalEndpoint.kt); [bridge-v1.local-manifest.json](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/bridge-contract/bridge-v1.local-manifest.json); [AssistantConversationScreen.kt](https://github.com/bartoszruta26-droid/mObywatel-2.0/blob/e44ec4300dbc4c54419b333b421b80a1b2e9a3d4/obywatel-android/app/src/main/java/pl/gov/obywatel/android/AssistantConversationScreen.kt).

## Integralność rejestrów

| Rejestr | Liczba | Wynik |
|---|---:|---|
| MASTER | 12 grup / 36 zadań | ID zachowane; kryteria zróżnicowane i zależności jawne. |
| Android | 20 AND / 93 funkcje / 372 podzadania | Każde ID, parentId i lista podzadań zgodne 1:1 z #383; brak duplikatów. |
| UI | 12 | 3 oznaczone jako wykonane tylko w otwartym #383; 9 otwartych. |
| OpenMed | 26 | Każde ID ma jednego właściciela pełnego odbioru; OM-020 ma dodatkowy lokalny podzakres. |
| AutoPilot | 36 | 2 źródłowe audyty oznaczone wykonane, 34 zadania otwarte; bez ponownego potwierdzenia aktualności dawnych audytów. |
| Blueprint AI | 26 | Zachowane ID i priorytety; QA działa stale, ICF/WHODAS są odrębnym zakresem dokumentów. |
| V2 | 18 + 2 wyłączone | G-03–20 odłożone; G-01/02 nadal wyłączone. |

Źródła Androida/UI są przypięte do głowy #383, nie do main. W jawnie zapisanych pierwotnych grafach MASTER/AND nie znaleziono cykli. Błąd OpenMed był zależnością wynikającą ze znaczenia zadań: klient REST wymaga później planowanego serwera. Dlatego sama kontrola grafu identyfikatorów go nie wykrywała.

Nowa kolejność nie wymaga całego głosu przed asystentem tekstowym ani pełnej migracji UI przed audytem OpenMed. Nie zmienia reguły AI_FIRST. AND-12/20 w macierzy OpenMed to odsyłacze do współdzielonych mechanizmów, nie blokada zakończenia całej fazy 10.

## Historia: co zachować, co sprawdzić

| Źródło | Dowód późniejszej pracy | Pozostała decyzja |
|---|---|---|
| [#13](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/13) | PR zamknięty bez scalenia; opis nadal mówi o oczekiwaniu w otwartym PR. | Porównać 7 historycznie zmienionych plików z bieżącym kodem; zachować tylko brakujące przypadki. |
| [#76](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/76) | [#364](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/364) odzyskał test wielostronicowego PDF i poprawił dzielenie wierszy. | Nie odtwarzać tej poprawki; sprawdzić pozostałe etykiety i fragmenty edytora. |
| [#87](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/87) | [#120](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/120) selektywnie wdrożył AtomicFile; wcześniejszy audyt potwierdzał SHA/retry. | Pozostałe fragmenty katalogu SVG rozliczyć osobno, bez scalenia całej gałęzi. |
| [#285](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285) | [Końcowe rozliczenie](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285#issuecomment-7521936231) wskazuje #339/#348/#353/#357/#359/#360/#361. | Ogólne UI/OCR/stosy odzyskano według tego rozliczenia; optyka i fizyczny odbiór pozostają do niezależnego sprawdzenia. |
| [#288](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/288) | PR scalony; dokument urządzeniowy nadal jawnie mówi o niewykonanych pomiarach. | Odbiór sprzętowy i bieżąca regresja, bez uznawania starszych statusów VERIFY za wynik obecnego main. |

Checkpoint [komentarza #285](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/285#issuecomment-7360773440) zawiera **25 unikalnych ID**. `adaptation.target` i `nextTarget` mają wartość 24 i opisują rozmiar partii. Poprzedniej liczby 24 nie wolno używać jako liczności rejestru. Zachowano wszystkie 25 rekordów w JSON jako historię, bez tworzenia 25 nowych zadań implementacji.

| Historyczne ID VIS | Stan źródłowy | Aktualne rozliczenie |
|---|---|---|
| VIS-CERT-NAV | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-STACK-UI | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-EDITOR | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-APPEARANCE-PERSIST | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-STACK-MODEL | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-AGSL-PIXELS | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-EDITOR-CALLBACKS | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-CERT-ACCESS | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-CERT-REPAIR | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-CERT-BACK | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-STACK-PARTIAL | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-OPTICS-COVERAGE | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-OCR-REVIEW | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-EDITOR-REORDER | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-EDITOR-A11Y | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-DEVICE-GESTURES | READY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-GPU-CPU-ACCEPT | READY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-OCR-SOURCE | READY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-FINAL-ACCEPT | READY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-CERT-SCROLL | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-FRAME-PACING | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-RELIEF-GRID | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-EDITOR-VIEWPORT | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-OCR-STATUS | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |
| VIS-DRAG-ROW-GEOMETRY | VERIFY | Porównać z odzyskanymi PR i main w MASTER-08-01; brak nowego potwierdzenia całego zakresu. |

Osobna kolejka #288 używa pozycji 05–24 i czterech wcześniejszych pakietów 1–4. Nie utożsamiać numerów z VIS. Pomiary fizyczne pozostają otwarte według [procedury](../roadmaps/local-preview-motion-validation.md).

## Weryfikacja tej zmiany dokumentacji

Lokalna walidacja dokumentacji zakończyła się pomyślnie: parsowanie JSON; zachowanie wszystkich 36 ID MASTER; 36 różnych kryteriów; unikalność i pokrycie 93 funkcji/372 podzadań Androida, 26 OM, 12 UI, 36 AB, 26 pozycji blueprint i 25 VIS; poprawne odwołania do grup; brak cykli w zależnościach zadań; zgodność nagłówków Markdown z macierzą. Sprawdzono nowe lokalne odsyłacze. To walidacja rejestru, nie wynik wykonania opisanych napraw Androida.

Źródła po zmianie głowy PR lub main wymagają odświeżenia. Audyt jest migawką, a nie gwarancją przyszłego stanu. Szczegółowe kryteria i kolejność znajdują się w [uporządkowanej liście](../roadmaps/master-development-roadmap.md).
