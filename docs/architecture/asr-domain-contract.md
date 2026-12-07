<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Kontrakt domenowy ASR — etap ASR-01A

## Cel

Zdefiniować niezależny od runtime'u kontrakt rozpoznawania mowy, tak aby można było wymieniać silnik i model bez zmiany UI dyktowania. Etap nie włącza mikrofonu, nie dodaje uprawnień Androida i nie pobiera modelu.

## Format audio

Kontrakt przyjmuje porcje PCM S16LE, mono, 16 kHz. Adapter mikrofonu odpowiada za resampling i przygotowanie ramek. Każda porcja ma monotoniczny znacznik czasu względem początku sesji. Obiekt kopiuje bajty wejściowe i udostępnia wyłącznie kopię, aby producent audio nie mógł zmienić danych już przekazanych do silnika.

Porcja jest ograniczona do jednej sekundy audio. Dłuższe nagranie musi być przekazywane jako wiele porcji. `AsrAudioStreamValidator` sprawdza przed przekazaniem do runtime'u, czy porcje nie nachodzą na siebie, nie przychodzą poza kolejnością i mieszczą się w limicie czasu sesji. Luki czasowe są dozwolone, ponieważ przechwytywanie może zostać przerwane; adapter powinien wtedy jawnie zdecydować, czy sesja ma być kontynuowana.

## Rozdzielenie dyktowania i komend

- `DICTATION` jest trybem domyślnym. Wynik trafia do edytowanego pola tekstowego i nigdy nie jest wykonywany jako komenda.
- `COMMANDS` jest osobnym, jawnie wybranym trybem. Rozpoznany tekst może trafić wyłącznie do osobnego parsera intencji i allowlisty komend.
- Zmiana trybu wymaga widocznego stanu UI. Nie wolno automatycznie przełączać dyktowania w tryb komend na podstawie treści wypowiedzi.
- Działania wysokiego ryzyka wymagają osobnego potwierdzenia po rozpoznaniu intencji.

## Prywatność i lokalność

Domyślny tryb wykonania to `LOCAL_ONLY`. Provider zdalny może być użyty wyłącznie po jawnym zatwierdzeniu przetwarzania zdalnego przez warstwę aplikacji. Adapter nie może logować audio, transkrypcji, fragmentów rozpoznania ani danych medycznych. Brak mikrofonu, odmowa uprawnienia, brak modelu i blokada sieci są odrębnymi błędami.

## Kontrakt

- `AsrRequest` zawiera identyfikator sesji, język BCP-47, tryb dyktowania/komend, lokalność i limit czasu.
- `AsrAudioChunk` zawiera niezmienne bajty PCM i znacznik czasu.
- `AsrEvent` rozróżnia start, wynik częściowy, wynik końcowy, zakończenie i błąd.
- Wynik końcowy może zawierać segmenty słów z przedziałami czasowymi i confidence.
- Confidence jest opcjonalne; wartość nie jest prawdopodobieństwem klinicznym ani miarą prawdziwości wypowiedzi.
- Strumień kończy się zdarzeniem `Completed` albo `Failed`. `cancel(sessionId)` jest bezpieczne dla nieznanej sesji.

## Testy

Testy JVM obejmują domyślny tryb polskiego dyktowania, jawne przełączenie na komendy, walidację języka i limitu czasu, niezmienność bajtów, granice ramek, timestampy, confidence, kolejność segmentów i zakres czasu wypowiedzi. Dodatkowy walidator strumienia sprawdza ciągłość porządku czasowego, odrzuca nakładające się lub spóźnione porcje, dopuszcza jawne luki i nie zmienia stanu po odrzuconej porcji.

## Poza zakresem

- przechwytywanie surowych próbek przez AudioRecord/AudioTrack;
- resampling i echo cancellation;
- Sherpa-ONNX, Vosk, Whisper lub inny runtime;
- pobieranie wag, licencje modelu i aktywacja;
- parser komend i historia transkrypcji.

## Walidacja strumienia audio

`AsrAudioStreamValidator` jest tworzony osobno dla każdej sesji. Czas trwania porcji zaokrągla się w górę do milisekundy, ponieważ znacznik czasu ma rozdzielczość milisekundową, a liczba próbek może kończyć się ułamkiem milisekundy. Walidator nie otwiera mikrofonu, nie zapisuje PCM i nie zastępuje obsługi przerwań Androida. Adapter runtime powinien wywoływać `accept` w kolejności przechwycenia danych i zakończyć sesję przy błędzie walidacji.

## Następny etap

Osobny adapter mikrofonu powinien uzyskać uprawnienie dopiero po akcji użytkownika, obsłużyć przerwanie sesji przez połączenie telefoniczne i utratę audio focus oraz przekazywać PCM bez zapisywania surowego audio. Wybór runtime'u ASR wymaga osobnego audytu licencji kodu, wag, fonetyzatora i testów polskiego korpusu.

Reprezentacja tekstowa częściowego wyniku, końcowego wyniku i segmentu słowa podaje typ oraz granice czasowe. Treść dyktowania pozostaje dostępna w polach domenowych przeznaczonych dla odbiorcy wyniku. Adapter odpowiada za wykluczenie tych pól z telemetrii.

Konstruktor porcji PCM sprawdza czas, rozmiar i kompletność próbek przed skopiowaniem bufora. Górna granica 32 000 bajtów obejmuje pełną sekundę dźwięku mono PCM S16LE przy 16 kHz.

Zakresy słów oraz wyników częściowych i końcowych mieszczą się w maksymalnym czasie sesji (120 sekund). `AsrExecutionPolicyEngine` sprawdza również krótszy limit konkretnego żądania. Dopuszcza wynik kończący się dokładnie na granicy. Jeśli czas wyniku częściowego lub końcowego ją przekroczy, odbiorca otrzymuje błąd `RUNTIME_FAILURE`. Za zgodność czasów z rzeczywiście przekazanym nagraniem odpowiada dostawca.

Wyniki częściowe i końcowe wymagają przynajmniej jednego znaku innego
niż biały. Przy braku rozpoznanej mowy adapter może zakończyć sesję zdarzeniem
`Completed`. Odstępy w rzeczywistym tekście dyktowania pozostają zachowane.

Adapter aplikacji może przekazać silnik przez `AsrExecutionPolicyEngine`.
Przy odbiorze strumienia ta warstwa sprawdza deklarowaną lokalizację dostawcy.
Dla zdalnego silnika i żądania lokalnego zwraca `NETWORK_DISALLOWED` przed
wywołaniem dostawcy i odczytem PCM. Regresja używa fikcyjnego silnika
i syntetycznych próbek. Integracja z ekranem zgody i mikrofonem pozostaje
osobnym etapem.

Podczas dyktowania przez warstwę polityki każda porcja PCM przechodzi przez
osobny dla danej sesji walidator czasu i kolejności. Porcja poza limitem
żądania kończy odczyt błędem `INVALID_AUDIO` przed przekazaniem jej silnikowi.

Zdarzenie dostawcy musi wskazywać sesję, która rozpoczęła dyktowanie.
Przy obcym identyfikatorze adapter zamyka strumień błędem bieżącej sesji.
Odbiorca nie otrzymuje tekstu pochodzącego z innej sesji.

## Dyktowanie w polu roboczym asystenta

Na ekranie głównym wybierz **Asystent**. Pole **Treść robocza** obsługuje zwykłą edycję tekstu. Na urządzeniu z Androidem 12 lub nowszym i dostępną systemową usługą rozpoznawania na urządzeniu można przyznać dostęp do mikrofonu i wybrać **Dyktuj po polsku**. Aplikacja używa `createOnDeviceSpeechRecognizer` z językiem `pl-PL`. Przy braku usługi lub polskiego modelu pozostaje ręczna edycja. [Dokumentacja Androida](https://developer.android.com/reference/android/speech/SpeechRecognizer#createOnDeviceSpeechRecognizer(android.content.Context))

Po rozpoznaniu użytkownik może wstawić tekst w bieżącym zaznaczeniu albo odrzucić propozycję. Tekst pozostaje w pamięci otwartego ekranu. Anulowanie, opuszczenie ekranu, przejście aplikacji w tło lub upływ limitu 60 sekund zwalnia rozpoznawanie. Aplikacja nie uruchamia komend na podstawie treści propozycji.

Test instrumentacyjny `DictationDraftEditorTest` przeprowadza syntetyczne PCM przez kontrolę sesji ASR i testowego dostawcę, następnie sprawdza akceptację, zastąpienie zaznaczenia oraz ręczną korektę w rzeczywistym komponencie Compose. Drugi przypadek sprawdza anulowanie i spóźniony wynik. Systemowy rozpoznawacz zarządza mikrofonem samodzielnie. Ocena jakości nagrań i dostępności języka polskiego wymaga próby na urządzeniu z zainstalowanym modelem.

Przed odczytem audio bramka sprawdza, czy dostawca deklaruje żądany tag językowy. Porównanie pomija wielkość liter i wymaga zgodności całego tagu. Sesję ogranicza krótszy z dwóch limitów czasu, użytkownika i silnika. Ten sam limit obowiązuje dla porcji PCM oraz czasów transkrypcji. Tekst częściowy trafia do odbiorcy tylko wtedy, gdy żądanie go dopuszcza i silnik deklaruje jego obsługę.

Anulowanie dyktowania zwalnia przycisk nagrywania także wtedy, gdy adapter kończy poprzednie żądanie z opóźnieniem. Wynik ani błąd poprzedniej sesji nie może zmienić propozycji lub stanu kolejnego nagrania. Test Compose symuluje dwóch kolejnych odbiorców wyniku bez użycia mikrofonu.

Edytor zachowuje treść po pustym rozpoznaniu i odrzuceniu propozycji. Stan nasłuchiwania i komunikaty o błędach są ogłaszane przez usługi dostępności. Przy zajętym silniku, ograniczeniu liczby żądań lub rozłączeniu lokalnej usługi użytkownik otrzymuje osobną wskazówkę i sam wybiera kolejną próbę.

Pierwsze zdarzenie `Completed` lub `Failed` kończy odbiór zdarzeń dostawcy i pozwala zwolnić jego zasoby. Zwykłe zamknięcie strumienia bez zdarzenia końcowego sygnalizuje `RUNTIME_FAILURE` bieżącej sesji, także przy pustym strumieniu lub samym wyniku częściowym. Anulowanie przez odbiorcę nadal propaguje anulowanie, bez generowania dodatkowego wyniku.
