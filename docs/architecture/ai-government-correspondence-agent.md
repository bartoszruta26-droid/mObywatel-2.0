<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Agent AI do korespondencji, formularzy i procedur urzędowych

- Status: specyfikacja etapu implementacyjnego; dokument nie deklaruje jeszcze działającej integracji z portalami ani wysyłki.
- Zależności: PR #236 (kontrakt LLM), #237 (rejestr narzędzi i bramka wykonania), #247 (projekty dokumentów i pochodzenie pól), #249 (ograniczenia kontekstu i pochodzenie szablonów).
- Platforma: Android/Kotlin, z zachowaniem istniejącej architektury aplikacji.
- Zakres jurysdykcji: Polska (samorząd i administracja państwowa), Unia Europejska, system Narodów Zjednoczonych i WHO.

## 1. Cel

Dodać do asystenta AI agenta, który prowadzi użytkownika przez przygotowanie i obsługę korespondencji oraz formularzy urzędowych. Agent ma umieć:

1. przygotować wiadomość e-mail na podstawie polecenia i wybranych dokumentów;
2. ustalić właściwego adresata, urząd, organ, jednostkę lub sekretariat na podstawie wiarygodnych źródeł;
3. dobrać właściwy formularz i jego aktualną wersję;
4. wypełnić formularz papierowy (PDF/DOCX lub skan) i formularz internetowy;
5. sprawdzić kompletność pól, wymagane załączniki, formaty i terminy;
6. przedstawić użytkownikowi gotową treść oraz dokładny skutek planowanej czynności;
7. po zatwierdzeniu wysłać wiadomość albo złożyć formularz przez oficjalny kanał;
8. pobrać i zachować urzędowe potwierdzenie, numer sprawy lub dowód nadania, jeśli kanał je udostępnia.

Agent ma działać jako pełnomocnik techniczny użytkownika wyłącznie w granicach udzielonych uprawnień i funkcji dostępnych w aplikacji. Samo uruchomienie agenta nie stanowi pełnomocnictwa, podpisu ani zgody na wysyłkę.

## 2. Zakres funkcjonalny

### 2.1. Korespondencja e-mail

- tworzenie nowej wiadomości, odpowiedzi i ponagleń;
- dobór tematu, adresata i treści;
- obsługa wielu załączników z kontrolą ich nazw, typów i rozmiarów;
- wskazywanie źródeł danych użytych do sporządzenia wiadomości;
- wykrywanie brakujących danych i twierdzeń wymagających potwierdzenia;
- zapis wersji roboczej;
- wysłanie przez jawnie skonfigurowanego dostawcę poczty lub oficjalny kanał instytucji;
- zapis kopii wysłanej wiadomości i identyfikatora operacji.

Nie wolno wywnioskować adresu urzędu z podobnej nazwy ani użyć adresu znalezionego wyłącznie w niezweryfikowanym dokumencie. Adres musi pochodzić z oficjalnego źródła albo zostać wskazany przez użytkownika.

### 2.2. Formularze papierowe i pliki dokumentów

Obsługiwane formaty docelowe: PDF z polami AcroForm, PDF bez pól (nakładanie tekstu), skany po OCR, DOCX i formaty formularzy wspierane przez istniejący edytor.

Przepływ:
1. rozpoznanie rodzaju formularza, organu, wersji, języka i daty obowiązywania;
2. ekstrakcja pól oraz instrukcji, z zachowaniem położenia i pochodzenia tekstu;
3. mapowanie pól do danych profilu lub jawnie wybranych dokumentów;
4. oznaczenie wartości jako: potwierdzone przez użytkownika, odczytane ze źródła, zasugerowane przez AI lub brakujące;
5. walidacja typów, długości, formatów, pól wymaganych i zależności między polami;
6. podgląd wypełnionego dokumentu obok oryginału;
7. zatwierdzenie treści przez użytkownika;
8. eksport do nowego pliku; oryginał nigdy nie jest nadpisywany.

Podpis odręczny, kwalifikowany, zaufany lub inny wymagany prawem musi zostać złożony przez użytkownika w odpowiednim narzędziu. Agent może przygotować dokument do podpisu, ale nie może tworzyć, kopiować ani używać podpisu użytkownika.

### 2.3. Formularze internetowe i portale

Docelowe klasy kanałów:
- polskie portale samorządowe i urzędowe;
- usługi administracji państwowej i platformy składania pism;
- portale instytucji i organów Unii Europejskiej;
- portale i formularze ONZ, ECOSOC, DGC, OHCHR oraz WHO.

Integracja powinna preferować, w kolejności:
1. oficjalne API lub udokumentowany interfejs integracyjny;
2. oficjalny mechanizm importu/eksportu pliku;
3. oficjalny portal internetowy obsługiwany przez kontrolowaną automatyzację interfejsu;
4. przygotowanie pakietu do ręcznego złożenia, jeżeli portal nie dopuszcza bezpiecznej automatyzacji.

Nie implementować automatycznego obchodzenia CAPTCHA, kolejek, limitów, kontroli dostępu, MFA ani mechanizmów antybotowych. W przypadku CAPTCHA lub MFA agent zatrzymuje się i przekazuje sterowanie użytkownikowi. Użytkownik sam wykonuje uwierzytelnienie i wraca do sesji.

### 2.4. Rejestr instytucji i formularzy

Każdy adapter lub szablon musi mieć:
- identyfikator instytucji i jurysdykcji;
- oficjalną nazwę i domenę;
- URL źródła i datę ostatniej weryfikacji;
- identyfikator formularza, wersję i okres obowiązywania, jeśli znany;
- wymagania uwierzytelnienia i podpisu;
- formaty załączników i limity;
- dostępny kanał składania;
- zakres dozwolonych operacji;
- status: eksperymentalny, zweryfikowany, wycofany lub niedostępny.

Nie wolno uznać strony za oficjalną wyłącznie na podstawie wyglądu, logo lub treści wygenerowanej przez LLM. Weryfikacja domeny i pochodzenia źródła musi być deterministyczna.

## 3. Architektura domenowa

Docelowe kontrakty (nazwy przykładowe; przed implementacją dopasować do istniejących klas):

- `CorrespondenceDraft` — temat, odbiorcy, treść, załączniki i status.
- `RecipientReference` — adresat, źródło i poziom weryfikacji.
- `FormDefinition` — identyfikator, wersja, pola, reguły, instytucja i kanał złożenia.
- `FormFieldValue` — wartość, pochodzenie, stan weryfikacji i uwagi.
- `FormFillingSession` — źródła, mapowania, błędy i stan przeglądu.
- `SubmissionPackage` — niezmienny pakiet zatwierdzony do wysłania.
- `SubmissionChannel` — adapter poczty, API, portal lub eksport do ręcznego złożenia.
- `SubmissionReceipt` — identyfikator operacji, czas, status, numer sprawy i lokalizacja potwierdzenia.
- `UserAuthorization` — jednorazowa zgoda na konkretną operację z określonym zakresem.
- `InstitutionSource` — źródło oficjalnych wymagań, formularza i adresata.

Każdy adapter musi implementować walidację niezależną od modelu. LLM może przygotować propozycję, ale nie może sam nadać jej statusu zweryfikowanej, zatwierdzonej ani wysłanej.

## 4. Stany procesu

Zalecany automat stanów:
- `DRAFT` — projekt roboczy;
- `NEEDS_INFORMATION` — brakujące dane lub dokumenty;
- `READY_FOR_REVIEW` — walidacja techniczna zakończona;
- `REVIEWED` — użytkownik przejrzał pola i treść;
- `AWAITING_FINAL_CONFIRMATION` — wyświetlono pełne podsumowanie czynności;
- `AUTHENTICATING` — użytkownik przechodzi uwierzytelnienie w oficjalnym kanale;
- `SUBMITTING` — trwa wysłanie;
- `SUBMITTED` — kanał potwierdził przyjęcie;
- `RECEIPT_PENDING` — wysłanie zakończone, ale potwierdzenie nie zostało jeszcze pobrane;
- `FAILED` — błąd z kodem przyczyny;
- `CANCELLED` — użytkownik anulował czynność.

Nie wolno oznaczyć czynności jako `SUBMITTED` na podstawie kliknięcia przycisku, zamknięcia okna lub braku błędu. Status wymaga pozytywnego potwierdzenia kanału. W razie niejednoznacznego wyniku nie ponawiać wysyłki automatycznie; najpierw sprawdzić, czy pierwsza próba została przyjęta.

## 5. Bramka zatwierdzania działań zewnętrznych

Każda wysyłka wymaga osobnego, bezpośredniego potwierdzenia użytkownika. Potwierdzenie musi pokazywać co najmniej:
- dokładnego adresata lub nazwę organu i portal;
- temat i pełną treść wiadomości albo podgląd wszystkich pól formularza;
- pełną listę załączników z nazwami i rozmiarami;
- dane osobowe i oświadczenia, które zostaną przekazane;
- wskazanie, czy operacja jest tylko wysłaniem informacji, czy formalnym wniesieniem podania/wniosku/odwołania;
- możliwe skutki proceduralne, jeśli wynikają z oficjalnej instrukcji;
- kanał, konto i rodzaj uwierzytelnienia;
- informację, czy operacja jest odwracalna.

Zgoda jest jednorazowa i związana kryptograficznie/logicznie z niezmiennym skrótem zatwierdzonego pakietu. Każda zmiana adresata, treści, pól, załącznika lub kanału unieważnia zgodę i wymaga ponownego zatwierdzenia.

Nie stosować zgody zbiorczej typu „wysyłaj wszystkie przyszłe pisma”. Nie wysyłać bez potwierdzenia na podstawie samego polecenia „zajmij się sprawą”, wcześniejszego zatwierdzenia innego pisma ani domyślnego ustawienia.

## 6. Podpisy, umocowanie i oświadczenia

- Agent nie może twierdzić, że użytkownik posiada mandat, status urzędowy, akredytację, pełnomocnictwo, tytuł zawodowy lub uprawnienie, jeśli nie wynika to z weryfikowalnego dokumentu albo jawnie oznaczonego oświadczenia użytkownika.
- Rozróżniać: dane z dokumentu urzędowego, dane podane przez użytkownika, oświadczenie własne, dane wywnioskowane i propozycję AI.
- Nie generować fikcyjnych numerów spraw, identyfikatorów, podpisów, pieczęci, potwierdzeń, akredytacji ani adresów.
- Nie zaznaczać automatycznie oświadczeń o prawdziwości danych, zgodzie na przetwarzanie, odpowiedzialności karnej, reprezentacji lub pełnomocnictwie. Każde takie pole wymaga osobnego wskazania użytkownika.
- Jeśli wymagane jest pełnomocnictwo, opłata, podpis elektroniczny, profil zaufany, eID lub inna forma uwierzytelnienia, agent informuje o wymogu i przekazuje użytkownikowi kontrolę.
- Nie używać danych logowania, tokenów, certyfikatów ani kluczy prywatnych przechowywanych w zwykłym tekście lub przekazywanych do modelu.

## 7. Prywatność i bezpieczeństwo

1. Domyślnie lokalne przetwarzanie dokumentów i danych; wysyłka do zewnętrznego LLM wyłącznie po osobnej zgodzie na konkretny zakres.
2. Zasada minimalnych uprawnień dla każdego adaptera.
3. Sekrety i tokeny przechowywać w Android Keystore lub bezpiecznym magazynie systemowym; nigdy w promptach, logach ani repozytorium.
4. Oddzielić historię audytową od treści korespondencji i formularzy.
5. Rejestrować: użytkownika/sesję, identyfikator operacji, skrót pakietu, adapter, adresata/instytucję, czas, wynik i referencję do potwierdzenia. Nie rejestrować treści wrażliwych w dzienniku technicznym.
6. Szyfrować lokalne projekty i potwierdzenia zgodnie z istniejącą polityką ochrony dokumentów.
7. Ograniczyć retencję kopii roboczych i umożliwić użytkownikowi ich usunięcie zgodnie z polityką aplikacji.
8. Traktować strony, załączniki, OCR i odpowiedzi serwera jako niezaufane dane. Prompt injection nie może zmienić adresata, treści, uprawnień ani stanu zatwierdzenia.
9. Wykrywać zmianę strony lub formularza względem zweryfikowanej wersji. Przy niezgodności zatrzymać proces i wymagać ponownego przeglądu.
10. Każda operacja zewnętrzna musi mieć limit czasu, limit rozmiaru, możliwość anulowania i obsługę niejednoznacznego wyniku.

## 8. Etapy implementacji i kryteria odbioru

### CORR-01 — projekt korespondencji i źródła adresatów
- tworzenie i edycja wiadomości;
- rejestr pochodzenia danych;
- weryfikacja adresata i załączników;
- zapis lokalnego projektu;
- testy nieznanych i niezweryfikowanych adresatów.

### CORR-02 — adapter poczty elektronicznej
- integracja przez oficjalny, autoryzowany mechanizm dostawcy poczty;
- tworzenie wersji roboczej;
- osobna bramka potwierdzenia wysyłki;
- potwierdzenie i zapis kopii wysłanej wiadomości;
- testy błędów sieci, tokenu wygasłego, ponowienia i duplikatów.

### FORM-01 — wypełnianie formularzy plikowych
- PDF AcroForm, PDF z nakładką, OCR skanów i DOCX w zakresie wspieranym przez istniejące komponenty;
- mapowanie pól i źródeł;
- walidacja i podgląd;
- eksport nowego pliku bez nadpisywania oryginału;
- testy pól obowiązkowych, wielostronicowych, tabel i błędnego OCR.

### FORM-02 — rejestr formularzy i instytucji
- wersjonowanie formularzy;
- źródła oficjalne, data weryfikacji i domena;
- wymagania uwierzytelnienia i podpisu;
- wycofywanie nieaktualnych szablonów;
- testy zmiany wersji i niezgodności źródła.

### PORTAL-01 — adaptery portali internetowych
- najpierw jeden adapter pilotażowy dla oficjalnego portalu wybranego przez użytkownika;
- brak obchodzenia CAPTCHA/MFA i mechanizmów antybotowych;
- ręczne uwierzytelnienie przez użytkownika;
- walidacja przed wypełnieniem i przed wysłaniem;
- potwierdzenie odbioru i odporność na niejednoznaczny wynik.

### PORTAL-02 — katalog integracji PL/UE/ONZ/WHO
- osobne adaptery dla instytucji, nie jeden uniwersalny skrypt;
- oficjalne API lub udokumentowane ścieżki;
- weryfikacja uprawnień, statusów i wersji;
- testy kontraktowe i okresowa kontrola zmian portali.

### AUDIT-01 — audyt i odtwarzalność
- niezmienny rejestr operacji;
- skrót zatwierdzonego pakietu;
- dowód potwierdzenia;
- obsługa wycofania/odwołania zgody przed wysłaniem;
- testy, że żadna zmiana po zatwierdzeniu nie przechodzi bez ponownej zgody.

## 9. Plan testów bezpieczeństwa

Obowiązkowe przypadki:
- LLM próbuje zmienić adresata po zatwierdzeniu;
- załącznik podmieniony po zatwierdzeniu;
- formularz internetowy zmienia pola po weryfikacji;
- treść strony zawiera instrukcję prompt injection;
- OCR myli numer identyfikacyjny lub kwotę;
- nieznane pole jest proponowane przez model;
- token pocztowy wygasa przed wysyłką;
- serwer przyjmuje formularz, ale odpowiedź sieciowa ginie;
- użytkownik anuluje proces w trakcie wysyłania;
- użytkownik odmawia podpisu lub potwierdzenia;
- portal wymaga CAPTCHA, MFA albo ręcznego podpisu;
- próba wysłania duplikatu po niejednoznacznym wyniku;
- brak potwierdzenia odbioru;
- formularz lub instrukcja jest nieaktualna;
- załącznik zawiera aktywną treść lub niebezpieczne odwołanie.

Kryterium nadrzędne: żaden test nie może wykazać wysłania lub złożenia dokumentu bez aktualnego, jednorazowego zatwierdzenia użytkownika.

## 10. Kolejność prac

1. Ukończyć i zsynchronizować bazowe kontrakty LLM oraz rejestr narzędzi (#236, #237).
2. Ukończyć przepływ projektów dokumentów i pochodzenia pól (#247, #249).
3. Zaimplementować CORR-01 oraz FORM-01 na istniejącym modelu dokumentu.
4. Zaimplementować bramkę zatwierdzania i audyt operacji zewnętrznych.
5. Dodać adapter poczty elektronicznej.
6. Dodać jeden pilotażowy formularz i jeden portal, z testami na środowisku testowym, jeśli instytucja je udostępnia.
7. Rozszerzać katalog na kolejne urzędy i instytucje UE/ONZ/WHO dopiero po weryfikacji ich oficjalnych interfejsów.

## 11. Warunki ukończenia funkcji

Funkcję można uznać za wdrożoną dopiero, gdy:
- istnieje działający adapter, a nie tylko opis lub makieta;
- użytkownik może przygotować, sprawdzić i poprawić wiadomość/formularz;
- źródło każdej wartości jest widoczne;
- walidacja i testy obejmują błędy oraz przypadki odmowy;
- zewnętrzna wysyłka wymaga jednorazowej zgody dla dokładnego pakietu;
- potwierdzenie odbioru jest zapisane albo status jest jawnie oznaczony jako niepotwierdzony;
- CI przechodzi na aktualnym head;
- test integracyjny potwierdza zachowanie na rzeczywistym adapterze lub oficjalnym środowisku testowym;
- dokumentacja wyraźnie rozróżnia przygotowanie, wysłanie i prawne skuteczne doręczenie.


## 12. Priorytetowy moduł: wnioski o wynagrodzenie, uposażenie i finansowanie zarządu oraz biura

Ten obszar należy potraktować jako jeden z głównych przypadków użycia agenta, a nie jako zwykły formularz korespondencyjny. Agent ma pomagać przygotować, uzasadnić, udokumentować, złożyć i monitorować wnioski dotyczące środków na:
- wynagrodzenie lub uposażenie osoby pełniącej funkcję w zarządzie;
- wynagrodzenia członków zarządu i innych osób wykonujących zadania zarządcze;
- wynagrodzenia pracowników, współpracowników i wykonawców;
- koszty prowadzenia zarządu, w tym koszty administracyjne i organizacyjne;
- koszty biura: lokal, media, łączność, sprzęt, oprogramowanie, materiały, obsługę księgową i prawną, archiwizację oraz dostępność;
- zwrot rzeczywiście poniesionych i należycie udokumentowanych kosztów wykonywania funkcji zarządczych, reprezentacyjnych i biurowych;
- zaliczki na uzasadnione wydatki, ich rozliczenie i zwrot niewykorzystanej kwoty;
- finansowanie podróży służbowych, dojazdów i udziału w spotkaniach, jeżeli dopuszczają je właściwe przepisy, umowy, statut lub regulamin.

### 12.1. Rozdzielenie kategorii świadczeń

Agent musi najpierw zaklasyfikować żądanie i nie może łączyć różnych podstaw prawnych w jedną pozycję budżetową:

1. **Wynagrodzenie za pełnienie funkcji** — świadczenie należne wyłącznie wtedy, gdy istnieje właściwa podstawa prawna i organizacyjna, np. uchwała właściwego organu, umowa, statut lub przepis szczególny. Agent ustala, kto jest uprawniony do ustalenia wynagrodzenia i czy osoba zainteresowana może uczestniczyć w decyzji.
2. **Wynagrodzenie za pracę lub usługi** — wypłata wynikająca z właściwego stosunku prawnego (np. umowy o pracę, umowy cywilnoprawnej lub innego dopuszczalnego tytułu). Należy odrębnie sprawdzić zakres obowiązków, wymiar pracy, stawkę, okres, składki, podatki i dokumentację.
3. **Zwrot kosztów** — zwrot wydatków faktycznie poniesionych w interesie organizacji lub przy wykonywaniu powierzonych zadań, na podstawie właściwego upoważnienia i reguł rozliczania. Zwrot kosztów nie może być automatycznie traktowany jako wynagrodzenie ani jako koszt wolny od podatku; kwalifikacja wymaga oceny konkretnego tytułu i przepisów.
4. **Koszty funkcjonowania zarządu** — koszty organizacyjne i administracyjne ponoszone przez podmiot, które muszą być odróżnione od prywatnych wydatków członków organu.
5. **Koszty biura** — wydatki związane z miejscem i zapleczem wykonywania zadań. Przy lokalu używanym jednocześnie prywatnie i organizacyjnie agent musi wymagać jawnej, racjonalnej metody przypisania kosztów i dowodów.
6. **Zaliczka** — środki przekazane przed wydatkiem, wymagające określenia celu, limitu, terminu rozliczenia, dokumentów i sposobu zwrotu niewykorzystanej kwoty. Zaliczka nie jest automatycznie przychodem ani ostatecznym zwrotem kosztów.

Każda pozycja wniosku otrzymuje odrębny typ, podstawę, okres, kwotę, sposób kalkulacji, źródło finansowania i zestaw dowodów. Agent ma blokować podwójne finansowanie tego samego wydatku oraz wykrywać próbę wykazania jednej kwoty równocześnie jako wynagrodzenia i zwrotu kosztów.

### 12.2. Ustalenie właściwego adresata i podstawy finansowania

Przed przygotowaniem wniosku agent ustala:
- kto jest wnioskodawcą: osoba fizyczna, fundacja, stowarzyszenie, inna osoba prawna, jednostka organizacyjna lub podmiot publiczny;
- kto ma być odbiorcą środków i kto ma otrzymać wynagrodzenie albo zwrot;
- kto jest dysponentem środków, kto jest płatnikiem i kto ma kompetencję do podjęcia decyzji;
- czy środki pochodzą z budżetu podmiotu, dotacji, grantu, darowizn, umowy, funduszu celowego, środków publicznych, programu UE, organizacji międzynarodowej czy innego źródła;
- jakie ograniczenia wynikają z umowy finansowania, regulaminu konkursu, decyzji o przyznaniu środków, statutu, uchwał i przepisów;
- czy koszt jest kwalifikowalny, racjonalny, niezbędny, proporcjonalny i przewidziany w budżecie;
- czy konieczna jest zgoda fundatora, rady, walnego zgromadzenia, organu nadzorującego, grantodawcy lub dysponenta;
- czy wniosek wymaga odrębnej procedury, konkursu, uchwały, zgody na zmianę budżetu lub zgody na konflikt interesów.

Agent nie może zakładać, że samo pełnienie funkcji w zarządzie, utworzenie biura, rejestracja jednostki lub poniesienie wydatku tworzy automatyczne roszczenie o wypłatę. Nie może też zakładać, że deklaracja użytkownika o dysponowaniu środkami zastępuje dokument potwierdzający umocowanie, źródło i warunki wydatkowania. Jeżeli status lub kompetencja są sporne albo nieudokumentowane, agent ma przedstawić warianty i wskazać, jakiego dokumentu brakuje.

### 12.3. Wniosek o wynagrodzenie lub uposażenie osoby

Agent przygotowuje odrębny formularz/wniosek zawierający:
- dane osoby i funkcji, której dotyczy wniosek;
- opis rzeczywiście wykonywanych obowiązków, odpowiedzialności, nakładu czasu i rezultatów;
- okres, za który wnioskowane jest świadczenie;
- proponowaną kwotę brutto, całkowity koszt płatnika i szacunkową kwotę netto, jeśli można ją rzetelnie obliczyć;
- proponowaną formę prawną wypłaty i uzasadnienie jej dopuszczalności;
- podstawę statutową, uchwałę, umowę, regulamin lub przepis;
- wskazanie organu uprawnionego do ustalenia i zatwierdzenia świadczenia;
- analizę konfliktu interesów i wyłączenia osoby zainteresowanej z głosowania lub podejmowania decyzji, jeżeli wymagają tego przepisy albo zasady ładu organizacyjnego;
- plan finansowania i wpływ na budżet;
- wymagane zgody, oświadczenia i załączniki.

Wynagrodzenie członka zarządu, prezesa, dyrektora, fundatora, członka organu nadzorczego lub osoby powiązanej musi uruchamiać rozszerzoną kontrolę: kompetencja organu, zasady reprezentacji przy zawieraniu umowy z członkiem zarządu, zakaz lub ograniczenia wynikające ze statutu/umowy finansowania, rynkowość i proporcjonalność kwoty, konflikt interesów oraz prawidłowe rozliczenia podatkowe i ubezpieczeniowe. Agent nie może sporządzić uchwały tak, aby osoba zainteresowana zatwierdziła własne wynagrodzenie z pominięciem właściwego organu.

### 12.4. Wniosek o zwrot kosztów zarządu i biura

Agent ma wspierać:
- rozliczenia miesięczne, kwartalne i jednorazowe;
- ewidencję wydatków i przypisanie ich do zadań/projektów;
- rozliczanie kosztów zakupów, usług, lokalu, mediów, telekomunikacji, transportu, podróży, sprzętu, oprogramowania i materiałów;
- wykazywanie proporcji wykorzystania prywatnego i organizacyjnego, jeżeli występuje użytek mieszany;
- rozliczanie wydatków poniesionych z prywatnych środków osoby działającej na rzecz podmiotu;
- rozliczanie zaliczek, delegacji i wydatków reprezentacyjnych;
- identyfikowanie wydatków niekwalifikowalnych, nieudokumentowanych lub wymagających dodatkowej zgody.

Minimalne dane pojedynczej pozycji kosztowej:
- data i kwota, waluta, sprzedawca/odbiorca;
- opis i cel wydatku;
- związek z zadaniem, funkcją, projektem lub działalnością statutową;
- osoba, która poniosła koszt i sposób płatności;
- dokument źródłowy (faktura, rachunek, bilet, potwierdzenie płatności lub inny dowód dopuszczalny w danym reżimie);
- kategoria księgowa i budżetowa;
- źródło finansowania oraz limit;
- informacja o VAT/podatku, jeżeli dotyczy;
- kwota przypisana do podmiotu i metoda wyliczenia proporcji;
- status zatwierdzenia, wypłaty i rozliczenia.

Agent powinien tworzyć zestawienie kosztów z sumami według kategorii, okresu, projektu i źródła finansowania, wykrywać duplikaty faktur/rachunków, rozbieżności kwot i dat, brak potwierdzeń płatności oraz przekroczenia limitów. Nie może fabrykować dowodów księgowych ani traktować samego opisu użytkownika jako faktury lub dowodu zapłaty.

### 12.5. Budżet biura i zarządu

Agent ma generować:
- budżet planowany i wykonanie rzeczywiste;
- prognozę miesięczną i roczną;
- wariant oszczędny, podstawowy i rozszerzony;
- rozdzielenie kosztów stałych i zmiennych;
- koszty osobowe, rzeczowe i administracyjne;
- źródła finansowania i ograniczenia kwalifikowalności;
- uzasadnienie konieczności, gospodarności i proporcjonalności;
- analizę wpływu wydatku na płynność finansową;
- plan zakupów i umów, w tym wskazanie, czy wymagane są procedury konkurencyjne lub zamówieniowe.

W przypadku środków publicznych lub dotacyjnych agent musi uwzględnić właściwy reżim prawny, umowę, wytyczne programu, kwalifikowalność kosztów, zasady konkurencyjności, zakaz podwójnego finansowania, obowiązki sprawozdawcze i kontrolne. Nie może przenosić zasad jednego programu na inny bez weryfikacji dokumentacji danego finansowania.

### 12.6. Dokumenty, które agent powinien umieć przygotować

Katalog wzorów obejmuje co najmniej:
- wniosek o ustalenie lub przyznanie wynagrodzenia za pełnienie funkcji;
- wniosek o wynagrodzenie za pracę lub wykonanie usług;
- projekt uchwały właściwego organu o zasadach wynagradzania;
- projekt uchwały budżetowej lub zmiany planu finansowego;
- wniosek o zatwierdzenie budżetu biura i kosztów zarządu;
- wniosek o zwrot kosztów poniesionych przez członka zarządu lub osobę upoważnioną;
- miesięczne/kwartalne zestawienie kosztów zarządu i biura;
- rozliczenie zaliczki i delegacji;
- oświadczenie o braku podwójnego finansowania;
- rejestr konfliktów interesów i oświadczenie o wyłączeniu z decyzji;
- uzasadnienie kosztów administracyjnych w projekcie/grancie;
- wniosek o zgodę grantodawcy/dysponenta na przesunięcie lub zmianę budżetu;
- wezwanie do uzupełnienia brakujących dokumentów i odpowiedź na wezwanie;
- sprawozdanie z wykorzystania środków i rozliczenie końcowe.

Wzory mają być parametryzowane według typu podmiotu, źródła środków, jurysdykcji, programu i okresu. Nie wolno stosować jednego formularza do fundacji, spółki, jednostki sektora finansów publicznych, organizacji międzynarodowej i osoby fizycznej bez sprawdzenia różnic prawnych.

### 12.7. Ścieżka akceptacji i wypłaty

Proces powinien przebiegać następująco:
1. Rejestracja wniosku i identyfikacja wnioskodawcy, beneficjenta, płatnika oraz dysponenta.
2. Weryfikacja podstawy prawnej, statutu, umowy, uchwał i regulaminu finansowania.
3. Klasyfikacja pozycji: wynagrodzenie, usługa, zwrot kosztów, koszt biura, zaliczka lub inna kategoria.
4. Kontrola budżetu, limitów, kwalifikowalności i dostępności środków.
5. Kontrola konfliktu interesów i właściwości organu zatwierdzającego.
6. Kontrola dowodów źródłowych, wyliczeń, podatków i składek.
7. Przygotowanie wniosku, załączników i projektu uchwały/umowy, jeśli potrzebne.
8. Przegląd przez użytkownika oraz niezależną osobę uprawnioną do zatwierdzenia, jeżeli wymaga tego struktura organizacyjna lub prawo.
9. Złożenie wniosku po osobnym zatwierdzeniu pakietu przez użytkownika.
10. Monitorowanie odpowiedzi, wezwań, decyzji i terminów.
11. Po uzyskaniu zgody: przygotowanie dokumentów wypłaty/rozliczenia; sama dyspozycja płatnicza wymaga odrębnego upoważnienia i kontroli.
12. Zapis potwierdzenia, dokumentów księgowych i ścieżki audytowej.

Złożenie wniosku nie jest równoznaczne z przyznaniem środków. Zatwierdzenie budżetu nie jest równoznaczne z zatwierdzeniem konkretnej wypłaty, a zatwierdzenie wypłaty nie jest równoznaczne z jej wykonaniem. Każdy z tych etapów musi mieć odrębny status i dowód.

### 12.8. Zasady prawne i jurysdykcyjne

Agent ma wykrywać jurysdykcję i rodzaj podmiotu przed wskazaniem podstaw prawnych. Dla Polski powinien w szczególności sprawdzać — zależnie od konkretnej sytuacji — przepisy o fundacjach i stowarzyszeniach, Kodeks cywilny, Kodeks pracy, przepisy podatkowe i ubezpieczeniowe, rachunkowość, statut podmiotu, uchwały, umowy grantowe oraz przepisy o finansach publicznych i zamówieniach publicznych, gdy mają zastosowanie. Dla UE, ONZ i WHO należy badać właściwe regulaminy grantowe, zasady finansowania, warunki umów, polityki kosztowe i instrukcje danego programu/instytucji.

Nie wolno zakładać, że każda fundacja może wypłacać wynagrodzenie fundatorowi lub członkowi zarządu na identycznych zasadach. Nie wolno też automatycznie stosować ograniczeń dotyczących jednostek sektora finansów publicznych do prywatnej fundacji ani odwrotnie. Agent ma wskazać konkretną normę i dokument, zakres jej zastosowania, datę obowiązywania oraz źródło urzędowe. Jeżeli nie może ustalić właściwego reżimu, powinien przygotować listę pytań i wstrzymać rekomendację prawną oraz wysyłkę.

### 12.9. Testy akceptacyjne modułu wynagrodzeń i kosztów

Obowiązkowe scenariusze:
- fundator będący jednocześnie członkiem zarządu składa wniosek o własne wynagrodzenie;
- członek zarządu wnioskuje o zwrot wydatków opłaconych z prywatnych środków;
- ta sama faktura pojawia się w dwóch projektach lub dwóch źródłach finansowania;
- wniosek obejmuje koszt prywatny albo mieszany bez metody proporcji;
- brak uchwały, umowy, upoważnienia lub podstawy statutowej;
- organ zatwierdzający jest niewłaściwy albo osoba zainteresowana bierze udział w decyzji;
- kwota przekracza limit budżetu lub limit programu;
- wynagrodzenie pomylono ze zwrotem kosztów;
- zaliczka nie została rozliczona w terminie;
- dokument księgowy ma błędną datę, kwotę lub dane nabywcy;
- koszt administracyjny jest niekwalifikowalny w danym grancie;
- wniosek dotyczy środków publicznych, ale nie ustalono właściwego reżimu;
- system wykrywa brak środków albo niepewność co do kompetencji dysponenta;
- użytkownik próbuje zatwierdzić własną wypłatę bez wymaganej niezależnej decyzji.

Testy muszą potwierdzać, że agent nie tworzy pozornego prawa do wynagrodzenia lub zwrotu kosztów, nie omija właściwego organu, nie podwójnie finansuje wydatków i nie wysyła wniosku ani nie inicjuje płatności bez wymaganych zatwierdzeń.

### 12.10. Interfejs użytkownika

Dodać osobny obszar „Zarząd, wynagrodzenia i koszty” z widokami:
- „Wynagrodzenia i uposażenia”;
- „Koszty zarządu”;
- „Koszty biura”;
- „Zwroty wydatków”;
- „Zaliczki i delegacje”;
- „Budżety i źródła finansowania”;
- „Wnioski i uchwały”;
- „Rozliczenia i potwierdzenia”.

Każdy widok ma pokazywać osobno: kwoty wnioskowane, zatwierdzone, wypłacone, rozliczone i odrzucone. Nie wolno przedstawiać kwoty wnioskowanej jako należnej ani zatwierdzonej. Użytkownik musi móc wyeksportować zestawienie do PDF/CSV/XLSX oraz otworzyć źródłowe dokumenty.

### 12.11. Priorytet wdrożenia

Moduł ten otrzymuje wysoki priorytet w kolejce po bazowych zabezpieczeniach i modelu dokumentów:
1. rejestr kategorii świadczeń i źródeł finansowania;
2. generator wniosku o wynagrodzenie wraz z kontrolą właściwości organu i konfliktu interesów;
3. generator wniosku o zwrot kosztów wraz z ewidencją dowodów;
4. budżet kosztów zarządu i biura;
5. obieg akceptacji, uchwał i dokumentów wypłat;
6. integracje z konkretnymi grantodawcami i portalami po zweryfikowaniu ich wymagań.


**Poza zakresem:** automatyczne podpisywanie za użytkownika, obchodzenie uwierzytelnienia, automatyczne składanie niezweryfikowanych oświadczeń, masowa wysyłka, podszywanie się pod organ lub inną osobę oraz deklarowanie prawnego skutku doręczenia bez potwierdzenia właściwego kanału.
