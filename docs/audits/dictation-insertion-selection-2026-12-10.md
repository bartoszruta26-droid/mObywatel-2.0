<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# ASR — zachowanie zaznaczenia w edytorze dyktowania

Baza: `f85f1798e549686b4b4da295a3fae614ce608ea1`. CI PR #420, run 48579163781, job 149273433027: 323 testy, 1 nieudany. DictationDraftEditorTest.syntheticAudioProducesAnEditableSuggestionOnlyAfterAcceptance: oczekiwano "A Otwórz dokument Z", otrzymano "A stary ZOtwórz dokument"; zaznaczenie w chwili wstawiania było zwinięte. Nie ustalono jeszcze dokładnego momentu zmiany zaznaczenia na emulatorze.

Przy rozpoczęciu dyktowania zapamiętywany jest zakres i tekst źródłowy. Akceptacja wykorzystuje ten zakres, jeżeli treść nie została zmieniona; ręczna edycja unieważnia zakres, także jeśli później przywrócono dawną treść. Wtedy wstawianie korzysta z aktualnego zaznaczenia. Odrzucenie i anulowanie usuwają zapamiętany zakres. Nadal nie ma automatycznego wstawiania ani wysyłania rozpoznanej mowy. Istniejącego testu instrumentacyjnego nie zmieniono.

Lokalny Kotlin/JVM: kontrolny wariant odwzorowujący dotychczasowe wstawianie z bieżącym zaznaczeniem — RED exit 1; nowy helper — GREEN exit 0, 6 asercji; blob e4eb6966106b66aef0503df0779041f85ee9e9a3. Bez atrap. Dodano trzy testy JUnit. To test logiki, nie dowód usunięcia błędu GUI: wymagany ponowny test na emulatorze. Context7 TextFieldValue. Superpowers TDD. Nie zmieniano uprawnień mikrofonu, silnika ASR ani routingu.

Kolejka: odbiór tego PR, ponowna weryfikacja #420 po zintegrowaniu poprawki z bazą. Nie osłabiać kryteriów testu.
