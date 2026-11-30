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
