<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Zadanie: Pracownia grafiki AI, logo, animacji GIF/APNG i znaków wodnych

> Status: **Do wykonania — odzyskana specyfikacja z PR #219; stan implementacji i licencje wymagają ponownej weryfikacji.**
>
> Granica zastosowania: pracownia służy do własnych projektów graficznych oraz jawnie oznaczonych kopii, prototypów i materiałów roboczych. Nie służy do imitowania zabezpieczeń, pieczęci ani poświadczeń urzędowych w celu przedstawienia ich jako autentycznych.
> Platforma docelowa: Android
> Przetwarzanie: lokalne, gdy zasoby urządzenia i model na to pozwalają; opcjonalnie wskazany przez użytkownika serwer/komputer z modelem
> Zasada: wymienne modele, jawne licencje, edycja niedestrukcyjna i kontrola użytkownika

## 1. Cel i zakres

Dodać do mObywatel-2.0 pracownię graficzną umożliwiającą:

1. projektowanie i generowanie logo z pomocą asystenta LLM oraz modeli generowania obrazu;
2. tworzenie i edycję grafiki wektorowej i rastrowej;
3. generowanie animacji z tekstu, obrazu lub zestawu klatek oraz eksport do GIF i APNG;
4. projektowanie rozbudowanych, wielowarstwowych znaków wodnych;
5. nakładanie znaków wodnych na pojedyncze pliki i partie dokumentów/obrazów;
6. zapisywanie projektów, szablonów, wariantów i historii operacji.

Nie utożsamiać LLM z modelem generowania obrazu. LLM przygotowuje brief, koncepcję, warianty, prompty i strukturę projektu; model obrazowy generuje lub przekształca grafikę; edytor wektorowy/rastrowy zapewnia precyzyjną, ręczną korektę i eksport.

## 2. Architektura modeli — katalog i wymienność

Zintegrować pracownię z ogólnym menedżerem modeli aplikacji, ale prowadzić osobne typy i profile modeli:

- **LLM** — koncepcja logo, nazewnictwo, symbolika, brief, warianty, prompty, opisy i pomoc w edycji;
- **text-to-image / image-to-image** — generowanie i modyfikowanie obrazów;
- **text-to-video / image-to-video / animation** — generowanie sekwencji ruchu lub klatek;
- **interpolacja klatek** — zwiększanie płynności i liczby klatek;
- **narzędzia deterministyczne** — SVG, rasteryzacja, kompozycja warstw, GIF/APNG, optymalizacja i znaki wodne.

Katalog modeli ma prezentować: nazwę i wersję, autora, repozytorium i źródło wag, licencję kodu oraz osobno licencję wag, rozmiar, wymagania RAM/VRAM, obsługiwane rozdzielczości i zadania, języki, wymagany runtime, sumę SHA-256, ograniczenia i status weryfikacji.

Użytkownik może wybrać, zainstalować, przełączyć, odłączyć lub usunąć model. Aktualizacja aplikacji nie może usuwać modeli użytkownika. Import/pobieranie musi być wznawialne, a aktywacja modelu następuje dopiero po weryfikacji integralności, zgodności i licencji.

### Kandydaci do audytu — nie są jeszcze zatwierdzeniem do dystrybucji

- [Qwen](https://github.com/QwenLM) — rodzina LLM do opracowania briefów, koncepcji i promptów; dobrać konkretny wariant do urządzenia/runtime.
- [ComfyUI](https://github.com/Comfy-Org/ComfyUI) — kandydat na opcjonalny silnik przepływów generowania grafiki i animacji, przede wszystkim na komputerze/serwerze; sprawdzić możliwość bezpiecznej integracji API.
- [AnimateDiff](https://github.com/guoyww/AnimateDiff) i [ComfyUI-AnimateDiff-Evolved](https://github.com/Kosinkadink/ComfyUI-AnimateDiff-Evolved) — kandydaci do animowania obrazów/klatek.
- [LTX-Video](https://github.com/Lightricks/LTX-Video) — kandydat text/image-to-video; zweryfikować wymagania sprzętowe i warunki licencji konkretnego checkpointu.
- [HunyuanVideo](https://github.com/Tencent-Hunyuan/HunyuanVideo) — kandydat do generowania wideo; sprawdzić licencję modelu, wymagania i możliwość użycia w danym środowisku.
- [RIFE](https://github.com/hzwer/ECCV2022-RIFE) — kandydat do interpolacji klatek; osobno sprawdzić licencję kodu i wag.
- [UPNG.js](https://github.com/photopea/UPNG.js) — kandydat do kodowania/dekodowania APNG; ocenić licencję, wydajność i integrację.
- [ComfyUI](https://github.com/Comfy-Org/ComfyUI) oraz biblioteki obrazu/animacji — nie zastępują lokalnego, deterministycznego kodera GIF/APNG.

Modele FLUX, Stable Diffusion/SDXL i inne rodziny obrazowe mogą być ocenione w kolejnej iteracji. Nie zakładać, że nazwa repozytorium kodu daje prawo do redystrybucji wag. Dla każdego checkpointu należy odczytać jego własną kartę modelu i licencję.

## 3. Projektowanie logo z AI

### 3.1 Brief i koncepcja

Formularz/rozmowa z asystentem ma zbierać: nazwę, skrót, branżę, odbiorców, wartości, przeznaczenie, preferowany styl, kolory, symbole dozwolone i wykluczone, język napisu, warianty jasny/ciemny oraz ograniczenia prawne i identyfikacyjne.

LLM generuje:
- uporządkowany brief;
- kilka odmiennych kierunków koncepcyjnych;
- opis symboliki i kompozycji;
- prompty dla wybranego modelu graficznego;
- propozycje palet kolorów i typografii;
- warianty poziome, pionowe, sygnet, logotyp, wersję monochromatyczną i negatywową.

Użytkownik zatwierdza brief i wybiera wariant przed dalszym generowaniem. AI nie może automatycznie przypisywać logo statusu oficjalnego znaku ani deklarować jego unikalności lub ochrony prawnej.

### 3.2 Edycja i formaty

- Edytowalny projekt warstwowy: tekst, kształty, ścieżki, obrazy, maski i tło.
- SVG jako preferowany format źródłowy dla logo wektorowego.
- Eksport PNG z przezroczystością, JPG/WebP oraz PDF do druku.
- Rozmiary i pola ochronne dla ikon aplikacji, dokumentów, pieczęci, nagłówków i mediów społecznościowych.
- Narzędzia: krzywe Béziera, wyrównywanie, siatka, prowadnice, przyciąganie, grupowanie, blokowanie, cofanie/ponawianie, palety, próbnik koloru i podgląd na różnych tłach.
- Kontrola poprawności SVG i bezpieczne oczyszczanie importowanych plików; nie wykonywać skryptów ani zewnętrznych odwołań osadzonych w SVG.
- Warianty i eksporty muszą zachowywać powiązanie z projektem źródłowym.

## 4. Generowanie animacji GIF i APNG

### 4.1 Wejścia

- tekstowy opis sceny i ruchu;
- pojedynczy obraz jako klatka bazowa;
- zestaw obrazów/klatek;
- klatki wygenerowane przez model obrazowy lub wideo;
- istniejący GIF/APNG/wideo do konwersji lub edycji.

### 4.2 Edytor osi czasu

- podgląd klatek i osi czasu;
- czas trwania każdej klatki, liczba klatek na sekundę i kolejność;
- ustawienie początku/końca pętli, liczby powtórzeń lub animacji bez końca;
- przycinanie, zmiana rozmiaru, kadrowanie, obrót, pozycjonowanie i tło;
- dodawanie tekstu, logo, warstw i znaków wodnych;
- podgląd płynności oraz rozmiaru pliku przed eksportem;
- możliwość wymiany pojedynczej klatki bez generowania całej animacji od nowa.

### 4.3 Eksport i różnice formatów

- GIF: paleta indeksowana, kontrola ditheringu, przezroczystość jednokolorowa, optymalizacja klatek i rozmiaru.
- APNG: pełna przezroczystość alfa, sterowanie czasem klatek, blend/dispose i pętlą.
- Nie przedstawiać GIF jako formatu z pełną przezroczystością alfa — jego obsługa przezroczystości jest ograniczona.
- Zachować źródłowe klatki w projekcie; eksport nie może niszczyć oryginałów.
- Zapewnić testy zgodności z popularnymi przeglądarkami i czytnikami obrazów Android.
- W razie generowania wideo przez model AI, oddzielić etap generacji klatek od kodowania GIF/APNG. Koder formatów ma być deterministycznym, wymiennym komponentem, niezależnym od modelu generatywnego.

## 5. Zaawansowany edytor znaków wodnych

Zaimplementować wielowarstwowy edytor znaków wodnych z możliwością zapisania szablonów.

### 5.1 Rodzaje elementów

- tekst: pojedynczy wiersz, wielowierszowy, łuk, tekst po ścieżce;
- logo i sygnet w SVG/PNG;
- pieczęcie, emblematy, znaki graficzne i obramowania;
- numeracja, data, czas, identyfikator dokumentu i pola dynamiczne;
- kod QR lub kod kreskowy, jeżeli użytkownik poda treść i ma prawo jej użyć;
- wzory powtarzalne: siatka, ukośne pasy, mozaika i układ naprzemienny;
- znak widoczny oraz — po osobnym audycie — opcjonalny znak niewidoczny/forensyczny.

### 5.2 Parametry i kompozycja

- położenie: narożniki, środek, marginesy, własne współrzędne i kotwice;
- skala, proporcje, obrót, pochylenie, odstępy, interlinia i krzywizna;
- krycie, kolor, gradient, kontur, cień i tryb mieszania;
- pojedynczy znak lub wielokrotna siatka na całej stronie/obrazie;
- niezależne warstwy, kolejność, grupowanie, blokowanie i maski;
- ustawienia osobne dla strony, dokumentu, klatki animacji lub całej partii;
- podgląd na rzeczywistym obrazie/stronie i bezpieczne marginesy;
- szablony: urzędowy, roboczy, poufny, kopia, projekt, archiwum oraz szablony własne użytkownika.

### 5.3 Operacje seryjne i bezpieczeństwo

- nakładanie na wiele obrazów i stron PDF;
- zachowanie oryginałów i zapis do nowego pliku;
- wybór, czy znak ma być częścią obrazu, czy osobną warstwą projektu;
- możliwość eksportu wersji bez znaku wodnego z projektu źródłowego, z kontrolą uprawnień i potwierdzeniem użytkownika;
- nie usuwać znaków wodnych z cudzych materiałów ani nie obchodzić zabezpieczeń prawnych; funkcje edycji dotyczą materiałów, do których użytkownik ma uprawnienia;
- znaki niewidoczne nie mogą być reklamowane jako niezawodne zabezpieczenie lub dowód autorstwa bez niezależnej walidacji odporności na kompresję, kadrowanie i edycję.

## 6. Integracja z aplikacją

- Dodać moduł funkcjonalny „Pracownia grafiki”.
- Udostępnić wejście do pracowni z edytora dokumentów i historii zdarzeń, bez dublowania ekranów.
- Projekty przechowywać lokalnie; użytkownik wybiera lokalizację eksportu.
- Historia zdarzeń zapisuje metadane: typ operacji, czas, format, status i identyfikator projektu; nie zapisuje promptów, treści dokumentów ani prywatnych obrazów w logach.
- Wykonywać ciężkie generowanie na urządzeniu tylko wtedy, gdy model i zasoby są kompatybilne. W przeciwnym razie można użyć jawnie skonfigurowanego komputera/serwera użytkownika. Nie wysyłać obrazów ani promptów do usług zewnętrznych bez wyraźnego wyboru i zgody.
- Obsłużyć anulowanie, kolejkę zadań, postęp, wznowienie możliwych etapów i czytelne błędy pamięci/kompatybilności.

## 7. Proponowane komponenty

- `GraphicStudioCoordinator` — orkiestracja zadań.
- `CreativeBriefAssistant` — adapter LLM.
- `ImageGenerationProvider` — wymienne adaptery generowania obrazu.
- `AnimationGenerationProvider` — adaptery modeli animacji/wideo.
- `FrameInterpolationProvider` — opcjonalna interpolacja.
- `VectorDocumentModel` — model edytowalnego SVG/warstw.
- `TimelineDocumentModel` — klatki, czasy i pętla.
- `GifEncoder` i `ApngEncoder` — niezależne kodery.
- `WatermarkComposer` — wielowarstwowa kompozycja znaków wodnych.
- `AssetExportPipeline` — eksport, optymalizacja i kontrola metadanych.
- `ModelLicenseRegistry` i `ModelIntegrityVerifier` — licencje, pochodzenie i SHA-256.

Nazwy są propozycją kontraktów, nie nakazem tworzenia klas bez sprawdzenia istniejącej architektury. Ponownie wykorzystać dostępny edytor grafiki i istniejące mechanizmy importu/eksportu, jeśli są odpowiednie.

## 8. Kryteria odbioru

- [ ] LLM może przygotować brief i prompty logo, a użytkownik zatwierdza kierunek.
- [ ] Można wybrać i wymienić co najmniej dwa modele lub dostawców generowania obrazu bez przebudowy APK.
- [ ] Model generowania obrazu i LLM mają odrębne kontrakty i katalogi możliwości.
- [ ] Logo można edytować jako warstwy/wektor i eksportować do SVG oraz PNG.
- [ ] Można utworzyć animację z promptu lub klatek i wyeksportować ją do GIF oraz APNG.
- [ ] Edytor pozwala kontrolować czas klatek, pętlę, przezroczystość i optymalizację rozmiaru.
- [ ] GIF i APNG przechodzą testy odtwarzania na Androidzie.
- [ ] Można stworzyć wielowarstwowy znak wodny z tekstu, logo, wzoru i danych dynamicznych.
- [ ] Znak wodny można zastosować seryjnie do obrazów i stron PDF bez nadpisywania oryginałów.
- [ ] Projekty są edytowalne, a historia nie ujawnia treści ani prywatnych promptów.
- [ ] Każdy model i komponent ma zweryfikowaną licencję oraz pochodzenie; nie dystrybuować wag bez prawa do redystrybucji.
- [ ] Przeprowadzono testy pamięci, wydajności, anulowania, bezpieczeństwa importowanych SVG i odporności eksportu.

## 9. Kolejność wdrożenia

1. Audyt istniejącego edytora grafiki, eksportu plików i katalogu modeli.
2. Kontrakty providerów i rejestr licencji.
3. Brief logo wspomagany LLM oraz edytor SVG.
4. Pierwszy provider generowania obrazu i zarządzanie modelami.
5. Edytor znaków wodnych i operacje seryjne.
6. Deterministyczne kodowanie GIF/APNG z zestawu klatek.
7. Integracja modeli animacji i interpolacji klatek.
8. Testy urządzeniowe, wydajności, licencji i bezpieczeństwa.

## 10. Ważne zastrzeżenia

Repozytoria wymienione w tym dokumencie są kandydatami do analizy, nie rekomendacją automatycznej instalacji ani potwierdzeniem otwartej licencji wszystkich wag. Licencje kodu, checkpointów, danych treningowych, dodatków i modeli pochodnych trzeba analizować oddzielnie. Nie zakładać, że ciężkie modele generowania obrazu lub wideo będą działać bezpośrednio na typowym telefonie Android. Dla nich przewidzieć opcjonalny runtime na komputerze/serwerze kontrolowanym przez użytkownika oraz lokalny tryb uproszczony.


## 11. Polityka zgodności licencji — szeroki katalog, bez automatycznego odrzucania

Aplikacja jest oznaczona SPDX jako EUPL-1.2. Nie wolno przyjmować uproszczonej reguły, że komponent musi mieć identyczną licencję jak aplikacja. Różne licencje mogą współistnieć, jeżeli sposób integracji i dystrybucji pozwala spełnić wszystkie mające zastosowanie warunki. Zgodność należy oceniać dla konkretnego przypadku, a nie wyłącznie na podstawie nazwy licencji.

### 11.1. Rozróżnienie przed oceną

Dla każdego zasobu zapisać osobno:
- licencję kodu źródłowego silnika/runtime;
- licencję wag konkretnego checkpointu i jego wariantu;
- licencję tokenizerów, fonetyzatorów, głosów, adapterów, LoRA i dodatków;
- warunki zbiorów danych oraz ewentualne ograniczenia użycia wynikające z kart modelu;
- licencję bibliotek i narzędzi pomocniczych;
- warunki znaków towarowych, patentów, eksportu i ograniczeń użycia, jeżeli występują.

Nie zakładać, że licencja repozytorium obejmuje wagi, pliki pobierane z zewnętrznych serwisów, dane treningowe lub wszystkie modele opublikowane przez tego samego autora.

### 11.2. EUPL-1.2 i zgodność

EUPL-1.2 zawiera własną klauzulę zgodności i wykaz licencji, pod którymi w określonych przypadkach można dystrybuować utwór pochodny oparty na utworze EUPL i innym utworze objętym licencją zgodną. Wykaz w dodatku obejmuje m.in. GPL 2/3, AGPL 3, LGPL 2.1/3, MPL 2, EPL 1.0, CeCILL 2.0/2.1, OSL 2.1/3.0 i EUPL 1.1/1.2. To nie jest automatyczna zgoda na dowolne łączenie wszystkich komponentów ani dowód, że każda licencja modelu znajduje się na tej liście. Trzeba sprawdzić dokładne brzmienie wersji licencji i obowiązki przy dystrybucji.

Dla kodu na licencjach MIT, BSD, ISC i Apache-2.0 należy zwykle rozważyć dołączenie z zachowaniem wymaganych informacji, tekstów licencji, oznaczeń zmian i warunków patentowych. W przypadku Apache-2.0 nie wolno zakładać zgodności z każdym wariantem GPL; istotne są m.in. wersje GPL i charakter połączenia. Licencje copyleft i weak-copyleft wymagają osobnej analizy zakresu utworu połączonego, plików objętych licencją i obowiązków udostępnienia kodu.

### 11.3. Preferowany sposób integracji

Kolejność preferencji:
1. Dołączenie komponentu do aplikacji, jeżeli licencje i sposób połączenia na to pozwalają.
2. Dystrybucja jako odrębny, wyraźnie oznaczony moduł lub pakiet, gdy jego licencja nakłada odrębne obowiązki.
3. Pobieranie modelu bezpośrednio przez użytkownika z oficjalnego źródła, jeżeli warunki pozwalają na takie użycie, lecz nie na redystrybucję wag przez projekt.
4. Uruchamianie jako odrębny proces lub usługa lokalna/serwerowa, jeżeli jest to prawnie i technicznie dopuszczalne; sama separacja procesu nie jest automatycznym obejściem copyleft ani ograniczeń licencji.
5. Odrzucenie tylko wtedy, gdy nie da się spełnić warunków albo ograniczenia są sprzeczne z planowanym zastosowaniem.

### 11.4. Status w katalogu

Każdy model i komponent otrzymuje jeden z następujących statusów:
- **Można dołączyć** — przeanalizowano licencje i obowiązki dla planowanej formy dystrybucji.
- **Można dołączyć warunkowo** — wymagane są konkretne działania, np. dołączenie tekstu licencji, informacji o zmianach, źródeł lub udostępnienie kodu objętego copyleft.
- **Tylko pobranie przez użytkownika** — projekt nie redystrybuuje wag/pakietu; użytkownik pobiera je z oficjalnego źródła i akceptuje warunki.
- **Odrębny komponent** — można używać w określonej, prawnie zweryfikowanej architekturze separacji.
- **Wymaga wyjaśnienia** — brak jednoznacznej licencji, sprzeczne metadane, niejasne prawa do wag/danych albo dodatkowe warunki.
- **Niedopuszczony dla tego zastosowania** — licencja lub prawa nie pozwalają na zamierzone użycie.

Brak pliku LICENSE, licencja „research only”, „non-commercial”, „no derivatives”, niejasna karta modelu albo sprzeczność między repozytorium i kartą wag nie może być automatycznie interpretowana jako swoboda komercyjnego użycia.

### 11.5. Rejestr obowiązków i audyt

Dla każdej wersji komponentu przechowywać:
- pełny identyfikator repozytorium, commit/tag i URL źródła;
- nazwę oraz wersję licencji i kopię tekstu licencji lub odnośnik do oficjalnego tekstu;
- identyfikator checkpointu, wersję, sumę SHA-256 i źródło pobrania;
- wynik oceny kodu, wag i dodatków oddzielnie;
- formę użycia: APK, osobny pakiet, pobranie użytkownika, lokalny serwer;
- obowiązki dystrybucyjne, wymagane oznaczenia, źródła i ograniczenia;
- osobę/status zatwierdzenia oraz datę ponownej weryfikacji.

Dodać automatyczne skanowanie SPDX/SBOM i raport wykrywający brak licencji, nieznane identyfikatory, duplikaty oraz rozbieżności. Wynik skanera jest wskazówką do przeglądu, a nie automatyczną opinią prawną.

### 11.6. Kryterium odbioru

Katalog nie może odrzucać modelu wyłącznie dlatego, że jego licencja różni się od EUPL-1.2 aplikacji. Ma pokazywać konkretny powód, obowiązki i dopuszczalny sposób użycia. Weryfikacja obejmuje kod, wagi, dodatki i plan dystrybucji. Nie wolno deklarować zgodności bez wskazania wersji licencji i sposobu integracji.


## 12. Audyt istniejących komponentów graficznych — wynik przeglądu gałęzi main

Przegląd wykonano na aktualnej gałęzi `main` po scaleniu PR #218. Wniosek: aplikacja ma już istotne elementy wspólnego edytora zasobów i wyglądu legitymacji. Należy je rozszerzać, a nie tworzyć drugi katalog grafik ani drugi niezależny mechanizm importu.

### 12.1. Komponenty do ponownego wykorzystania

1. **`DocumentBrandStore` — `DocumentBranding.kt`**
   - centralny katalog zasobów graficznych i ich przypisań do dokumentów;
   - import zasobów z identyfikatorem właściciela, kategorią, etykietą, prawami i typem MIME;
   - podgląd bitmap, dostęp do oryginalnych bajtów i archiwizacja zasobów;
   - szyfrowanie danych katalogu w pamięci aplikacji z użyciem Android Keystore/AES-GCM;
   - limity rozmiaru, walidacja archiwum i atomowy zapis;
   - obsługa SVG przez istniejący mechanizm bezpieczeństwa.
2. **`LegitimacyPreviewSettingsPanel` — `LegitimacyPreviewSettings.kt`**
   - istniejący ekran wspólnego/indywidualnego wyglądu;
   - wieloelementowa lista grafik, dodawanie/usuwanie, zmiana kolejności i widoczności;
   - wybór zasobów z katalogu, import PNG/JPEG/WebP/SVG;
   - podpisy, skala, położenie, obrót i kolor elementów;
   - trwałe zapisywanie ustawień oraz współdzielenie wyglądu między legitymacjami.
3. **`GraphicAssetPreviewGrid`**
   - istniejący wybór i podgląd zasobów. Powinien pozostać wspólnym selektorem dla nowych ekranów.
4. **`SvgSafetyValidator`**
   - istniejąca bramka bezpieczeństwa SVG: ograniczenia rozmiaru i złożoności, odrzucanie aktywnej zawartości, skryptów/zdarzeń, zewnętrznych odwołań i niebezpiecznych deklaracji XML.
5. **Testy `LegitimacyPreviewSettingsTest`**
   - potwierdzają m.in. nieograniczanie listy elementów do czterech, zachowanie pustej konfiguracji, kolorów i wyrównania podpisów oraz rozdzielenie wspólnego układu od indywidualnych zasobów dokumentu.

### 12.2. Co już działa, a czego nie należy mylić z pełną pracownią

Obecny panel jest edytorem kompozycji grafik przypisanych do legitymacji, a nie uniwersalnym edytorem grafiki. Oferuje parametry elementów i podgląd dokumentu, lecz nie stwierdzono w analizowanych plikach kompletnego, niezależnego obszaru roboczego z warstwami wektorowymi, krzywymi Béziera, grupowaniem, maskami, historią operacji i eksportem projektu SVG.

Katalog zasobów przyjmuje SVG, ale podgląd jest rasteryzowany do bitmapy. To nie zastępuje zachowania edytowalnego dokumentu wektorowego. Istniejący walidator SVG celowo odrzuca animację i aktywną zawartość; nie należy osłabiać tych reguł tylko po to, by obsłużyć GIF/APNG.

Nie potwierdzono w tym przeglądzie kompletnego kodera GIF/APNG ani wieloklatkowego edytora osi czasu. Sam import pliku graficznego i wyświetlenie podglądu nie jest równoznaczne z obsługą animacji.

### 12.3. Zalecana architektura rozszerzenia

- Pozostawić `DocumentBrandStore` jako katalog i magazyn zasobów. Rozszerzać jego metadane ostrożnie, z migracją wersji indeksu i zachowaniem kompatybilności archiwów.
- Zachować `LegitimacyPreviewSettingsPanel` jako ekran edycji wyglądu legitymacji. Nie przenosić do niego całej uniwersalnej pracowni.
- Zbudować nowy ekran pracowni jako klienta wspólnego modelu projektu graficznego; udostępnić z niego istniejący katalog przez `GraphicAssetPreviewGrid`/API `DocumentBrandStore`.
- Wprowadzić odrębny model dokumentu wektorowego i warstw. Nie zapisywać źródłowego SVG jako samej bitmapy.
- Wprowadzić osobny model osi czasu i klatek dla animacji. Nie zmieniać zachowania importu statycznych grafik.
- `WatermarkComposer` powinien korzystać z tego samego modelu warstw i eksportować nowy plik, bez nadpisywania oryginału.
- Dla GIF/APNG użyć osobnych, testowanych dekoderów/koderów. Nie kierować animowanych plików przez ścieżkę `decodeImage()`, która jest przeznaczona do statycznego podglądu.
- Wszystkie nowe zasoby zapisywać z prawami, źródłem, MIME, wersją i sumą kontrolną; katalog musi zachować rozróżnienie zasobów wbudowanych, zdalnych i własnych.

### 12.4. Kolejność prac po audycie

1. Wyodrębnić i udokumentować stabilny interfejs katalogu zasobów bez zmiany zachowania istniejącego panelu legitymacji.
2. Utworzyć model projektu graficznego i edytowalnego SVG; dodać testy serializacji/deserializacji i round-trip eksportu.
3. Zbudować edytor warstw oraz podstawowe operacje: tekst, kształty, grafika, pozycja, skala, obrót, kolejność, blokada i cofanie/ponawianie.
4. Dodać kompozytor znaków wodnych korzystający z tych samych warstw i wspólnego katalogu zasobów.
5. Dodać deterministyczne kodery GIF/APNG i testy odtwarzania, przezroczystości, pętli, czasu klatek oraz pamięci.
6. Dopiero potem podłączać LLM, modele obrazowe, animacyjne i interpolację przez wymienne adaptery.

### 12.5. Kryterium ochrony istniejących funkcji

Każdy etap musi zachować dotychczasowy import zasobów, przypisania grafik do dokumentów, szyfrowanie, eksport/import archiwum oraz ustawienia wspólnego wyglądu legitymacji. Wymagane są testy regresji dla istniejących scenariuszy. Nie wprowadzać zmian do działającego edytora legitymacji bez uzasadnionych testów i osobnego przeglądu.


### 12.6. Android — dekodowanie animacji a eksport

Dokumentacja Androida wskazuje, że frameworkowy `ImageDecoder` (API 28+) może zwrócić `AnimatedImageDrawable` dla animowanego GIF lub WebP, a odtwarzanie wymaga wywołania `start()`. Nie jest to jednak koder GIF/APNG ani ogólny edytor osi czasu. W analizowanej ścieżce `DocumentBrandStore.decodeImage()` grafiki są dekodowane do statycznego `Bitmap`, więc nie wolno używać tej ścieżki jako implementacji animacji.

Dla pracowni:
- podgląd GIF można oprzeć na `ImageDecoder` i `AnimatedImageDrawable` dla API 28+, z wariantem zgodności dla niższych poziomów API, jeśli są wspierane przez `minSdk`;
- obsługę APNG należy zapewnić i przetestować osobnym dekoderem/rendererem; nie zakładać natywnego wsparcia frameworka na podstawie obsługi PNG;
- edytor osi czasu pracuje na jawnej sekwencji klatek i czasach, niezależnie od komponentu podglądu;
- eksport GIF/APNG realizują osobne kodery, a testy muszą sprawdzać pełną sekwencję, czasy, pętlę, alfa i zachowanie klatek częściowych;
- nie wolno utożsamiać obsługi odtwarzania GIF przez Androida z możliwością zapisu lub edycji GIF/APNG.

Dokumentacja platformy: [ImageDecoder](https://developer.android.com/reference/android/graphics/ImageDecoder), [AnimatedImageDrawable](https://developer.android.com/reference/android/graphics/drawable/AnimatedImageDrawable), [Android — Display animated GIFs](https://developer.android.com/social-and-messaging/guides/media-animated-gif).
