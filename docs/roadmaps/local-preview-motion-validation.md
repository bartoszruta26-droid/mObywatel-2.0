<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Walidacja animacji lokalnego podglądu — urządzenia i dostępność

Zakres: podgląd wzoru na Androidzie, obsługa ustawień ograniczenia ruchu, cyklu życia i kontrola wydajności UI. Nie jest to procedura potwierdzania autentyczności dokumentów. Używać wyłącznie fikcyjnych próbek bez danych osobowych, numerów dokumentów i znaków instytucjonalnych; nie eksportować ani nie udostępniać danych z rzeczywistych dokumentów.

## Stan odniesienia

- PR: #288, gałąź `fix/credential-preview-motion-stability`.
- Zweryfikowany wynik emulatora dla starszej kombinacji z PR #288: zob. macierz poniżej. Nie jest wynikiem bieżącej gałęzi roboczej.
- Kod do pomiaru: aktualny, zapisany pełny SHA gałęzi po zielonym CI.
- Identyfikator aplikacji testowej: `pl.gov.obywatel.android.prototype`.
- Wyniki urządzenia fizycznego: **NIE WYKONANO**. Testy JVM i emulatora nie są pomiarami CPU/GPU na telefonie.

### Odczyt wyników CI: zgłoszony HEAD a faktyczny checkout

| Zakres | Powiązanie w GitHub Actions | Faktycznie zweryfikowane i granica dowodu |
| --- | --- | --- |
| Starszy PR #288 | Zgłoszony HEAD `c6805f8405928e8c610b846e78faf9f45a3e165f`; [log zadania 144548515500](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/47188839708/job/144548515500), próba 1 z 3 XII 2026 | Krok Checkout zwrócił testowy merge `abfb44048bf78f74cd139c9fd33091d8e8dd7556` z bazą `c534132959d792bdec35960c1122ce509122b79c`. Log Androida 14 pokazuje zakończenie 203 testów modułu aplikacji i powodzenie kroku emulatora. Osobny moduł z 4 testami nie został policzony do wyników aplikacji. Kontrole na sprzęcie i odsłuch TalkBack nie wynikają z tego zadania. |
| Gałąź robocza po PR #288 | Testy JVM na pełnym SHA `1b9e0c3318d6383ec8f09ad19ddcb7dca25075c5`; dla tego SHA nie stwierdzono zadań GitHub Actions | 24 testy JVM filtra ruchu według raportu lokalnego. Brak przypisanego testu emulatora dla tej wersji, niezależnie od wyniku PR #288. |

W przyszłych raportach zapisuj osobno pełny SHA zgłoszenia i pełny SHA z kroku Checkout. Do weryfikacji scenariusza potrzebny jest również wynik konkretnego kroku lub testu, nie tylko status zielonego przebiegu. Nie przypisuj bramki emulatora późniejszej zmianie na podstawie wspólnego przodka. Testy na fizycznym urządzeniu i odsłuch TalkBack mają osobne pola, również gdy emulator zaliczył testy UI.

## 1. Przygotowanie

1. Wybierz urządzenie testowe, a nie urządzenie zawierające wrażliwe dane.
2. Zanotuj: SHA APK, rodzaj kompilacji, model, wersję Androida, RAM, częstotliwość odświeżania, stan zasilania i temperaturę, ustawienie animator_duration_scale.
3. Wyłącz inne aplikacje zakłócające pomiar; nie zmieniaj ustawień urządzenia niezwiązanych z testem. Nie obniżaj zabezpieczeń urządzenia.
4. Wybierz tę samą fikcyjną próbkę w całym eksperymencie. Sprawdź widoczność napisu WZÓR / podgląd lokalny.
5. Oddziel pomiary czasu klatek od pomiarów debuggera. Rozgrzej aplikację 10 sekund przed każdą próbą; wykonaj trzy próby po 60 sekund dla każdego scenariusza.

## 2. Scenariusze akceptacyjne

| ID kolejki PR | Scenariusz | Warunek akceptacji | Dowód |
| --- | --- | --- | --- |
| 07 | Fizyczna zmiana obrotu urządzenia | Po obrocie ekran działa, a ustawienia podglądu pozostają dostępne; brak skoku do nieprawidłowej pozycji po ponownej kalibracji | ręczny test i opis urządzenia |
| 08 | Czujnik dostępny / niedostępny | Czytelny stan sterowania, brak awarii i niezamierzonego ruchu | urządzenie z czujnikiem oraz wariant bez czujnika |
| 11 | Ekran do tła i z powrotem | W tle brak aktywnej pętli ruchu; po powrocie stan zgodny z ustawieniami systemu | ślad System Trace + obserwacja UI |
| 12 | Zmiana dwóch fikcyjnych próbek | Nowa próbka zaczyna w neutralnym stanie; brak przeniesienia poprzedniego pochylenia | 10 przełączeń i test UI |
| 13 | Spójność pary osi | Testy Snapshot potwierdzają spójną aktualizację pary; ocena czasu klatki pozostaje osobnym pomiarem | testy instrumentalne |
| 14 | Nieruchomy podgląd | Raport CPU, pamięci i klatek dla trybu statycznego i aktywnego bez poruszania urządzeniem | trzy pomiary na wariant |
| 15 | Słabsze urządzenie | Brak awarii i OOM; zapis rzeczywistej płynności oraz obciążenia, bez deklarowania niezmierzonych FPS | Android Studio System Trace / Perfetto |
| 16 | Długa sesja | 30 min testu UI z kontrolą błędów i pamięci; model 90 000 próbek jest jedynie uzupełnieniem | ślad i pomiary w 0, 10, 20, 30 min |
| 17 | Rekompozycje | Porównać liczbę rekompozycji w trybie statycznym i aktywnym przy tej samej próbce; nie wyciągać z tego samego liczbowych wniosków o FPS | Layout Inspector, osobna sesja debug |
| 18 | TalkBack | Przycisk ogłasza stan i akcję; komunikaty nie zagłuszają ciągłym powtarzaniem; oznaczenie WZÓR jest czytelne | ręczny odsłuch, test semantyki |
| 19 | Wyłączenie animacji w systemie | Ruch i odtwarzanie GIF zatrzymane; przywrócenie ustawienia nie uruchamia ruchu samoczynnie | ręczna zmiana systemowa i testy |
| 20 | Duża czcionka | Przycisk, status i oznaczenie wzoru czytelne przy 200% fontScale; brak przycięcia istotnego tekstu | test UI i urządzenie |
| 21 | Układ pionowy i poziomy podglądu | Oba układy dostępne, stałe oznaczenie lokalnego podglądu obecne | testy fikcyjnej próbki |
| 22 | Motyw i okno | Zmiana motywu oraz rozmiaru okna bez utraty dostępności przycisku i oznaczenia wzoru | testy komponentów + rzeczywisty resize |

### Próba graniczna: pochylenie bliskie pionu

- W testach podstaw syntetyczną próbkę o normie bliskiej jedności i przejdź kolejno przez cztery mapowania ekranu. Po normalizacji i przeliczeniu kąty muszą być skończone. Nie wykorzystuj danych dokumentów ani nagrań z czujnika użytkownika.
- W ręcznej próbie z fikcyjną kartą powoli przechyl telefon do prawie pionowej pozycji i wróć, osobno w pionowej i poziomej orientacji ekranu. Oceń ciągłość ruchu, brak zatrzymania na starej pozycji i czytelność stałego oznaczenia wzoru. Powtórz po przejściu aplikacji do tła oraz przy systemowym wyłączeniu animacji.
- Wynik syntetycznej próby JVM nie zastępuje testu Androida. Nie oznaczaj akceptacji scenariusza urządzeniowego bez rzeczywistej obserwacji i zapisu modelu, wersji systemu oraz pełnego SHA. Test `PreviewDisplayRotationInstrumentedTest` używa funkcji Androida, ale nie odtwarza zachowania fizycznego czujnika.


### Próba graniczna: nieaktualna próbka przy wznowieniu

- Podgląd zaczyna nową kalibrację dopiero od próbki odczytanej w bieżącym wznowieniu. Porównanie czasu `SensorEvent.timestamp` z `elapsedRealtimeNanos()` ma wspólną podstawę zegara zgodnie z [dokumentacją Androida](https://developer.android.com/reference/android/hardware/SensorEvent#timestamp). W syntetycznej próbie prześlij najpierw znaczniki sprzed startu, potem poprawny znacznik na granicy i stabilne powtórzenie pozycji. Oczekuj odrzucenia starszych próbek i neutralnego pierwszego wyniku.
- Na autoryzowanym urządzeniu, z aktywnym ruchem i fikcyjną próbką, przechyl telefon, przenieś aplikację do tła, obróć urządzenie w tle, ustabilizuj chwyt i wróć na ekran podglądu. Przy nieruchomym telefonie karta nie powinna wykonać skoku od położenia sprzed wznowienia; ruch ma reagować na kolejne rzeczywiste przechylenie. Powtórz w obu orientacjach. Zapisz SHA, urządzenie, wersję systemu i to, czy zaobserwowano skok.
- Próba JVM z tysiącem wznowień sprawdza regułę przyjęcia próbek i kalibrację modelu. Nie jest pomiarem fizycznej kolejki czujnika, płynności ani opóźnienia na Androidzie.

### Próba graniczna: zdublowane i nieprawidłowe ramki podczas ruchu

- Filtr nie przekazuje do UI próbek o powtórzonym lub malejącym czasie ani nieskończonych kątach. Wystąpienie takiej próbki nie kalibruje ponownie podglądu i nie przesuwa zegara filtra. Prawidłowa zmiana orientacji ekranu nadal ustawia położenie neutralne.
- Test JVM porównuje pozycję z uporządkowanym strumieniem 6 000 prawidłowych próbek przy wszystkich czterech mapowaniach ekranu. Do drugiego strumienia dodaje 18 000 próbek odrzuconych. Porównanie dotyczy wyników modelu dla każdej przyjętej próbki, nie czasu klatek, dostaw czujnika ani zachowania fizycznego telefonu.

### Próba graniczna: rejestracja czujnika przed pierwszą dobrą próbką

- [Android opisuje sukces rejestracji jako włączenie obsługi czujnika](https://developer.android.com/reference/android/hardware/SensorManager.html), a nie potwierdzenie, że podgląd dostał już świeże dane. Dla aktywowanego podglądu sprawdź trzy odrębne wyniki: brak obsługi daje „Podgląd bez czujnika ruchu”; udana rejestracja bez przyjętej próbki daje „Oczekiwanie na dane czujnika ruchu”; pierwsza przyjęta próbka usuwa komunikat oczekiwania, nawet jeśli jeszcze nie zmienia położenia podglądu.
- Użyj wyłącznie powłoki z fikcyjną lokalną próbką. Test modułu obejmuje początek, błędną i spóźnioną próbkę, pierwszą prawidłową próbkę, duplikat startu, odmowę rejestracji oraz odnowienie po wznowieniu. Nie zakładaj, że ten test mówi, jak szybko rzeczywiste urządzenie zaczyna wysyłać zdarzenia.
- W teście widoku sprawdź, że wyłączenie animacji w ustawieniach systemu ma pierwszeństwo i nie ujawnia starego stanu oczekiwania. Na uprawnionym urządzeniu sprawdź też z TalkBack, czy krótki stan oczekiwania nie przerywa komunikatu o naciśnięciu przycisku. Brak sprzętu oznacza niewykonane zadanie, nie zaliczenie.

## 3. Pomiary

Na komputerze z zainstalowanymi Android Platform Tools, po podłączeniu autoryzowanego urządzenia testowego:

```sh
PKG=pl.gov.obywatel.android.prototype
adb devices
adb shell getprop ro.build.version.release
adb shell settings get global animator_duration_scale
adb shell dumpsys gfxinfo "$PKG" reset
# Wykonaj jeden scenariusz przez ustalony czas.
adb shell dumpsys gfxinfo "$PKG" framestats > frames.txt
adb shell dumpsys meminfo "$PKG" > memory.txt
adb shell dumpsys cpuinfo > cpu-snapshot.txt
```

Powtórzyć dla każdej próby, zapisując osobny katalog wynikowy. Nie włączać śledzenia klawiatury, zrzutów prywatnych ekranów ani eksportu rzeczywistych dokumentów. Nie wysyłać pełnych logów zawierających dane osobowe do repozytorium.

- Czas klatek: raportować liczbę klatek, percentyle p50/p90/p95/p99 i jank zgodnie z narzędziem; uwzględniać częstotliwość odświeżania. Nie interpretować liczby klatek nieruchomego UI jako FPS animacji.
- CPU: pojedynczy wynik dumpsys cpuinfo jest migawką, nie średnią z całego testu. Do średnich i rozkładów użyć śladu System Trace/Perfetto, w identycznych warunkach.
- GPU: użyć dostępnych na danym urządzeniu danych FrameTimeline, Android GPU Inspector lub liczników producenta. Jeżeli liczników nie ma, oznaczyć GPU jako **brak pomiaru**; nie wyliczać obciążenia GPU z czasu klatek.
- Pamięć: porównać PSS w kolejnych punktach pomiaru; narastanie pamięci wymaga dalszego badania, samo w sobie nie dowodzi wycieku.
- Rekompozycje: osobny przebieg z Layout Inspector; narzędzie wpływa na wydajność i nie może zastąpić pomiaru bez debuggera.

Dokumentacja narzędzi: [Android System Trace](https://developer.android.com/studio/profile/system-trace), [Layout Inspector](https://developer.android.com/studio/debug/layout-inspector), [Perfetto](https://perfetto.dev/docs/).

## 4. Szablon raportu — nieuzupełnione dane

| Pole | Wynik |
| --- | --- |
| Pełny SHA / typ APK | do uzupełnienia |
| Urządzenie / Android / odświeżanie | do uzupełnienia |
| Scenariusz / próba / czas | do uzupełnienia |
| p50/p95/p99 / jank | brak pomiaru |
| CPU / GPU | brak pomiaru |
| PSS na początku i końcu | brak pomiaru |
| Rekompozycje | brak pomiaru |
| TalkBack / duża czcionka / obrót | do weryfikacji |
| Błędy, ANR, OOM | do weryfikacji |
| Ostateczna decyzja | wstrzymana do uzyskania dowodów |



### Dodatkowa próba na gałęzi odrębnej od PR #288: świeżość próbek

Punkt odniesienia: [`a9ea4ebaaf138cd5fc09663106e0683a542d302c`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/a9ea4ebaaf138cd5fc09663106e0683a542d302c), gałąź `sync/autopilot-preview-neutral-settle`. PR #288 nie zawiera tych zmian. Próba dotyczy tylko lokalnego ruchu na fikcyjnej karcie; nie używać dokumentów osobistych, ich metadanych i oznaczeń instytucjonalnych.

| Przypadek | Warunek akceptacji | Rodzaj dowodu |
| --- | --- | --- |
| Próbka nieaktualna przy starcie | Próbka starsza niż 500 ms nie rozpoczyna kalibracji; w granicy 500 ms poprawna próbka nie jest odrzucana tylko z powodu wieku | Test sesji na syntetycznych stemplach czasu |
| Starsze próbki docierają w kolejności podczas ruchu | Nie publikują nowych wartości i nie przesuwają granicy 2 s od ostatniej zaakceptowanej próbki; nie wydłużają stanu pozornego ruchu | Test sesji i symulowana kolejka |
| Po rzeczywistym zatrzymaniu dopływu i jego powrocie | Dla faktycznego przypadku sprawdzić, czy podgląd wraca do neutralnego stanu, a po świeżej próbce nie skacze do starej wartości. Słuchowo sprawdzić, czy komunikat o przerwie nie jest powtarzany po każdej próbce. | Wymaga urządzenia lub kontrolowanego symulatora; nie wywoływać sztucznego obciążenia na urządzeniu używanym do pracy |
| Wyjście i powrót ze zmienionym ustawieniem dostępności | Ustalenie urządzenia o braku animacji zostaje zachowane; bez ruchu na ekranie w tle i bez przeniesienia poprzedniego przechyłu | Ręczny test na Androidzie, bez wprowadzania danych osobowych |

Sprawdzono 119 testów reguł i sesji na JVM oraz 3 dodatkowe próby z zastępczą kolejką zdarzeń w warunkach lokalnych. Progi dotyczą wyłącznie sterowania podglądem. Nie zmierzono typowych opóźnień na urządzeniach, płynności rzeczywistej klatki ani jakości odczytu TalkBack. Na sprzęcie odnotuj najpierw rzeczywisty przypadek i widoczną reakcję, nie odtwarzaj dokładnych 500 ms ręcznie i nie myl sięgnięcia do ustawień z pomiarem czujnika. Wznowienie z tła i blokada ruchu powinny mieć własne, niezależne wyniki.


### Dodatkowa próba: komunikat po powrocie danych czujnika

Zmiana na gałęzi roboczej: [`c9f9458b5c1edff7b90184dc42760441168787bd`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/c9f9458b5c1edff7b90184dc42760441168787bd). Dotyczy wyłącznie warstwy tekstowej i dostępności neutralnego, lokalnego podglądu. Po wcześniej pokazanym opóźnieniu lub przerwie komunikat zmienia się na „Czujnik ruchu przesyła dane”. Przy zwykłym starcie krótki stan oczekiwania pozostaje bez automatycznego ogłaszania, a pierwsza świeża próbka po normalnym starcie nie wyświetla komunikatu o powrocie.

| Próba na syntetycznym wejściu | Oczekiwanie w aplikacji | Weryfikacja |
| --- | --- | --- |
| Oczekiwanie → normalny dopływ | Brak komunikatu o odzyskaniu; brak wymuszonej zapowiedzi oczekiwania | Reguła JVM; na urządzeniu sprawdzić również TalkBack |
| Opóźnienie pierwszej próbki → dopływ | Widoczne ostrzeżenie zostaje zastąpione komunikatem o dopływie, na tym samym węźle semantyki z trybem `Polite` | Zastępczy test warstwy sterowania i test instrumentacyjny zapisany, ale **nieuruchomiony** |
| Przerwa → dopływ → wiele kolejnych odczytów | Jeden nowy komunikat, bez przełączania na każdej próbce. Powtórna przerwa ma nowy odczytywalny komunikat | JVM: 3000 powtórzeń dla każdej z dwóch dróg; test odsłuchu nadal potrzebny |
| Wyłączenie ruchu albo systemowy zakaz po przerwie | Brak starego komunikatu; systemowe wyłączenie ma pierwszeństwo. Ponowne włączenie bez nowej przerwy nie uruchamia odziedziczonego ogłoszenia | Reguła JVM i zastępczy test warstwy sterowania |
| Wyjście z podglądu lub odtworzenie od neutralnego stanu | Nowa lokalna sesja nie dziedziczy ostatniego ogłoszenia z poprzedniego widoku | Reguła JVM przy stanie nieaktywnym; faktyczne odtworzenie widoku do sprawdzenia na Androidzie |

**Test docelowy:** na autoryzowanym urządzeniu lub emulatorze uruchom w pierwszej kolejności `PreviewMotionControlsTest`. Następnie włącz TalkBack i sprawdź brzmienie i kolejność w scenariuszu testowym bez prawdziwych dokumentów, zaczynając od cichego zwykłego startu. Po ostrzeżeniu sprawdź, czy po powrocie danych słychać pojedynczą aktualizację, czy może TalkBack jedynie odczytuje ją po przejściu fokusem. Odnotuj oba wyniki oddzielnie. Porównaj stan przy włączonym i wyłączonym ograniczeniu animacji, z większą czcionką i w obu orientacjach (bez zapisywania wyglądu dokumentu). Przed tą próbą ustawienia ruchu nie mogą być oceniane jako zaliczone; bez odtworzenia serii danych oznacz próbę jako nieprzeprowadzoną.

Lokalne porównanie: dwa testy zastępcze odtworzyły brak komunikatu na poprzednim SHA, po zmianie zaliczono 125 testów JVM i oba testy zastępcze. Test zastępczy uruchamia kod komponentu na uproszczonym modelu Compose, nie emulator Androida. Nie potwierdza węzła semantycznego, zachowania czytnika, wydajności lub animacji podczas realnego renderowania. Sesji czujników, progów czasowych, danych podglądu ani eksportu nie zmieniono.

### Próba łączona: TalkBack, zmiana preferencji i powrót z tła

Punkt odniesienia testu modelu: [`4f3675d`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/4f3675ddeee85598c2bf065df634346ddc1f827c). Na tym stanie 65 testów JVM przeszło, w tym 120 cykli połączenia ograniczenia ruchu z pauzą, wznowieniem i odrzuceniem starej próbki. Żaden z tych wyników nie potwierdza odczytu przez TalkBack. Na urządzeniu użyj wyłącznie neutralnej próbki QA i autoryzowanego środowiska; zapisz pełny SHA faktycznie uruchomionej wersji.

Wykonaj dwa przebiegi w tej samej orientacji początkowej. W A pozostaw ustawienie ruchu bez zmian, w B włącz ograniczenie animacji w tle. W obu przypadkach dopiero po wejściu ponownie w widok przesuń fokus do kontrolki ruchu. Pozwala to odróżnić ogłoszenie automatyczne od odczytu przy przejściu fokusem. Następnie obróć ekran i ponownie odczytaj kontrolkę. Przywróć ustawienia urządzenia po próbie. Jeżeli nie da się bezpiecznie uzyskać danej kombinacji ustawień lub kolejności zdarzeń, wpisz „niewykonane”, nie „zaliczone”.

| Punkt kontrolny | A: ustawienie bez zmian | B: ograniczenie włączone w tle |
| --- | --- | --- |
| Po powrocie, przed przesunięciem fokusu | Brak skoku do dawnej pozycji i nieuzasadnionego komunikatu o odzyskaniu sygnału. | Widok pozostaje statyczny; nie odczytuje komunikatu o aktywnym ruchu ze starej sesji. |
| Po przejściu fokusem do kontrolki | Odczytany stan odpowiada rzeczywistej opcji. | Odczytany stan odpowiada nowemu ograniczeniu, nie temu sprzed pauzy. |
| Po obrocie ekranu | Da się odnaleźć kontrolkę w zwykłej kolejności fokusu. | Kontrolka nadal dostępna, a sam obrót nie włącza animacji. |

**Zapis:** oznacz każdy punkt oddzielnie: zaliczony, niezaliczony lub niewykonany. Dla niezgodności odnotuj, czy dotyczyła widocznego ruchu, spontanicznego ogłoszenia, odczytu po fokusie czy dostępności kontrolki. Brak automatycznej zapowiedzi nie stanowi sam w sobie błędu, jeżeli właściwy stan jest odczytywalny po fokusie i nie oczekiwano zapowiedzi. Nie zapisuj nagrań innych ekranów ani identyfikatorów urządzeń. Metodę rozdzielenia badań ręcznych i narzędziowych wspiera [dokumentacja testowania dostępności Androida](https://developer.android.com/guide/topics/ui/accessibility/testing).

## 5. Bramka końcowa

Nie scalać kodu na podstawie samego kompilatora, zielonego lint lub symulacji czystej reguły. Wymagać aktualnego pełnego SHA, pomyślnych kroków JVM i emulatora, przeglądu diff oraz rzeczywistych pomiarów dla twierdzeń o wydajności na sprzęcie. Brak sprzętu oznacza otwarte zadanie, nie pomiar zerowy ani zaliczenie.
