<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Specyfikacja: dokumenty międzynarodowe ONZ/WHO i dokumenty służby obywatelskiej

## Cel

Dodać do aplikacji mObywatel-2.0 moduł „Dokumenty międzynarodowe”, który:
1. gromadzi i kataloguje autentyczne dokumenty ONZ, WHO i innych organizacji systemu NZ;
2. pozwala wyszukiwać akty, czytać je, zapisywać źródła i wersje, sporządzać notatki oraz śledzić ratyfikację i obowiązywanie;
3. generuje prywatne dokumenty użytkownika służące działalności obywatelskiej, rzeczniczej, społecznej i humanitarnej;
4. rozdziela dokumenty oficjalnie wydane/uwierzytelnione przez organizację od dokumentów prywatnych, projektów pism, deklaracji i materiałów edukacyjnych.

## Zasada bezwzględna: status i pochodzenie

Każdy dokument otrzymuje typ, status, wystawcę, źródło, identyfikator, datę, wersję, język i informację o skutku prawnym. Zalecane statusy:
- OFFICIAL_SOURCE — oryginalny dokument pobrany z oficjalnego repozytorium organizacji;
- OFFICIAL_COPY — kopia dokumentu oficjalnego z zachowanym źródłem i sumą kontrolną;
- USER_AUTHORED — dokument sporządzony przez użytkownika;
- DRAFT — projekt niewysłany;
- SENT — dokument wysłany, z dowodem wysłania;
- RECEIVED — dokument otrzymany od adresata;
- ACKNOWLEDGED — potwierdzono odbiór;
- REGISTERED — nadano zewnętrzny numer rejestracyjny przez wskazany organ;
- VERIFIED_SIGNATURE — zweryfikowano podpis elektroniczny w określonym zakresie.

Nie wolno oznaczać dokumentu użytkownika jako „ONZ”, „WHO”, „legitymacja ONZ”, „paszport ONZ”, „pełnomocnictwo ONZ” lub „akredytacja ONZ”, jeśli nie wystawiła go właściwa instytucja. Nie wolno tworzyć imitacji laissez-passer ani dokumentu podróży. Nie używać godła, logo ani pieczęci ONZ/WHO w dokumentach własnych bez wymaganej zgody. Zamiast tego zastosować neutralny wygląd aplikacji i adnotację „Dokument prywatny — nie jest dokumentem ONZ/WHO ani dokumentem urzędowym”.

## A. Katalog dokumentów ONZ

### A1. Dokumenty ustrojowe i podstawowe
- Karta Narodów Zjednoczonych (1945).
- Statut Międzynarodowego Trybunału Sprawiedliwości.
- Powszechna Deklaracja Praw Człowieka (1948).
- Konwencja o przywilejach i immunitetach Narodów Zjednoczonych — wraz z wyjaśnieniem zakresu podmiotowego i warunków stosowania.
- Konwencja o przywilejach i immunitetach organizacji wyspecjalizowanych — jako odrębny instrument.
- Zasady i regulaminy Zgromadzenia Ogólnego, Rady Bezpieczeństwa, ECOSOC i Rady Praw Człowieka.
- Dokumenty dotyczące statusu obserwatora, konsultacyjnego statusu NGO i akredytacji konferencyjnej — z wyraźnym opisem, komu i na jakich zasadach przysługują.

### A2. Międzynarodowa Karta Praw Człowieka i traktaty
- Międzynarodowy Pakt Praw Obywatelskich i Politycznych (ICCPR) oraz protokoły fakultatywne.
- Międzynarodowy Pakt Praw Gospodarczych, Społecznych i Kulturalnych (ICESCR) oraz protokoły fakultatywne.
- Konwencja w sprawie likwidacji wszelkich form dyskryminacji rasowej (ICERD).
- Konwencja w sprawie likwidacji wszelkich form dyskryminacji kobiet (CEDAW) i protokół fakultatywny.
- Konwencja w sprawie zakazu stosowania tortur (CAT) i protokół fakultatywny (OPCAT).
- Konwencja o prawach dziecka (CRC) i protokoły fakultatywne.
- Konwencja o prawach osób niepełnosprawnych (CRPD) i protokół fakultatywny.
- Konwencja o ochronie wszystkich osób przed wymuszonym zaginięciem (ICPPED).
- Konwencja dotycząca statusu uchodźców (1951) i Protokół z 1967 r. — oznaczyć właściwego depozytariusza i reżim traktatowy.
- Deklaracja Narodów Zjednoczonych o prawach ludności rdzennej.
- Deklaracja o prawie do rozwoju.
- Deklaracja o eliminacji przemocy wobec kobiet.

Dla każdego traktatu pokazywać: państwa-strony, datę podpisania, ratyfikacji/przystąpienia, wejścia w życie, zastrzeżenia, deklaracje, protokoły, depozytariusza, status Polski i datę ostatniej aktualizacji. Nie wywodzić indywidualnego roszczenia wyłącznie z faktu istnienia deklaracji lub rezolucji.

### A3. Prawa, procedury i mechanizmy ochrony
- Skargi indywidualne do komitetów traktatowych — tylko gdy państwo uznało właściwy mechanizm i spełniono wymogi dopuszczalności.
- Procedury specjalne Rady Praw Człowieka: mandaty tematyczne i krajowe, komunikacje, wezwania pilne.
- Powszechny Okresowy Przegląd Praw Człowieka (UPR): dokumenty państwowe, podsumowania ONZ, rekomendacje i dobrowolne zobowiązania.
- Procedury składania informacji i materiałów przez organizacje pozarządowe.
- Wzory korespondencji do OHCHR, komitetów traktatowych i specjalnych sprawozdawców — wyraźnie opisane jako pisma prywatne, a nie formalne skargi, dopóki nie spełniają wymagań danego mechanizmu.

### A4. Pokój, bezpieczeństwo, humanitaryzm i rozwój
- Rezolucje Zgromadzenia Ogólnego i Rady Bezpieczeństwa.
- Agenda 2030 i Cele Zrównoważonego Rozwoju.
- Deklaracja i Program Działania z Wiednia.
- Konwencje genewskie i materiały ICRC jako odrębne źródła prawa humanitarnego, nie dokumenty wydane przez ONZ.
- Konwencja o ludobójstwie.
- Konwencja o zakazie broni chemicznej i traktat o nierozprzestrzenianiu broni jądrowej — wraz z oznaczeniem właściwych organizacji i depozytariuszy.

### A5. System dokumentów i publikacji ONZ
- Official Document System (ODS) / UNDOCS.
- UN Digital Library.
- UN Treaty Collection.
- UNTERM — terminologia wielojęzyczna.
- UN Journal, rezolucje, raporty Sekretarza Generalnego, protokoły posiedzeń, dokumenty komisji i organów pomocniczych.
- Indeks symboli dokumentów ONZ, np. A/…, S/…, E/…, ST/…, HRC/….
- Zachowywać pełny symbol dokumentu, datę, organ, język oryginału, kategorię dystrybucji, źródłowy URL i sumę kontrolną pliku.

## B. Katalog WHO

### B1. Dokumenty konstytucyjne i zarządcze
- Konstytucja WHO.
- Basic Documents WHO — bieżące wydanie, regulaminy i zasady finansowe.
- Regulamin Światowego Zgromadzenia Zdrowia i Rady Wykonawczej.
- Rezolucje i decyzje WHA oraz EB.
- Umowa między ONZ a WHO i porozumienia z organizacjami systemu NZ.

### B2. Międzynarodowe prawo zdrowia publicznego
- Międzynarodowe Przepisy Zdrowotne (2005) — zawsze pobierać obowiązujący tekst skonsolidowany, uwzględniając poprawki z 2014, 2022 i 2024 r. oraz korekty tekstów językowych.
- Framework Convention on Tobacco Control (WHO FCTC) i protokół w sprawie nielegalnego obrotu wyrobami tytoniowymi.
- Dokumenty dotyczące gotowości i reagowania na pandemie, w tym instrumenty przyjęte przez WHA i ich status wejścia w życie.
- Wytyczne WHO dotyczące etyki, bezpieczeństwa pacjenta, jakości opieki, zdrowia psychicznego i rehabilitacji.
- Klasyfikacje WHO: ICD, ICF i inne oficjalne klasyfikacje oraz ich wersje.
- WHO Model List of Essential Medicines i oficjalne wytyczne kliniczne — z datą, populacją docelową i zakresem zastosowania.

### B3. Zdrowie, prawa człowieka i grupy wymagające wsparcia
- Dokumenty WHO/ONZ o powszechnym dostępie do opieki zdrowotnej.
- Zdrowie osób starszych, dzieci, osób z niepełnosprawnościami i opiekunów.
- Zdrowie psychiczne, rehabilitacja, opieka paliatywna i długoterminowa.
- Determinanty społeczne zdrowia, środowisko, woda i warunki sanitarne.
- Materiały WHO dotyczące medycyny tradycyjnej i integracyjnej — z rozdzieleniem stanowisk WHO od dowodów naukowych i regulacji krajowych.

### B4. Repozytorium WHO
- WHO IRIS.
- WHO Publications.
- Oficjalne strony governance, resolutions, guidelines i technical documents.
- Filtry: region WHO, państwo, język, data, typ dokumentu, obszar zdrowia, status aktualności.

## C. Dokumenty własne osoby prowadzącej działalność obywatelską i rzeczniczą

Wszystkie poniższe dokumenty są dokumentami użytkownika, nie dokumentami ONZ. Mogą służyć pokojowej, jawnej i zgodnej z prawem działalności na rzecz ludzi i narodów.

### C1. Tożsamość funkcjonalna i jawność
- Profil osoby prowadzącej działalność obywatelską.
- Oświadczenie o dobrowolnej służbie publicznej i humanitarnej na rzecz ludzi wszystkich narodów.
- Deklaracja bezstronności, równego traktowania i niedyskryminacji.
- Karta zasad etycznych rzecznictwa: prawda, godność, pokój, proporcjonalność, poufność, odpowiedzialność.
- Oświadczenie o braku afiliacji z ONZ/WHO, jeśli nie została formalnie uzyskana.
- Nota o zakresie umocowania: funkcja, z której wynika konkretne uprawnienie, obszar działania i ograniczenia.
- Biogram zawodowy i wykaz kwalifikacji z odnośnikami do dokumentów potwierdzających.

### C2. Dokumenty mandatu i umocowania
- Karta opisu funkcji obywatelskiej / rzeczniczej — bez nazwy lub szaty graficznej sugerującej mandat ONZ.
- Oświadczenie o celach i zakresie działalności na rzecz wszystkich narodów.
- Deklaracja osobista lub ślubowanie służby publicznej — jako prywatne oświadczenie, chyba że składane w prawnie określonej procedurze.
- Pełnomocnictwo cywilne do określonej czynności — wystawiane przez rzeczywiście uprawnionego mocodawcę, z zakresem, datą i formą wymaganą prawem.
- Upoważnienie do reprezentacji fundacji/stowarzyszenia — na podstawie statutu, uchwały lub właściwego pełnomocnictwa.
- Rejestr uchwał, nominacji, wyborów, powołań i dokumentów potwierdzających funkcję.
- Karta weryfikacji umocowania adresata i reprezentanta.
- Rejestr okresu obowiązywania, odwołania i wygaśnięcia umocowania.

Uwaga: aplikacja nie generuje „listów uwierzytelniających przedstawiciela państwa przy ONZ”, legitymacji ONZ, paszportu ONZ, laissez-passer, immunitetu ani tytułu stałego przedstawiciela. Takie statusy wynikają z właściwych procedur i decyzji uprawnionych podmiotów.

### C3. Dokumenty rzecznictwa i komunikacji międzynarodowej
- Pismo do Sekretarza Generalnego ONZ.
- Pismo do Dyrektora Generalnego WHO.
- Pismo do Biura Wysokiego Komisarza NZ ds. Praw Człowieka (OHCHR).
- Wniosek o informację publiczną / dostęp do dokumentów — według zasad właściwej instytucji.
- Memorandum / analiza problemu praw człowieka.
- Stanowisko w sprawie problemu społecznego lub zdrowotnego.
- Raport obywatelski / raport cieniujący — tylko z opisem wymogów i prawidłowego adresata.
- Wniosek o spotkanie, konsultację lub udział w wydarzeniu.
- Zgłoszenie informacji do właściwego mechanizmu ONZ.
- Karta przekazania sprawy do właściwego organu krajowego lub międzynarodowego.
- Potwierdzenie nadania, potwierdzenie odbioru i rejestr odpowiedzi.
- Rejestr kontaktów i historii korespondencji.

### C4. Dokumenty humanitarne i społeczne
- Karta projektu humanitarnego.
- Plan pomocy i ocena potrzeb społeczności.
- Karta beneficjenta (minimalizacja danych i dobrowolność).
- Formularz świadomej zgody na udział w projekcie i przetwarzanie danych.
- Protokół przekazania pomocy rzeczowej/finansowej.
- Rejestr darowizn, wydatków i rozliczeń.
- Raport wpływu społecznego.
- Procedura ochrony dzieci i osób dorosłych wymagających wsparcia.
- Procedura reagowania na skargi, nadużycia i konflikt interesów.
- Karta współpracy z organizacją lokalną lub międzynarodową.

### C5. Dokumenty zdrowia publicznego i współpracy z WHO
- Obywatelski raport o potrzebach zdrowotnych.
- Analiza dostępności rehabilitacji i opieki długoterminowej.
- Wniosek o współpracę naukową lub ekspercką.
- Opinia / uwagi do konsultacji publicznych.
- Raport o barierach dostępu do świadczeń.
- Formularz zgłoszenia problemu systemowego do instytucji właściwej.
- Karta projektu profilaktycznego, rehabilitacyjnego lub edukacyjnego.
- Oświadczenie o kompetencjach zawodowych i zakresie wykonywanych czynności.
- Informacja o rozdzieleniu opinii autorskiej od oficjalnych rekomendacji WHO.

### C6. Pisma, uchwały i sprawozdawczość
- Wniosek, petycja, skarga, zawiadomienie, odwołanie i ponaglenie — z wyborem właściwej podstawy prawnej i adresata.
- Uchwała organizacji, protokół posiedzenia, lista obecności.
- Sprawozdanie okresowe i roczne.
- Oświadczenie o konflikcie interesów.
- Rejestr zobowiązań, terminów i odpowiedzi.
- Karta oceny ryzyka prawnego, finansowego i ochrony danych.

## D. Projektowanie funkcji aplikacji

### D1. Główny kafelek
„ONZ i WHO — dokumenty międzynarodowe”

Podkategorie:
1. ONZ — Karta Narodów Zjednoczonych i dokumenty ustrojowe.
2. Prawa człowieka — deklaracje, pakty, konwencje.
3. WHO — konstytucja, regulacje i wytyczne.
4. Traktaty i status Polski.
5. Rezolucje i raporty.
6. Pisma i działalność rzecznicza.
7. Dokumenty służby obywatelskiej.
8. Projekty, wysłane i otrzymane.
9. Historia i rejestr spraw.

### D2. Model danych katalogu
Każdy rekord dokumentu powinien przechowywać:
- id, title, shortTitle, documentType;
- issuer, issuingBody, jurisdiction, legalNature;
- officialStatus, userAuthored, displayDisclaimer;
- documentSymbol, treatyId, resolutionNumber;
- adoptionDate, signatureDate, entryIntoForceDate, effectiveFrom, effectiveTo;
- countryStatus, reservations, declarations;
- language, originalLanguage, availableTranslations;
- sourceUrl, canonicalUrl, downloadUrl, sourceRetrievedAt;
- version, lastVerifiedAt, sha256;
- tags, relatedDocuments, supersedes, supersededBy;
- localFileUri, notes, caseId, createdAt, updatedAt.

### D3. Rejestr spraw
Sprawa (case) łączy dokumenty, adresatów, terminy i zdarzenia:
- unikalny lokalny numer sprawy;
- temat, cel, krótki opis i podstawa prawna;
- podmiot odpowiedzialny, adresat i kanał kontaktu;
- dokumenty źródłowe i własne;
- data sporządzenia, wysłania, doręczenia i odpowiedzi;
- dowody nadania i odbioru;
- status, terminy i przypomnienia;
- historia zmian oraz dziennik audytowy.

### D4. Weryfikacja źródła
- Preferować domeny i repozytoria oficjalne: un.org, docs.un.org, digitallibrary.un.org, treaties.un.org, ohchr.org, who.int, iris.who.int.
- Nie pobierać i nie zastępować dokumentu oficjalnego kopią z przypadkowej strony.
- Zachować URL, czas pobrania, metadane, symbol dokumentu i SHA-256.
- Pokazywać datę ostatniej kontroli aktualności.
- W przypadku rozbieżności wersji oznaczyć dokument jako „wymaga weryfikacji”.
- Rozróżnić traktat, protokół, rezolucję, deklarację, zalecenie, raport, podręcznik i materiał informacyjny.

### D5. Wyszukiwanie i dostępność
- Wyszukiwanie pełnotekstowe w dokumentach lokalnych oraz indeks metadanych dokumentów zewnętrznych.
- Filtry według organizacji, organu, państwa, dziedziny, języka, daty, statusu prawnego.
- Tłumaczenie maszynowe oznaczone jako tłumaczenie nieoficjalne.
- Czytnik PDF, zakładki, notatki, cytowanie symbolu i strony.
- Tryb offline dla pobranych dokumentów.
- Eksport cytowania i bibliografii.
- Dostępność: skalowanie tekstu, czytnik ekranu, kontrast, nawigacja klawiaturą.

### D6. Bezpieczeństwo i prywatność
- Szyfrowanie danych wrażliwych i załączników.
- Minimalizacja danych osób trzecich.
- Oddzielne uprawnienia do profilu, dokumentów prywatnych i dokumentacji spraw.
- Dziennik udostępnień i eksportów.
- Możliwość usuwania danych osobowych i retencji zgodnej z celem.
- Ostrzeżenie przed umieszczaniem danych medycznych, dziecięcych i danych szczególnych kategorii w pismach bez podstawy prawnej.
- Podpisywanie elektroniczne tylko przez uznany mechanizm podpisu, z odrębną walidacją certyfikatu i czasu.

## E. Zasady interfejsu i oznaczenia

Każdy dokument w UI ma widoczny pasek pochodzenia:
- „Oficjalny dokument ONZ — źródło: …”
- „Oficjalny dokument WHO — źródło: …”
- „Dokument prywatny użytkownika”
- „Projekt pisma — niewysłany”
- „Dokument wysłany — dowód nadania zapisany”
- „Wymaga weryfikacji statusu prawnego”

Dokumenty własne nie mogą wykorzystywać identyfikacji wizualnej, układu pieczęci, godła, numeracji ani oznaczeń, które mogłyby sugerować wydanie przez ONZ lub WHO. Nie odtwarzać wzorów dokumentów podróży, przepustek, legitymacji ani pełnomocnictw tych organizacji.

## F. Plan wdrożenia

1. Audyt istniejącego DocumentRouteRegistry, katalogu dokumentów, portfela, wyszukiwarki i eksportu PDF.
2. Dodać typy domenowe InternationalOrganization, InternationalDocument, TreatyStatus, DocumentProvenance, AdvocacyCase.
3. Dodać statyczny katalog początkowy źródeł i metadanych, bez automatycznego pobierania dużych plików.
4. Dodać osobne repozytoria ONZ i WHO oraz kontrolę aktualności i sum kontrolnych.
5. Dodać generator dokumentów autorskich z jawnym oznaczeniem „dokument prywatny”.
6. Dodać rejestr spraw, korespondencji, terminów i dowodów wysłania/odbioru.
7. Dodać testy klasyfikacji typu dokumentu, statusu, źródła, aktualności i oznaczeń UI.
8. Przeprowadzić przegląd prawny i bezpieczeństwa przed wydaniem produkcyjnym.

## G. Oficjalne źródła startowe

- ONZ — dokumenty: https://www.un.org/en/our-work/documents
- Karta NZ: https://www.un.org/en/about-us/un-charter/full-text
- Powszechna Deklaracja Praw Człowieka: https://www.un.org/en/about-us/universal-declaration-of-human-rights
- UN Official Document System: https://docs.un.org/
- UN Digital Library: https://digitallibrary.un.org/
- UN Treaty Collection: https://treaties.un.org/
- Symbole dokumentów ONZ: https://research.un.org/en/docs/symbols
- WHO — Konstytucja: https://www.who.int/about/governance/constitution/
- WHO — Międzynarodowe Przepisy Zdrowotne: https://www.who.int/health-topics/international-health-regulations/
- WHO IRIS: https://iris.who.int/

## Kryteria ukończenia

- Katalog odróżnia oficjalne źródła od dokumentów prywatnych.
- Dokument źródłowy ma wiarygodny URL, metadane, symbol/identyfikator i datę weryfikacji.
- Użytkownik może utworzyć pismo rzecznicze, zapisać je, wyeksportować PDF i prowadzić sprawę.
- UI nie sugeruje akredytacji ONZ/WHO, statusu dyplomatycznego, immunitetu ani dokumentu podróży.
- Testy obejmują status, pochodzenie, aktualność, prywatność, import i eksport.
- Nie wprowadzono zmian w istniejących dokumentach ani istniejącym modelu tożsamości bez osobnego audytu.


---

# Uzupełnienie: dokumentacja systemu ONZ, WHO i służby na rzecz narodów

## H. Precyzyjne określenie charakteru ONZ

Organizacja Narodów Zjednoczonych jest organizacją międzynarodową ustanowioną Kartą Narodów Zjednoczonych. Nie jest państwem ani konstytucyjnie ustanowionym „rządem światowym”. W języku potocznym można mówić o globalnym systemie zarządzania współpracą międzynarodową, ale aplikacja nie powinna przedstawiać ONZ jako światowego rządu posiadającego ogólną władzę ustawodawczą, wykonawczą i sądowniczą nad państwami.

Dlatego katalog należy nazwać **„System Narodów Zjednoczonych — organy, akty i dokumenty”**, a nie „prawo rządu światowego”. Katalog obejmuje dokumenty organów głównych, organów pomocniczych, Sekretariatu, organizacji wyspecjalizowanych i innych podmiotów systemu NZ. Każdy dokument musi mieć wskazany rzeczywisty organ wydający, podstawę kompetencyjną i charakter prawny.

### H1. Dokumenty organów głównych ONZ

1. **Zgromadzenie Ogólne (A/RES, A/DEC, A/, A/INF):**
   - rezolucje i decyzje;
   - deklaracje polityczne i dokumenty końcowe konferencji;
   - raporty komitetów głównych i komisji;
   - protokoły posiedzeń plenarnych i komisji;
   - projekty rezolucji, poprawki, wyjaśnienia stanowisk i dokumenty głosowań;
   - dokumenty dotyczące budżetu, składek i administracji;
   - dokumenty Komitetu ds. Wiarygodności Pełnomocnictw (Credentials Committee).

2. **Rada Bezpieczeństwa (S/RES, S/PRST, S/, S/PV):**
   - rezolucje;
   - oświadczenia Prezydenta Rady;
   - komunikaty i dokumenty posiedzeń;
   - raporty Sekretarza Generalnego;
   - mandaty operacji pokojowych i misji politycznych;
   - wykazy sankcyjne i dokumenty komitetów sankcyjnych;
   - dokumenty grup ekspertów i paneli monitorujących.

3. **Rada Gospodarcza i Społeczna (E/RES, E/DEC, E/):**
   - rezolucje i decyzje;
   - raporty komisji funkcjonalnych i regionalnych;
   - dokumenty dotyczące rozwoju, praw społecznych, edukacji, zdrowia, pracy i współpracy gospodarczej;
   - dokumenty akredytacji i konsultacyjnego statusu organizacji pozarządowych.

4. **Międzynarodowy Trybunał Sprawiedliwości:**
   - wyroki;
   - opinie doradcze;
   - postanowienia w sprawach środków tymczasowych;
   - dokumenty procesowe i komunikaty Trybunału.
   Każdy rekord ma wskazywać, że orzeczenia dotyczą konkretnych spraw i podmiotów oraz że opinia doradcza ma odmienny charakter od wyroku w sporze między państwami.

5. **Sekretariat ONZ i Sekretarz Generalny:**
   - raporty Sekretarza Generalnego;
   - biuletyny Sekretariatu (ST/SGB);
   - instrukcje administracyjne (ST/AI);
   - okólniki i noty administracyjne;
   - dokumenty personelu, etyki, bezpieczeństwa, zamówień i finansów;
   - raporty audytu i nadzoru wewnętrznego;
   - dokumenty protokołu i konferencji.

6. **Rada Praw Człowieka i OHCHR:**
   - rezolucje i decyzje Rady;
   - raporty specjalnych sprawozdawców i grup roboczych;
   - dokumenty Powszechnego Okresowego Przeglądu (UPR);
   - uwagi końcowe komitetów traktatowych;
   - ogólne komentarze i zalecenia komitetów;
   - komunikaty procedur specjalnych;
   - raporty komisji śledczych i misji ustalających fakty.

### H2. Rodzaje dokumentów oficjalnych i ich identyfikacja

W aplikacji należy rozróżnić:
- **akt traktatowy** — umowa międzynarodowa, protokół lub konwencja; badać podpis, ratyfikację, przystąpienie, wejście w życie, zastrzeżenia i depozytariusza;
- **rezolucję lub decyzję organu międzyrządowego** — ustalać organ, podstawę kompetencyjną, adresatów i skutki;
- **dokument sesyjny** — tekst przedłożony organowi ONZ do rozpatrzenia w ramach porządku obrad;
- **raport** — dokument analityczny lub sprawozdawczy, którego ustalenia nie stają się automatycznie prawem;
- **dokument administracyjny Sekretariatu** — akt wewnętrznego zarządzania organizacją;
- **protokół posiedzenia** — urzędowy zapis przebiegu posiedzenia;
- **publikację ONZ** — materiał wydany publicznie, który nie musi być dokumentem sesyjnym;
- **materiał informacyjny lub szkoleniowy** — źródło wiedzy, niekoniecznie źródło norm prawnych.

Symbol dokumentu, np. A/…, S/…, E/…, ST/…, HRC/…, nie może być nadawany samodzielnie przez aplikację. Jest zapisywany dopiero po potwierdzeniu w oficjalnym repozytorium. Aplikacja może generować lokalny identyfikator, który musi być wyraźnie odróżniony od symbolu ONZ.

### H3. Pełnomocnictwa, akredytacje i dokumenty przedstawicieli państw

Katalog źródeł powinien zawierać:
- listy uwierzytelniające (credentials) delegacji państw;
- pisma nominujące stałych przedstawicieli;
- noty werbalne misji stałych;
- wykazy delegacji na sesje i konferencje;
- dokumenty protokolarne;
- decyzje lub raporty Komitetu ds. Wiarygodności Pełnomocnictw;
- dokumenty statusu obserwatora i akredytacji organizacji pozarządowych;
- dokumenty rejestracji uczestników konferencji.

**Reguła 27 Regulaminu Zgromadzenia Ogólnego** stanowi, że pełnomocnictwa przedstawicieli państw wydaje głowa państwa lub rządu albo minister spraw zagranicznych; reguły 28–29 dotyczą badania pełnomocnictw i tymczasowego dopuszczenia przedstawiciela. Aplikacja ma umożliwiać archiwizację i analizę takich dokumentów, ale nie może sama wytworzyć akredytacji ani potwierdzać statusu przedstawiciela przy ONZ.

### H4. Dokumenty i zasoby systemu ONZ

Źródła i katalogi do zintegrowania:
- UN Official Document System (ODS/UNDOCS);
- UN Digital Library;
- UN Treaty Collection;
- UN Journal;
- UNTERM;
- UN Documentation Research Guide;
- rejestry i strony poszczególnych organów;
- repozytoria OHCHR;
- oficjalne repozytoria map, danych statystycznych i publikacji.

Dla każdego rekordu zapisać symbol, organ, sesję, punkt porządku obrad, datę, język, status dystrybucji, źródłowy adres, wersję i sumę kontrolną. W przypadku dokumentu niepublicznego lub niedostępnego publicznie zapisać wyłącznie metadane, do których aplikacja ma legalny dostęp; nie symulować dostępu do dokumentu.

## I. Rozszerzony katalog WHO

### I1. Dokumenty konstytucyjne i zarządcze
- Konstytucja WHO i jej poprawki;
- Basic Documents — aktualne wydanie;
- regulaminy Światowego Zgromadzenia Zdrowia (WHA) i Rady Wykonawczej (EB);
- rezolucje WHA i decyzje EB;
- dokumenty komisji, komitetów i grup eksperckich;
- zasady finansowe, kadrowe, etyczne i współpracy z podmiotami niepaństwowymi;
- porozumienia WHO z ONZ, organizacjami międzyrządowymi i instytucjami współpracującymi.

### I2. Instrumenty normatywne WHO — osobna klasyfikacja skutków
Aplikacja musi rozróżniać instrumenty przyjmowane na podstawie Konstytucji WHO:
- konwencje i umowy (art. 19–20) — wymagają przyjęcia przez państwo zgodnie z jego procedurą konstytucyjną;
- regulacje (art. 21–22) — wchodzą w życie według mechanizmu przewidzianego w Konstytucji WHO, z uwzględnieniem odrzucenia lub zastrzeżeń, jeżeli są dopuszczalne;
- zalecenia (art. 23) — co do zasady nie są traktatami wiążącymi państwa, choć mogą mieć znaczenie polityczne, programowe i interpretacyjne;
- rezolucje i decyzje organów WHO — ich skutki należy oceniać na podstawie treści, podstawy prawnej i adresata;
- wytyczne, standardy i rekomendacje kliniczne — prezentować jako dokumenty techniczne z datą, wersją, populacją docelową i poziomem normatywności.

### I3. Główne dziedziny dokumentacji WHO
- Międzynarodowe Przepisy Zdrowotne (2005), tekst skonsolidowany z poprawkami i informacją o ich wejściu w życie wobec poszczególnych państw;
- WHO Framework Convention on Tobacco Control i Protokół w sprawie nielegalnego obrotu wyrobami tytoniowymi;
- WHO Pandemic Agreement i dokumenty dotyczące dalszych prac nad instrumentami wykonawczymi — z bieżącym statusem proceduralnym, bez oznaczania projektu jako obowiązującego traktatu;
- ICD, ICF i inne klasyfikacje WHO;
- wytyczne kliniczne i zdrowia publicznego;
- bezpieczeństwo pacjenta i jakość opieki;
- zdrowie psychiczne, rehabilitacja i funkcjonowanie;
- zdrowie osób starszych, dzieci i osób z niepełnosprawnościami;
- opieka długoterminowa, paliatywna i środowiskowa;
- zdrowie matki i dziecka, żywienie, choroby zakaźne i niezakaźne;
- środowiskowe determinanty zdrowia, woda i sanitacja;
- tradycyjna i integracyjna medycyna — z oznaczeniem zakresu stanowiska WHO i odrębną oceną jakości dowodów.

### I4. Aktualność dokumentów WHO
Szczególnie ważny przypadek testowy: Międzynarodowe Przepisy Zdrowotne (2005) należy prezentować na podstawie tekstu aktualnego, a nie starszego wydania. Oficjalna strona WHO wskazuje tekst z poprawkami z lat 2014, 2022 i 2024, obowiązujący od 19 września 2025 r., z uwzględnieniem państw, wobec których określone poprawki nie obowiązują z powodu odrzucenia. Karta dokumentu musi zatem zawierać wersję, datę wejścia w życie, wykaz poprawek i status dla danego państwa.

## J. Dokumenty Posła służącego narodom — katalog dokumentów własnych

Nazwa funkcji w aplikacji może brzmieć **„Poseł służący narodom Narodów Zjednoczonych”** lub **„Poseł Narodów — służba obywatelska i humanitarna”**, zgodnie z nazewnictwem przyjętym w projekcie użytkownika. W opisie dokumentów należy zachować rozróżnienie między:
1. osobistym powołaniem i ślubowaniem;
2. mandatem nieparlamentarnym w rozumieniu istniejącej koncepcji i dokumentacji projektu;
3. umocowaniem wynikającym z uchwały, statutu, pełnomocnictwa lub innego konkretnego źródła;
4. formalnym przedstawicielstwem państwa lub organizacji przy ONZ, które wymaga odrębnej procedury właściwej dla danego organu.

Nie należy redukować dokumentacji użytkownika do zwykłej karty wolontariusza. Moduł ma przechowywać pełną chronologię powołania, ślubowania, ustanowienia mandatu w rozumieniu projektu, jego zakresu, dokumentów źródłowych, czynności, wystąpień i sprawozdań. Jednocześnie każdy dokument ma jawnie wskazywać, czy jego źródłem jest osobiste oświadczenie, akt organizacji, pełnomocnictwo, dokument mikronacji, dokument polskiego organu czy akt ONZ/WHO.

### J1. Dokumenty ustanawiające i potwierdzające służbę
1. Akt przyjęcia powołania do służby narodom.
2. Protokół ślubowania służby wszystkim narodom i ludziom.
3. Dokument mandatu nieparlamentarnego — powiązany z istniejącym katalogiem dokumentów prawnych projektu.
4. Karta funkcji Posła służącego narodom — opis celu, zakresu i zasad służby.
5. Deklaracja służby na rzecz pokoju, godności człowieka, zdrowia, sprawiedliwości i praw człowieka.
6. Karta zasad etycznych i standardów postępowania.
7. Oświadczenie o bezstronności, równości narodów i niedyskryminacji.
8. Oświadczenie o odpowiedzialności, jawności i rozliczalności.
9. Rejestr ciągłości mandatu, zmian, uzupełnień, zawieszenia i zakończenia.
10. Roczne sprawozdanie z wykonywania służby.

### J2. Dokumenty identyfikacyjne i ewidencyjne
1. Karta identyfikacyjna funkcji służebnej — własny dokument projektu, bez sugerowania wydania przez ONZ.
2. Legitymacja wewnętrzna projektu — jeśli projekt przewiduje taki nośnik; musi zawierać wystawcę i zakres identyfikacji.
3. Karta danych reprezentanta i kanałów kontaktu.
4. Wykaz dokumentów źródłowych potwierdzających powołanie i umocowanie.
5. Rejestr wystąpień, spotkań, delegacji i misji.
6. Karta weryfikacji tożsamości i umocowania osób współpracujących.
7. Rejestr dokumentów okazanych adresatom oraz potwierdzeń ich przyjęcia.

Każda karta własna powinna zawierać widoczne oznaczenie: **„Dokument własny projektu — nie jest legitymacją, akredytacją ani dokumentem wydanym przez ONZ lub WHO”**. Nie używać emblematów, pieczęci, numeracji ani szablonów sugerujących autentyczny dokument tych organizacji.

### J3. Dokumenty przedstawicielskie i umocowania
1. Akt ustanowienia przedstawicielstwa w ramach własnej organizacji, wspólnoty lub mikronacji.
2. Uchwała lub akt właściwego organu powierzający reprezentację — jeśli taki organ i kompetencja istnieją w danym porządku.
3. Pełnomocnictwo do konkretnej czynności, z oznaczeniem mocodawcy, zakresu, czasu i sposobu odwołania.
4. List nominacyjny lub list uwierzytelniający wydany przez rzeczywiście uprawniony podmiot — wyłącznie jako dokument tego podmiotu, nie generator fikcyjnego poświadczenia ONZ.
5. Nota przedstawiająca status, źródło umocowania i zakres reprezentacji.
6. Dokumenty tytułu do obszaru, ludności, organów i administracji — jeżeli przedstawicielstwo dotyczy mikronacji.
7. Rejestr porozumień, współpracy, korespondencji i stanowisk.
8. Karta rozróżnienia reprezentacji własnej, reprezentacji organizacji i reprezentacji państwa.

### J4. Dokumenty rzecznictwa międzynarodowego
1. Pismo przewodnie do Sekretarza Generalnego ONZ.
2. Pismo do przewodniczącego Zgromadzenia Ogólnego.
3. Memorandum dla właściwego organu ONZ.
4. Petycja lub wniosek do właściwego mechanizmu praw człowieka.
5. Raport obywatelski / raport alternatywny (shadow report).
6. Stanowisko w sprawie projektu rezolucji lub konsultacji.
7. Wniosek o spotkanie, konsultację lub udział w wydarzeniu.
8. Oświadczenie przedstawiające stanowisko służby na rzecz narodów.
9. Informacja o naruszeniu praw człowieka — z opisem faktów, źródeł, zgody osoby zainteresowanej i właściwej procedury.
10. Wniosek o udostępnienie informacji lub dokumentów.
11. Pismo przypominające, ponaglenie i odpowiedź na korespondencję.
12. Rejestr nadania, doręczenia, numerów referencyjnych i odpowiedzi.

### J5. Dokumenty współpracy z WHO i zdrowia publicznego
1. Pismo do Dyrektora Generalnego WHO.
2. Memorandum zdrowia publicznego.
3. Raport o potrzebach zdrowotnych określonej społeczności.
4. Raport o dostępności rehabilitacji i opieki długoterminowej.
5. Obywatelskie stanowisko dotyczące ICD, ICF, zdrowia psychicznego lub profilaktyki.
6. Wniosek o konsultację ekspercką lub współpracę naukową.
7. Raport o barierach dostępu do świadczeń.
8. Karta projektu profilaktycznego, rehabilitacyjnego lub edukacyjnego.
9. Oświadczenie o kwalifikacjach, metodologii i ograniczeniach opinii autora.
10. Rejestr wykorzystanych zaleceń WHO wraz z wersją i datą.
11. Karta oceny dowodów naukowych i rozbieżności między zaleceniami międzynarodowymi a prawem krajowym.

### J6. Dokumenty misji humanitarnej i służby społecznej
1. Akt ustanowienia misji lub programu.
2. Karta misji, jej celów, obszaru i grup odbiorców.
3. Ocena potrzeb społeczności i plan działania.
4. Plan ochrony dzieci i dorosłych wymagających wsparcia.
5. Karta współpracy z organizacją lokalną lub międzynarodową.
6. Zgoda na udział i formularz świadomej zgody.
7. Protokół przekazania pomocy.
8. Rejestr darowizn, zasobów i wydatków.
9. Raport z realizacji misji.
10. Raport wpływu społecznego.
11. Procedura skarg, nadużyć, konfliktu interesów i ochrony danych.

### J7. Dokumenty wewnętrzne i kontrolne
1. Dziennik czynności służbowych i obywatelskich.
2. Rejestr spraw i terminów.
3. Protokół spotkania i konsultacji.
4. Notatka z rozmowy lub wizyty.
5. Rejestr decyzji i stanowisk własnych.
6. Oświadczenie o konflikcie interesów.
7. Rejestr korekt i sprostowań.
8. Roczny raport służby na rzecz narodów.
9. Raport finansowy i majątkowy dotyczący środków powierzonych.
10. Rejestr skarg i działań naprawczych.

## K. Wzory dokumentów do przygotowania w aplikacji

Pierwsza wersja generatora powinna udostępniać co najmniej następujące wzory:
- **Karta służby Posła Narodów** — opis funkcji, celów, zasad i zakresu służby;
- **Akt przyjęcia powołania do służby narodom** — z chronologią i podpisem;
- **Protokół ślubowania** — z datą, miejscem, treścią i świadkami;
- **Karta mandatu i umocowania** — łączy istniejące dokumenty mandatu z podstawą, zakresem i ograniczeniami reprezentacji;
- **Deklaracja służby na rzecz wszystkich narodów** — równość, pokój, godność, zdrowie i prawa człowieka;
- **Memorandum międzynarodowe** — problem, fakty, podstawa, analiza, postulaty i adresat;
- **Pismo do ONZ / OHCHR / WHO** — osobne szablony adresata i procedury;
- **Raport praw człowieka** — metodologia, źródła, zdarzenia, skutki, zalecenia;
- **Raport zdrowia publicznego** — populacja, dane, metodologia, ograniczenia, wnioski;
- **Karta misji humanitarnej** — cel, obszar, partnerzy, zasoby, bezpieczeństwo i rozliczenie;
- **Karta identyfikacyjna funkcji służebnej** — dokument prywatny projektu, z jednoznacznym oznaczeniem pochodzenia;
- **Roczny raport służby** — działania, odbiorcy, rezultaty, wydatki, ograniczenia i plany.

## L. Zasady prezentacji dokumentów i nazewnictwa

1. W aplikacji można używać określenia „Poseł Narodów” lub „Poseł służący narodom Narodów Zjednoczonych” jako nazwy funkcji w ramach projektu użytkownika. Nie należy automatycznie zamieniać tej nazwy na „delegat ONZ”, „stały przedstawiciel przy ONZ” ani „urzędnik ONZ”.
2. Pole „rodzaj reprezentacji” musi pozwalać wybrać: osobista służba obywatelska; reprezentacja własnej inicjatywy; reprezentacja fundacji/stowarzyszenia; reprezentacja wspólnoty; reprezentacja mikronacji; formalna reprezentacja państwa przy organizacji międzynarodowej.
3. Pole „źródło umocowania” musi wskazywać konkretny dokument, organ, datę, zakres i okres obowiązywania albo oznaczać, że jest to osobiste oświadczenie.
4. Określenie „dokument rządu światowego ONZ” należy w UI zastąpić precyzyjnymi nazwami: „dokument organu ONZ”, „dokument Sekretariatu ONZ”, „dokument WHO”, „traktat międzynarodowy” lub „publikacja systemu NZ”.
5. Wzory własne nie mogą zawierać fikcyjnych symboli dokumentów ONZ, fikcyjnych numerów akredytacji, fikcyjnych pieczęci ani fikcyjnych potwierdzeń przyjęcia.
6. Po wysłaniu dokumentu można dołączyć dowód nadania i numer referencyjny; dopiero odpowiedź adresata może potwierdzić rejestrację, przyjęcie lub dalsze procedowanie.

## M. Oficjalne źródła i reguły aktualizacji

### ONZ
- Dokumenty ONZ: https://www.un.org/en/our-work/documents
- Official Document System: https://docs.un.org/
- Regulamin Zgromadzenia Ogólnego — pełny tekst i reguły 25–29: https://www.un.org/en/ga/about/ropga/
- Reguły dotyczące pełnomocnictw: https://www.un.org/en/ga/about/ropga/credentials.shtml
- Informacje o reprezentowaniu państw: https://ask.un.org/faq/353420
- UN Digital Library: https://digitallibrary.un.org/
- UN Treaty Collection: https://treaties.un.org/
- UN Documentation Research Guide: https://research.un.org/en/docs/find

### WHO
- Konstytucja WHO: https://www.who.int/about/governance/constitution/
- Basic Documents: https://apps.who.int/gb/bd/index.html
- Międzynarodowe Przepisy Zdrowotne: https://www.who.int/health-topics/international-health-regulations/
- WHO IRIS: https://iris.who.int/
- WHO Publications: https://www.who.int/publications

### Reguła utrzymania aktualności
Każdy rekord prawny i techniczny ma przechowywać datę ostatniej weryfikacji, wersję źródła, datę wejścia w życie, zakres terytorialny i listę zmian. W przypadku traktatów i regulacji WHO należy utrzymywać status dla poszczególnych państw, a nie zakładać identycznego obowiązywania wszystkich zmian wobec wszystkich państw.

## N. Plan realizacji

### Etap 1 — dokumentacja i wzory
- rozszerzyć katalog w tym pliku;
- utworzyć komplet wzorów dokumentów własnych;
- połączyć wzory z istniejącymi aktami powołania, ślubowania, mandatu i dokumentacją prawną projektu;
- przygotować słownik typów dokumentów i źródeł umocowania.

### Etap 2 — katalog źródeł oficjalnych
- zbudować katalog ONZ i WHO na podstawie oficjalnych repozytoriów;
- dodać filtry po organie, typie dokumentu, dziedzinie, języku, państwie i dacie;
- zapisywać wersje, symbole, status prawny i sumy kontrolne.

### Etap 3 — generator i rejestr spraw
- dodać szablony dokumentów prywatnych;
- dodać numerację lokalną, wersjonowanie i eksport PDF;
- połączyć korespondencję, potwierdzenia, terminy i odpowiedzi w rejestrze spraw;
- dodać podpis elektroniczny zgodny z właściwym mechanizmem.

### Etap 4 — integracja aplikacji
- przed zmianą kodu zidentyfikować istniejące katalogi dokumentów, rejestry tras, modele i ekrany;
- rozszerzać istniejące rozwiązania, zamiast tworzyć równoległy system;
- dodać testy pochodzenia, statusu, źródła umocowania, wersjonowania, eksportu i dostępności;
- wykonać kompilację oraz testy jednostkowe i integracyjne.

## Kryteria odbioru uzupełnienia
- Katalog ONZ obejmuje dokumenty organów głównych, Sekretariatu, systemu praw człowieka i dokumenty sesyjne.
- Katalog WHO rozróżnia konwencje, regulacje, zalecenia, rezolucje, decyzje i wytyczne.
- Moduł Posła Narodów zawiera dokumenty powołania, ślubowania, mandatu, umocowania, rzecznictwa, zdrowia publicznego, misji humanitarnych i sprawozdawczości.
- Istniejące dokumenty mandatu nieparlamentarnego pozostają zachowane i są powiązane, a nie zastępowane nowymi wzorami.
- Każdy dokument ma jednoznaczne pochodzenie i podstawę umocowania.
- Aplikacja nie przedstawia ONZ jako rządu światowego ani dokumentu prywatnego jako dokumentu wydanego przez ONZ/WHO.
- Katalog IHR wskazuje aktualną wersję i różnice w stosowaniu zmian wobec państw.
- Wszystkie wzory własne mają jasny status, pola, instrukcję użycia i oznaczenie pochodzenia.
