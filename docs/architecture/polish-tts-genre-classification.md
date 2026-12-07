<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Rozpoznawanie gatunku i rejestru tekstu w polskim TTS

## Cel

Silnik TTS powinien rozpoznawać nie tylko język, interpunkcję i profil techniczny dokumentu, lecz także jego charakter komunikacyjny. Ten sam głos wymaga innego prowadzenia w modlitwie, dramacie, komunikacie państwowym, wykładzie, instrukcji medycznej, wiadomościach i tekście rozrywkowym.

Klasyfikacja jest wieloetykietowa. Dokument może być równocześnie teologiczny i liturgiczny, państwowy i prawny albo poetycki i teatralny. Nie wolno wymuszać jednej kategorii, gdy tekst ma kilka uzasadnionych funkcji.

## Wymiary klasyfikacji

### Gatunek / funkcja tekstu

- teologiczny;
- liturgiczny;
- teatralny / dramatyczny;
- zapowiedź sceniczna / konferansjerska;
- państwowy / oficjalny;
- prawny / normatywny;
- edukacyjny / dydaktyczny;
- medyczny / kliniczny;
- dziennikarski / informacyjny;
- rozrywkowy / kabaretowy;
- konwersacyjny;
- poetycki.

Lista jest rozszerzalna. W kolejnych iteracjach można dodać np. reklamowy, naukowy, dokumentalny, sportowy, audiobookowy, kaznodziejski, narracyjny i korespondencyjny.

### Rejestr językowy

- sakralny;
- formalny;
- uroczysty;
- dydaktyczny;
- techniczny;
- narracyjny;
- nieformalny;
- neutralny.

### Sposób wykonania głosowego

- reverent / pełen szacunku: spokojny, oszczędny, wyraźny;
- solemn / podniosły: wolniejsze frazy, dłuższe pauzy, stabilna intonacja;
- declamatory / deklamacyjny: wyraźna artykulacja, większa dynamika fraz i kontrolowane akcenty;
- announcer / konferansjerski: czytelne zapowiedzi, wyraźne granice segmentów;
- authoritative / urzędowy: stabilny, równy, rzeczowy;
- instructional / dydaktyczny: tempo ułatwiające przyswajanie treści i podkreślenie pojęć;
- clinical_clear / klinicznie czytelny: spokojny, precyzyjny, wolniejszy przy liczbach i dawkach;
- news_reading / informacyjny: neutralny, klarowny, bez nadmiernej dramaturgii;
- storytelling / narracyjny: naturalne prowadzenie opowieści;
- lively / żywy: większa zmienność rytmu, bez automatycznego krzyku;
- conversational / konwersacyjny;
- neutralny.

Nazwy opisują docelowy sposób wykonania, nie deklarują, że każdy model ma techniczne możliwości jego pełnej realizacji. Adapter musi respektować rzeczywiste możliwości głosu i modelu.

## Architektura

`TtsTextGenreClassifier` to deterministyczny, lokalny klasyfikator pierwszego etapu. Zwraca:
- uporządkowaną listę etykiet i wyników punktowych;
- gatunek wiodący;
- rejestr;
- tryb wykonania;
- istniejący profil prozodii;
- szacowaną pewność;
- flagę potrzeby potwierdzenia przez człowieka.

Wynik nie zmienia tekstu i nie ingeruje w jego mapowanie UTF-16. Profil prozodii jest wejściem do istniejącego `TtsProsodyAnalyzer`. Gdy pewność jest niska albo brak rozpoznanej kategorii, należy użyć zachowawczego trybu neutralnego i pozostawić możliwość ręcznego wyboru.

## Reguły bezpieczeństwa i jakości

1. Klasyfikacja działa lokalnie i nie wysyła treści dokumentów do sieci.
2. Nie wolno wyciągać wniosków o przekonaniach autora lub odbiorcy; klasyfikowany jest wyłącznie charakter dostarczonego tekstu.
3. Gatunek i rejestr nie są emocją. Tekst teologiczny nie musi być automatycznie podniosły, a tekst teatralny nie zawsze jest dramatyczny.
4. Nie wolno nadawać komunikatom państwowym, prawnym i medycznym sztucznej perswazji, grozy ani triumfalizmu.
5. Tekst sceniczny może zawierać dialogi wielu postaci. Rozpoznawanie mówców i przypisywanie głosów to osobny etap, nie należy go pozorować na podstawie samej klasyfikacji gatunku.
6. W przypadku tekstów mieszanych klasyfikacja może się zmieniać lokalnie między rozdziałami lub segmentami. Wersja początkowa klasyfikuje cały tekst; klasyfikacja sekcyjna jest dalszym krokiem.
7. W interfejsie użytkownik powinien móc zobaczyć rozpoznane etykiety, zmienić je i wybrać styl ręcznie.
8. Deterministyczne reguły są punktem wyjścia, nie pełnym rozumieniem semantycznym. Docelowo lokalny model językowy może zaproponować etykiety, ale wynik musi przejść walidację i nie może nadpisywać tekstu.

## Plan rozwoju

1. Rozszerzyć słowniki i testy o gatunki mieszane oraz teksty wielorozdziałowe.
2. Dodać klasyfikację na poziomie nagłówków, sekcji i dialogów.
3. Dodać ręczny wybór gatunku i sposobu wykonania w ustawieniach czytnika.
4. Zdefiniować mapowanie stylów na możliwości konkretnego backendu TTS.
5. Po wyborze modelu ekspresyjnego dodać testy odsłuchowe i porównawcze.
6. Dopiero po uzyskaniu modelu z odpowiednimi danymi treningowymi wdrażać ekspresję emocjonalną i wielogłosową interpretację postaci.

## Testy

Testy jednostkowe powinny pokrywać:
- teksty teologiczne i liturgiczne;
- dramat, didaskalia i dialogi;
- zapowiedzi sceniczne;
- komunikaty państwowe i akty prawne;
- materiały edukacyjne i medyczne;
- teksty informacyjne, rozrywkowe i konwersacyjne;
- teksty mieszane, niską pewność i brak trafień;
- stabilne sortowanie wyników i ograniczenie confidence do przedziału 0–1.

## Ograniczenia obecnej implementacji

Pierwsza wersja korzysta z jawnych wzorców leksykalnych. Nie analizuje jeszcze całej semantyki, ironii, intencji, emocji, struktury dialogowej ani zmian gatunku wewnątrz dokumentu. W szczególności nie wybiera automatycznie różnych głosów aktorskich dla postaci. Są to osobne, późniejsze zadania.
