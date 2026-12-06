<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Sterowanie prozodią polskiego TTS — planowanie pauz, tempa i intonacji

## Cel

Normalizator polskiego tekstu przygotowuje nie tylko tekst do wymowy, ale również plan wykonania: dzieli go na krótkie frazy, określa długość pauzy, tempo, zakres wysokości głosu i wskazówki akcentowania. Tekst merytoryczny pozostaje niezmieniony poza istniejącymi, jawnymi regułami normalizacji liczb, jednostek i skrótów.

Sterowanie jest przekazywane jako metadane planu, a nie znaczniki dopisywane do tekstu. Dzięki temu znaczniki techniczne nie zostaną przypadkowo wypowiedziane przez głos, a mapowanie podświetlenia do źródła pozostaje zachowane.

## Potok

```text
Dokument
  -> ekstrakcja tekstu i struktury akapitów
  -> normalizacja polska (TN, zachowanie mapowania UTF-16)
  -> analiza prozodii (frazy, pauzy, tempo, styl, akcenty)
  -> plan syntezy
  -> ONNX TTS (preferowany polski Matcha-TTS)
  -> PCM
  -> harmonogram audio (pauzy i łączenie bloków)
  -> AudioTrack
```

## Dokładność mapowania źródłowego UTF-16

Mapowanie rozróżnia fragmenty kopiowane bez zmian od fragmentów rozwiniętych przez regułę normalizacji. Dla fragmentu tożsamościowego (`preservesOffsets`) częściowe zazębienie zakresu wyjściowego jest przeliczane dokładnie, jednostka po jednostce UTF-16. Dla rozwinięcia skrótu, liczby lub jednostki każde zazębienie wskazuje cały oryginalny token źródłowy; nie wolno proporcjonalnie dzielić krótszego tokenu na dłuższe słowo mówione.

Zakresy segmentów planu są półotwarte: `[startUtf16, endUtf16)`. Metoda `sourceRangeForOutput` zwraca `IntRange` z końcem włącznie, dlatego granicę końcową odczytuje się jako `last + 1`. Wszystkie indeksy odnoszą się do jednostek kodowych UTF-16, a nie do liczby punktów kodowych Unicode. Test regresyjny obejmuje polskie znaki diakrytyczne, znak spoza BMP, fragment kopiowany i rozwinięty skrót.

## Sterowanie prozodią

Każdy `TtsProsodySegment` zawiera:
- tekst frazy wraz z interpunkcją końcową;
- zakres w tekście znormalizowanym i dokładny zakres źródłowy UTF-16;
- tempo: wolne, zwykłe lub nieznacznie przyspieszone;
- zakres wysokości głosu: płaski, średni lub szeroki;
- styl: neutralny, spokojny, wyraźnie artykułowany lub pytanie zamknięte;
- czas pauzy po frazie;
- zakresy słów, które powinny otrzymać akcent, jeśli backend/model to obsługuje.

Wartości początkowe są celowo umiarkowane:
- wolniej: mnożnik 0,88;
- zwykłe tempo: 1,00;
- szybciej: 1,08;
- przecinek: 140 ms;
- średnik: 260 ms;
- dwukropek: 190 ms;
- kropka: 320 ms;
- wykrzyknik: 340 ms;
- pytajnik: 420 ms;
- koniec akapitu: 620 ms.

To są wartości startowe do strojenia na urządzeniu, nie uniwersalne normy fonetyczne. Odtwarzacz powinien wygładzać przejścia i nie może dodawać kolejnej pauzy, jeżeli cisza została już wygenerowana przez model.

## Reguły analizy

1. Zachować przecinek dziesiętny, dwukropek godziny i interpunkcję wewnątrz skrótów.
2. Nie rozdzielać fraz w liczbach dziesiętnych, godzinach i typowych skrótach polskich.
3. Zwolnić przy słowach ostrzegawczych i instrukcjach o wysokiej wadze: „uwaga”, „ważne”, „przeciwwskazania”, „nie wolno”, „należy”, „dawka”, „objawy”, „niezwłocznie”.
4. W profilu medycznym zwolnić przy wartościach liczbowych i jednostkach, aby poprawić czytelność dawkowania i parametrów.
5. Długie neutralne frazy można przyspieszyć nieznacznie; nie przyspieszać ostrzeżeń, dawek ani treści o wysokiej wadze.
6. W profilu prawnym i medycznym neutralne zdania mają spokojniejszy, węższy zakres intonacji.
7. Rosnącą intonację stosować zachowawczo do pytań zamkniętych jawnie rozpoczynających się od „czy”. Pytania typu „kto”, „co”, „gdzie”, „kiedy” nie otrzymują automatycznie rosnącego zakończenia.
8. Akcenty leksykalne są wskazówką dla modelu z obsługą akcentowania. Backend bez takiej funkcji ma je ignorować jawnie, bez sztucznego przetwarzania całego zdania.

Analizator nie prowadzi pełnej analizy składniowej i nie rozpoznaje wszystkich emocji. Nie może zmieniać sensu tekstu ani dopisywać słów.

## Profile odczytu

- `GENERAL`: neutralny, naturalny odczyt dokumentów.
- `EDUCATIONAL`: czytelny odczyt materiałów dydaktycznych; ważne pojęcia wolniej.
- `MEDICAL`: spokojne tempo, zwolnienie przy dawkach, liczbach i ostrzeżeniach.
- `LEGAL`: równomierny, wyraźny odczyt treści normatywnych.
- `CONVERSATIONAL`: bardziej naturalny rytm i szerszy zakres intonacji.

Profile nie oznaczają automatycznego nadawania emocji. W szczególności nie należy syntetyzować strachu, radości, smutku lub gniewu w dokumentach medycznych i urzędowych bez wyraźnego celu i modelu, który został do tego przeszkolony.

## Preferowany model ONNX: polski Matcha-TTS

Kandydat wiodący do prototypu: `hvsr-robotics/tts-pl-matcha-v2` lub jego aktualna, zweryfikowana kontynuacja. Karta modelu opisuje:
- polski model Matcha-TTS, około 20,9 mln parametrów;
- grafy ONNX łączące model akustyczny i HiFi-GAN;
- wejścia ONNX: fonemy, długość sekwencji, skale i identyfikator mówcy;
- 18 tokenów stylu łączących zakres wysokości, tempo i intonację pytania;
- fonetyzację polską przez eSpeak NG `pl` i zestaw `polish_cleaners`;
- przykłady inferencji przez ONNX Runtime bez PyTorch w czasie wykonania.

Mapowanie 18 tokenów stylu jest specyficzne dla tego checkpointu:
- zakres wysokości: płaski / średni / szeroki;
- tempo: wolne / zwykłe / szybkie;
- dodatkowy bit intonacji pytania zamkniętego.

`TtsMatchaStyleTokenMapper` koduje to jako: `pitchIndex * 6 + rateIndex * 2 + questionOffset`. Nie wolno używać tego mapowania z innym modelem bez potwierdzenia jego karty i wejść.

Piper VITS pozostaje mniejszą i szybszą alternatywą ONNX, ale jego klasyczny interfejs oferuje głównie kontrolę długości/zmienności, a nie pełne sterowanie emocją i intonacją. RHVoice może pozostać zapasowym dostawcą Android TTS. Prototyp powinien porównać Matcha i Piper na tym samym korpusie.

## Ograniczenia ekspresji

- Matcha-TTS-PL ma sterowanie zakresem wysokości, tempem i intonacją pytań; nie jest to pełny zestaw etykiet emocjonalnych.
- Znacznik „spokojny” w planie oznacza węższy zakres intonacji i spokojne tempo, nie rozpoznaną emocję modelu.
- Wskazówki akcentowania słów są zachowywane w planie, ale wymagają backendu z rzeczywistą obsługą akcentów na poziomie słowa/fonemu.
- Zmiana wysokości przez post-processing audio nie jest równoważna modelowej kontroli F0 i może pogorszyć barwę głosu.
- Dla prawdziwej ekspresji emocjonalnej potrzebny jest checkpoint trenowany z etykietami stylu/emocji albo dalsze dostrojenie polskiego modelu na odpowiednio oznaczonych danych.

## Integracja z kontraktem TTS

`TtsTextNormalizationResult` zawiera `prosodyPlan`. Odtwarzacz powinien:
1. iterować po segmentach planu;
2. wywoływać `TtsEngine.synthesize(segment.text, segment.toTtsOptions())`;
3. odtwarzać zwrócone PCM;
4. po fragmencie odczekać `pauseAfterMs`, z możliwością natychmiastowego anulowania;
5. zachować mapowanie źródłowe dla podświetlania tekstu.

Wartości stylu i zakresu wysokości są wskazówkami. Backend musi deklarować możliwości. Jeżeli model nie obsługuje stylu, adapter może pominąć ten wymiar i musi raportować brak odpowiedniej możliwości. Nie wolno udawać, że emocja lub akcent zostały zastosowane.

## Testy i kryteria jakości

Testy jednostkowe obejmują:
- przecinki dziesiętne, godziny i skróty;
- interpunkcję, akapity i czasy pauz;
- pytania zamknięte i otwarte;
- słowa ostrzegawcze, liczby, jednostki i dawki;
- profile ogólny, medyczny i prawny;
- zakresy UTF-16 po normalizacji;
- mapowanie stylu do dokładnego checkpointu Matcha;
- konwersję segmentu na opcje runtime.

Przed strojeniem produkcyjnym potrzebne są odsłuchy A/B na fizycznych urządzeniach. Należy ocenić naturalność, zrozumiałość, brak gubienia słów, płynność przejść, poprawność akcentu i czas pierwszego dźwięku. Wyniki automatycznych metryk nie zastępują odsłuchu.

## Źródła modelu i runtime

- Polski Matcha-TTS ONNX: https://huggingface.co/hvsr-robotics/tts-pl-matcha-v2
- Alternatywny katalog Matcha-TTS-PL: https://huggingface.co/machinekind/Matcha-TTS-PL
- Polski Piper VITS ONNX: https://huggingface.co/hvsr-robotics/tts-pl-piper-v2
- ONNX Runtime: https://onnxruntime.ai/
- Sherpa-ONNX: https://github.com/k2-fsa/sherpa-onnx
- Narzędzia i fonetyzator modelu: https://github.com/machinekind/tts-pl-playground

## Zakres wdrożenia

Ten etap dodaje analizę prozodii, plan segmentów i kontrakt sterowania. Nie pobiera wag, nie dodaje natywnego runtime'u, nie generuje audio i nie potwierdza jakości na urządzeniu. Kolejny etap powinien dodać demonstrator ONNX i harmonogram odtwarzania z rzeczywistym PCM.


## Uzupełnienie przez polski model językowy

Dodano typowany kontrakt `TtsProsodyLanguageModel`. Lokalny model językowy otrzymuje już znormalizowane frazy i może zwrócić wyłącznie sugestie tempa, zakresu wysokości, stylu, pauzy oraz akcentów. Nie zwraca nowej treści dokumentu, nie może scalać ani dzielić fraz i nie zmienia mapowania źródłowego.

Każda sugestia jest walidowana:
- identyfikator segmentu musi istnieć i nie może się powtarzać;
- `expectedText` musi być identyczny z tekstem aktualnego segmentu;
- pauza mieści się w zakresie 0–1500 ms;
- akcenty muszą leżeć wewnątrz segmentu i nie mogą się nakładać;
- model nie może przyspieszyć ostrzeżenia lub frazy oznaczonej jako wyraźnie artykułowana;
- model nie może skrócić pauzy bazowej.

Jeżeli model lokalny nie jest dostępny albo zwróci niepoprawną odpowiedź, aplikacja powinna użyć deterministycznego planu bazowego. Kontrakt jest gotowy do podłączenia do polskiego LLM, ale sam adapter konkretnego Qwen/LLM i jego uruchomienie nie są częścią tego PR. Implementacja modelu musi pozostać lokalna i bez wysyłania tekstu dokumentów do sieci.
