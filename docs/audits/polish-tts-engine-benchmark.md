<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Audyt i plan porównania polskich silników TTS offline na Androidzie

> Etap: PR #244 — audyt przed wyborem backendu
> Status: dokumentacja i plan pomiarów; brak zatwierdzonego silnika produkcyjnego
> Zakres: polska synteza mowy offline, Android, możliwość wydzielenia biblioteki AAR

## 1. Wniosek wykonawczy

Nie należy budować własnego pełnego analizatora polskiej gramatyki jako warunku uruchomienia TTS. Należy oddzielić:

1. **normalizację tekstu (TN)** — zamianę liczb, dat, jednostek, skrótów i symboli na formy przeznaczone do odczytu;
2. **fonetyzację / konwersję grafem–fonem (G2P)** — reguły wymowy polskich liter i zapisów;
3. **syntezę akustyczną** — wygenerowanie przebiegu audio przez gotowy model i silnik;
4. **odtwarzanie** — porcjowanie audio, AudioTrack, sterowanie i cykl życia.

Backend powinien otrzymywać poprawnie przygotowany tekst i sam odpowiadać za wymowę typowych polskich wyrazów. Własne reguły TN pozostają ograniczone, jawne, testowane i zachowawcze. Gdy kontekst gramatyczny jest niepewny, normalizator zachowuje zapis cyframi zamiast zgadywać.

**Rekomendacja do prototypu:** porównać Piper (polskie modele VITS/ONNX, co najmniej Gosia i Darkman) oraz RHVoice (polski backend Android TTS). Sherpa-ONNX należy ocenić jako alternatywny runtime dla zgodnych modeli, a nie z góry przyjmować, że każdy plik Piper będzie z nim zgodny. eSpeak NG traktować przede wszystkim jako fonetyzator lub awaryjny głos techniczny, nie jako preferowany głos lektorski.

Nie wybrano jeszcze zwycięzcy. Nie pobrano modeli, nie dodano wag do APK/AAR i nie zmieniono zależności aplikacji.

## 2. Kandydaci i stan dowodów

| Kandydat | Co potwierdzono | Ryzyka / warunki |
|---|---|---|
| Piper / Piper VITS | Projekt Piper publikuje polskie modele; głosy są dostarczane jako ONNX z plikiem konfiguracyjnym. Oficjalny projekt Android oparty na Piper opisuje API 26+ i usługę Android TextToSpeech. | Kod silnika Piper jest GPL-3.0-or-later. Licencja głosu jest odrębna i zależy od konkretnej karty MODEL_CARD/danych treningowych. Zgodność konkretnego modelu z wybranym runtime'em i ABI musi być sprawdzona. |
| RHVoice | Oficjalna dokumentacja wymienia język polski, Android oraz integrację z Android TextToSpeech API. Głosy są niewielkie i oparte na syntezie parametrycznej. | Naturalność może być niższa niż w syntezie neuronowej. Licencje silnika, pakietu językowego i każdego głosu należy sprawdzić oddzielnie. |
| Sherpa-ONNX | Obsługuje offline TTS, Android i rodziny modeli VITS/Piper. Oficjalne przykłady pokazują użycie modelu Piper VITS z fonetyzatorem eSpeak NG. | Sama obsługa VITS nie dowodzi zgodności każdego modelu Piper. Należy przetestować dokładny zestaw: model, tokens, espeak-ng-data, wersja runtime'u, ABI i minimalne API. |
| eSpeak NG | Otwarty silnik syntezy i zasoby fonetyczne; może być używany do fonetyzacji w łańcuchu Piper. | Głos jest wyraźnie syntetyczny. Nie jest pierwszym wyborem dla długiego, naturalnego odczytu dokumentów. |
| Android system TTS | Standardowy interfejs TextToSpeech umożliwia wymianę dostawcy głosu bez wiązania UI z konkretnym silnikiem. | Dostępność polskiego głosu i praca offline zależą od silnika zainstalowanego na urządzeniu. Nie może być jedynym gwarantowanym backendem offline. |

### Źródła techniczne do weryfikacji

- Piper — kod i licencja silnika: https://github.com/OHF-Voice/piper1-gpl
- Piper — polityka licencji głosów: https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/LICENSING.md
- Piper — lista głosów i format: https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/VOICES.md
- Przykładowa aplikacja Android Piper (API 26+; projekt odrębny od aplikacji): https://github.com/piper-tts-apps/piper-app-android
- RHVoice — dokumentacja, języki i Android TTS API: https://github.com/RHVoice/RHVoice
- RHVoice — pakiet Android F-Droid i metadane wydania: https://f-droid.org/packages/com.github.olga_yakovleva.rhvoice.android/
- RHVoice — polski głos Natan (CC0): https://github.com/RHVoice/natan-pol
- RHVoice — polski głos Michał (CC0): https://github.com/RHVoice/michal-pol
- RHVoice — polski głos Cezary (CC BY-NC-ND 4.0): https://github.com/RHVoice/cezary-pol
- Sherpa-ONNX — Android i TTS offline: https://github.com/k2-fsa/sherpa-onnx
- Sherpa-ONNX — API TTS i VITS/Piper: https://github.com/k2-fsa/sherpa-onnx/blob/master/sherpa-onnx/c-api/docs/tts.dox
- eSpeak NG: https://github.com/espeak-ng/espeak-ng

Odnośniki są punktami wyjścia do audytu. Nie zastępują przypięcia konkretnego wydania, sum kontrolnych, kart modelu i licencji w dokumentacji wydania aplikacji.

## 3. Bramka licencyjna

Licencję trzeba oceniać na poziomie każdego składnika, a nie tylko nazwy projektu.

Dla każdego silnika i głosu zapisać:
- nazwę, upstream URL, wersję/tag/commit i datę pobrania;
- licencję kodu runtime'u, bibliotek natywnych i narzędzi budowania;
- licencję modelu, korpusu treningowego oraz ewentualnych modeli bazowych;
- autora głosu, wykonawcę nagrania, warunki zgody i wymagane oznaczenia;
- prawo do modyfikacji, komercyjnego użycia i redystrybucji w APK/AAR;
- SHA-256 wszystkich pobranych plików;
- wymagane pliki NOTICE, teksty licencji i wpisy SBOM.

**Piper:** upstream deklaruje GPL-3.0-or-later dla kodu silnika, ale nie udziela automatycznie licencji na każdy model głosu. Karta MODEL_CARD konkretnego głosu jest obowiązkowa. Sam fakt, że plik ONNX jest publicznie dostępny, nie dowodzi prawa do redystrybucji.

**RHVoice:** sprawdzić licencję silnika, pakietu polskiego i wybranego głosu osobno. Przykładowo repozytoria głosów Natan i Michał deklarują CC0, natomiast Cezary CC BY-NC-ND 4.0; ten ostatni nie może być traktowany jak równoważny kandydat do dowolnej redystrybucji. Nie przenosić licencji jednego głosu na pozostałe.

Do czasu zakończenia oceny prawnej i zgodności licencji z dystrybucją aplikacji żaden model nie może zostać włączony do produkcyjnego APK/AAR. W razie niejasności pozostawić model jako opcjonalny import użytkownika lub odrzucić go — po zatwierdzeniu właściwej polityki prawnej.

## 4. Protokół porównania jakości polskiej mowy

Przygotować korpus 200–300 zdań, z identycznym wejściem dla każdego głosu. Korpus ma obejmować:

1. język potoczny i neutralny;
2. tekst urzędowy i administracyjny;
3. tekst medyczny: nazwy narządów, rozpoznania, dawkowanie i jednostki;
4. skróty, inicjały, nazwiska i nazwy własne;
5. wyrazy z ą, ę, ł, ń, ó, ś, ź, ż, ć;
6. liczebniki główne, porządkowe, daty, godziny, zakresy i ułamki;
7. homografy i zdania, w których wymowa zależy od kontekstu;
8. tekst z nawiasami, listami, nagłówkami, tabelami i interpunkcją;
9. długie akapity oraz granice segmentów.

Wyniki odsłuchu oceniać w ślepej próbie, jeśli to możliwe. Co najmniej trzech słuchaczy ocenia:
- poprawność wymowy;
- zrozumiałość;
- naturalność i prozodię;
- akcent wyrazowy i intonację;
- płynność między zdaniami;
- poprawność skrótów, liczb i nazw medycznych.

Dla każdej próbki zapisać: identyfikator tekstu, wersję silnika, identyfikator i licencję głosu, ustawienia syntezy, wynik oceny oraz uwagi. Nie zapisywać danych osobowych ani rzeczywistych danych pacjentów.

### Minimalny zestaw zdań kontrolnych

- „Pacjent przyjmuje 2 tabletki co 8 godzin.”
- „Wynik wynosi 12,5 mg na kilogram masy ciała.”
- „Badanie wykonano 22.12.2026 r. o godzinie 08:22.”
- „W rozpoznaniu uwzględniono niewydolność oddechową i nadciśnienie tętnicze.”
- „Dawkę zmniejszono z 1,5 ml do 0,75 ml.”
- „Proszę skontaktować się z poradnią przy ulicy Łąkowej.”
- „Wartość pH wynosi 7,35, a saturacja 98 procent.”
- „Należy odróżnić miligram, mikrogram, mililitr i milimol.”

Próbki te są testami wymowy i normalizacji, a nie zaleceniami klinicznymi.

## 5. Pomiar techniczny Android

Dla każdego backendu i głosu zmierzyć na tych samych urządzeniach:
- minimalne API i obsługiwane ABI;
- rozmiar runtime'u, modelu i całego pakietu;
- czas inicjalizacji zimnej i ponownej;
- opóźnienie do pierwszego fragmentu audio;
- real-time factor (czas syntezy / czas wypowiedzi);
- szczytowe i stabilne zużycie RAM;
- CPU, temperaturę i zachowanie przy długim odczycie;
- poprawność anulowania, zwalniania pamięci i ponownego uruchomienia;
- jakość audio PCM, częstotliwość próbkowania i brak trzasków przy łączeniu fragmentów.

Testy obowiązkowe:
- API 26 — minimalna wspierana wersja aplikacji;
- co najmniej jedno urządzenie arm64-v8a;
- jeśli wspierane przez projekt — osobna próba armeabi-v7a;
- tryb samolotowy i odłączone Wi-Fi;
- monitorowanie ruchu sieciowego procesu podczas inicjalizacji, syntezy i odtwarzania;
- długi dokument, anulowanie w trakcie syntezy i odtwarzania oraz przejście aplikacji w tło.

Brak urządzenia fizycznego oznacza, że pomiary urządzeniowe pozostają niezaliczone. Emulator nie zastępuje pomiaru temperatury, CPU i zużycia pamięci na telefonie.

## 6. Architektura docelowa

UI i czytnik nie mogą zależeć od klas konkretnego dostawcy. Wymagany jest adapter do wspólnego kontraktu, przykładowo:

- `TtsEngineProvider` — identyfikator, języki, dostępność i możliwości backendu;
- `TtsEngine` — inicjalizacja, synteza, anulowanie i zwalnianie;
- `TtsVoiceDescriptor` — głos, język, autor, licencja i parametry;
- `TtsAudioChunk` — próbki PCM, częstotliwość i granice segmentu;
- `TtsEngineStatus` — stan gotowości, błąd i brak zasobów.

Kolejność przetwarzania:

```text
Dokument / tekst
      |
      v
Ekstrakcja i segmentacja
      |
      v
Ograniczona normalizacja tekstu (TN)
      |
      v
Adapter TtsEngine
      |
      +---- Piper backend
      |
      +---- RHVoice Android TTS backend
      |
      +---- Android system TTS fallback (tylko gdy dostępny offline)
      |
      v
Porcjowane PCM -> AudioTrack
```

eSpeak NG może być zależnością fonetyzatora Piper albo awaryjnym backendem. Nie należy zakładać, że jest zamiennikiem jakościowym neuronowego głosu polskiego.

## 7. Zakres własnego normalizatora

Nie implementować pełnej polskiej gramatyki. W pierwszym etapie zachować jedynie deterministyczne i wysokiej pewności reguły:
- liczby i jednostki w jawnie rozpoznanych kontekstach;
- podstawowe skróty medyczne i urzędowe, jeśli istnieje zatwierdzony słownik;
- podział tekstu i ochronę granic zdań;
- mapowanie wypowiedzianych fragmentów do oryginalnych zakresów UTF-16;
- zachowanie cyfr w przypadkach niejednoznacznych.

Nie zgadywać rodzaju, przypadka, składni ani znaczenia skrótu na podstawie samej końcówki wyrazu. Nie przepisywać dat, godzin, identyfikatorów, numerów dokumentów, adresów ani kodów jak zwykłych liczebników. Dla odczytu klinicznego wymagany jest ekspercki przegląd korpusu i reguł.

## 8. Kryteria decyzji

Wybór backendu następuje dopiero po zebraniu wyników. Proponowane wagi:
- poprawność i zrozumiałość polskiej mowy — 30%;
- naturalność i prozodia — 20%;
- zgodność licencji i prawo do dystrybucji — bramka obowiązkowa, nie punkty;
- zgodność Android API 26 i ABI — bramka obowiązkowa;
- opóźnienie i wydajność — 15%;
- RAM i rozmiar pakietu — 10%;
- łatwość utrzymania, aktualizacji i testowania — 10%;
- integracja z Android TTS API i pracą w tle — 10%;
- działanie offline bez ruchu sieciowego — bramka obowiązkowa.

Wagi służą do porównania technicznego, ale nie mogą kompensować braku praw do dystrybucji, braku obsługi minimalnego API ani niespełnienia warunku offline.

## 9. Kolejne kroki

1. Zakończyć audyt licencji silników i konkretnych polskich głosów.
2. Zbudować minimalny demonstrator RHVoice jako dostawcy Android TTS oraz osobny demonstrator Piper.
3. Sprawdzić Sherpa-ONNX wyłącznie na dokładnych polskich modelach, które przejdą kontrolę formatu i licencji.
4. Wygenerować wspólny korpus audio i przeprowadzić odsłuch porównawczy.
5. Zmierzyć wydajność na API 26 i fizycznym urządzeniu.
6. Opublikować raport z wynikami i dopiero wtedy wybrać backend oraz model.
7. Dopiero po decyzji licencyjnej rozpocząć implementację biblioteki AAR i pakowania głosu.

## 10. Granice tego etapu

Ten PR nie:
- pobiera, kopiuje ani aktywuje wag modeli;
- dodaje binariów lub bibliotek natywnych;
- zmienia minSdk, AGP, Gradle ani globalnych zależności;
- wdraża produkcyjnego silnika TTS;
- deklaruje jakości głosu bez odsłuchu;
- deklaruje zgodności modelu z Sherpa-ONNX bez testu dokładnego artefaktu;
- publikuje APK/AAR ani nie zmienia kluczy podpisujących.

To jest audyt i plan pomiarów. Sukces CI potwierdzi wyłącznie poprawność dokumentacji i repozytorium, a nie jakość syntezy ani zgodność licencji modeli.


## 11. Nowy priorytet: ekspresyjny polski Matcha-TTS w ONNX

Po rozszerzeniu wymagań o płynność, intonację, tempo i style głosu kandydatem wiodącym do prototypu nie jest już wyłącznie Piper VITS. Należy w pierwszej kolejności sprawdzić polski model Matcha-TTS-PL:

- Model: https://huggingface.co/hvsr-robotics/tts-pl-matcha-v2
- Alternatywna publikacja/aktualizacja: https://huggingface.co/machinekind/Matcha-TTS-PL
- Model jest polskojęzyczny, ma grafy ONNX obejmujące model akustyczny i HiFi-GAN oraz 18 tokenów stylu.
- Sterowanie obejmuje trzy zakresy wysokości, trzy tempa i intonację pytania zamkniętego.
- Fonetyzacja wykorzystuje polskie zasoby eSpeak NG i `polish_cleaners`.
- W karcie modelu opisano eksport ONNX z wejściami fonemów, długości, skali i identyfikatora mówcy.

Wniosek: Matcha jest lepiej dopasowany do wymagań sterowania prozodią niż klasyczny Piper. Nie oznacza to jeszcze potwierdzonej zgodności z Android API 26, konkretnego runtime'u ONNX, ABI ani jakości na telefonie. W pierwszej kolejności uruchomić dokładny graf przez ONNX Runtime, a następnie sprawdzić możliwość użycia Sherpa-ONNX. Nie zakładać zgodności tylko na podstawie nazwy architektury.

Piper VITS pozostaje wariantem porównawczym pod kątem rozmiaru i szybkości. RHVoice pozostaje awaryjnym backendem Android TTS. Dla każdego porównać ten sam korpus i wykonać odsłuch A/B.

### Założenie organizacyjne dotyczące licencji

Na etapie technicznego prototypu przyjmujemy, że właściciel projektu pozyska ręcznie potrzebne licencje i zgody. Nie wstrzymujemy prac implementacyjnych z powodu oczekiwania na dokumenty. Zachowujemy identyfikatory modelu, wersję, źródło, pliki atrybucji i metadane licencji. Nie oznacza to, że repozytorium potwierdza prawa do redystrybucji ani że wolno opublikować wagi w APK/AAR przed dostarczeniem odpowiednich dokumentów.
