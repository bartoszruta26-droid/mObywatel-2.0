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


## 13. Moduł dokumentów i świadczeń osób pełniących funkcje publiczne, samorządowe i organizacyjne

Moduł ma obsługiwać dokumentację, wnioski, rozliczenia i należności związane z pełnieniem funkcji w różnych porządkach prawnych. Nie wolno stosować jednego wzorca „uposażenia” do wszystkich stanowisk. Dla każdej funkcji agent ustala właściwy reżim, organ, podstawę, źródło finansowania, sposób ustalenia kwoty i wymagane dokumenty.

### 13.1. Katalog funkcji i odrębne ścieżki

Katalog ma obejmować co najmniej:

1. **Sołtys, rada sołecka i funkcje w sołectwie** — odróżniać sołtysa, członka rady sołeckiej i radnego gminy. Rejestrować właściwą uchwałę, statut sołectwa, zasady diet i zwrotów, zakres czynności, okres pełnienia funkcji oraz organ i budżet, z którego pochodzi wypłata. Nie zakładać, że każda funkcja w sołectwie jest wynagradzana.
2. **Radny gminy** — w tym radny reprezentujący wieś, miasto lub inną jednostkę pomocniczą. Obsługiwać dokumenty dotyczące mandatu, ślubowania, oświadczeń, diet, zwrotu kosztów podróży, udziału w komisjach i sesjach, potrąceń, rezygnacji/wygaśnięcia mandatu oraz rocznych i okresowych rozliczeń. Weryfikować właściwe przepisy, uchwały rady i limity obowiązujące w danym okresie.
3. **Radny miasta** — osobna konfiguracja jednostki i organu, przy zachowaniu wspólnego modelu danych z radnym gminy. Uwzględniać uchwały rady miasta, komisje, sesje, zasady diet i dokumentowanie podróży.
4. **Radny powiatu** — dokumentacja mandatu, oświadczeń, diet, komisji, sesji, podróży, potrąceń i rozliczeń według właściwych przepisów oraz uchwał rady powiatu.
5. **Radny sejmiku województwa** — analogiczna obsługa dokumentów i rozliczeń, ale z odrębnym rejestrem uchwał sejmiku, organu wypłacającego, podstaw i limitów.
6. **Poseł** — odrębny zestaw dokumentów i rozliczeń parlamentarnych, obejmujący mandat, ślubowanie, oświadczenia majątkowe i inne wymagane oświadczenia, uposażenie, dietę parlamentarną, świadczenia i zwroty kosztów, prowadzenie biura poselskiego, wynagrodzenia pracowników biura, umowy, faktury, limity, sprawozdawczość i dokumenty wymagane przez właściwe organy Kancelarii Sejmu lub Senatu, zależnie od rodzaju mandatu. Agent ma rozróżniać uposażenie, dietę, środki na biuro, wynagrodzenie pracownika i zwrot wydatku; środki przeznaczone na biuro nie są automatycznie prywatnym dochodem posła.
7. **Prezydent, głowa państwa lub inny organ wykonawczy mikronacji** — dokumentacja wewnętrzna obejmująca akt powołania/wyboru, konstytucję lub statut, zakres kompetencji, budżet, uchwały, zasady wynagradzania, delegacje, wydatki reprezentacyjne i sprawozdania. Jeżeli podmiot deklaruje występowanie na forum ONZ, agent ma osobno weryfikować konkretną formę relacji z ONZ: członkostwo państwa, status obserwatora, udział w wydarzeniu, akredytację delegacji, zaproszenie, status organizacji pozarządowej lub inny udokumentowany tytuł. Samo używanie nazwy „mikronacja”, posiadanie własnego aktu wewnętrznego lub obecność na wydarzeniu nie może być automatycznie utożsamione z uznaniem państwowości, członkostwem w ONZ ani prawem do oficjalnego reprezentowania ONZ.
8. **Przedstawiciel, dyrektor, członek zarządu lub inna osoba działająca w organizacji pozarządowej występującej na forum ONZ** — dokumentacja rejestracyjna i statutowa organizacji, skład organów, zasady reprezentacji, uchwały, pełnomocnictwa, akredytacje, status konsultacyjny ECOSOC, status przy Departamencie Komunikacji Globalnej ONZ (DGC), rejestracje wydarzeń, przepustki i zaproszenia, sprawozdania oraz zasady finansowania delegacji. Rozróżniać status organizacji przy ONZ, akredytację konkretnej osoby i udział w pojedynczym wydarzeniu. Żaden z tych statusów nie jest domniemany na podstawie samej deklaracji organizacji.

Dla wszystkich funkcji system musi dopuszczać konfigurację innych państw, samorządów i organizacji międzynarodowych. Nazwa stanowiska jest etykietą; o prawach i obowiązkach decydują właściwe dokumenty oraz zweryfikowane przepisy.

### 13.2. Katalog dokumentów i spraw

Dla każdej funkcji moduł ma prowadzić osobny, wersjonowany katalog dokumentów, w tym — zależnie od właściwego reżimu:

- akt wyboru, powołania, mianowania, nominacji lub odwołania;
- zaświadczenie o wyborze, dokument mandatu, protokół i ślubowanie;
- statut, konstytucję, regulamin organu i zakres obowiązków;
- uchwały o dietach, wynagrodzeniach, uposażeniu, zwrotach i budżetach;
- wnioski o ustalenie lub wypłatę świadczeń oraz o zmianę ich wysokości;
- listy obecności, potwierdzenia udziału w sesjach, komisjach i spotkaniach;
- polecenia wyjazdu, rozliczenia podróży, bilety, faktury, rachunki i dowody zapłaty;
- oświadczenia majątkowe, oświadczenia o konfliktach interesów i inne wymagane oświadczenia;
- umowy z pracownikami i wykonawcami, zakresy czynności, listy płac i rozliczenia podatkowo-składkowe;
- dokumenty biura: najem, media, łączność, sprzęt, licencje, materiały, księgowość i obsługa prawna;
- dokumenty dotacji, grantów, darowizn, subkont i rachunków celowych;
- sprawozdania okresowe, roczne, grantowe i końcowe;
- potwierdzenia złożenia, nadania, odbioru, wypłaty i rozliczenia.

Każdy typ dokumentu ma metadane: funkcję, osobę/podmiot, organ wystawiający, podstawę, okres obowiązywania, datę, wersję formularza, termin, wymagane załączniki, źródło oficjalne, status weryfikacji i retencję. Agent nie może tworzyć fikcyjnych uchwał, mandatów, akredytacji, zaświadczeń, podpisów ani potwierdzeń.

### 13.3. Rejestr uposażeń, diet i świadczeń

Wspólny model danych ma rozróżniać co najmniej:

- uposażenie lub wynagrodzenie za pełnienie funkcji;
- dietę z tytułu wykonywania mandatu lub udziału w czynnościach;
- zwrot kosztów podróży i innych wydatków;
- środki na prowadzenie biura lub obsługę funkcji;
- wynagrodzenia pracowników biura i wykonawców;
- świadczenia rzeczowe, ryczałty i inne należności, jeśli dopuszcza je właściwy reżim;
- potrącenia, zmniejszenia, zawieszenia, korekty i zwroty nienależnych kwot.

Każde świadczenie musi mieć osobne pola: typ, podstawa prawna/uchwała/umowa, właściwy organ, beneficjent, płatnik, okres, kwota brutto/netto (jeżeli dotyczy), sposób wyliczenia, limit, źródło środków, warunki utraty lub zmniejszenia, wymagane oświadczenia, status zatwierdzenia, data wypłaty i dokument potwierdzający.

Diety nie wolno utożsamiać automatycznie z wynagrodzeniem ani z refundacją konkretnego rachunku. Jeżeli dany reżim przewiduje dietę jako ryczałt, zwrot kosztów według dokumentów lub świadczenie o innej konstrukcji, system ma zachować tę kwalifikację i jej podstawę. W razie niejasności agent ma wstrzymać kwalifikację i wskazać brakujące źródło.

### 13.4. Powiązanie z ewidencją darowizn, rachunków celowych i dokumentów finansowych

Moduł świadczeń należy zintegrować z rejestrem finansowym aplikacji jako wspólną warstwę ewidencji i kontroli. Integracja ma zapewnić możliwość śledzenia przepływu od źródła środków do wydatku i dokumentu rozliczeniowego, ale nie może zastępować ksiąg rachunkowych ani zmieniać kwalifikacji księgowej bez zatwierdzenia przez uprawnioną osobę.

Rejestr ma obejmować:

1. **Darowizny i wpłaty** — identyfikator transakcji, data, kwota, waluta, kanał, darczyńca jeśli dane są legalnie i zasadnie gromadzone, dokument potwierdzający, cel wskazany przez darczyńcę, warunki darowizny, ograniczenia wykorzystania, zgoda na ujawnienie danych i status rozliczenia.
2. **Diety i uposażenia** — naliczenia, podstawy, okresy, zatwierdzenia, potrącenia, wypłaty, korekty i potwierdzenia przelewów.
3. **Zwroty kosztów** — wniosek, osoba ponosząca wydatek, dowód źródłowy, cel, związek z funkcją/projektem, metoda przypisania, akceptacja i potwierdzenie zwrotu.
4. **Rachunki celowe i subkonta** — identyfikator rachunku lub wyodrębnionej ewidencji, dysponent, cel, źródło, saldo, wpływy, wydatki, ograniczenia, okres rozliczenia i dokumenty potwierdzające. Nie sugerować, że wewnętrzna nazwa „rachunek celowy” tworzy prawnie wyodrębniony fundusz lub rachunek bankowy, jeżeli nie potwierdza tego dokumentacja.
5. **Dokumenty finansowe** — faktury, rachunki, paragony, noty, umowy, potwierdzenia przelewów, wyciągi bankowe, raporty kasowe, listy płac, rozliczenia delegacji, decyzje, uchwały i sprawozdania.
6. **Źródła finansowania** — środki własne, darowizny celowe, dotacje, granty, środki publiczne, środki UE, finansowanie międzynarodowe i inne źródła z odrębnymi regułami kwalifikowalności.

Każdy dokument finansowy ma być powiązany z jedną lub wieloma pozycjami ewidencji przez stabilny identyfikator. System ma obsługiwać relacje jeden-do-wielu i wiele-do-jednego, korekty i częściowe rozliczenia, bez kopiowania tej samej kwoty jako kilku niezależnych kosztów.

### 13.5. Import i uzgadnianie dokumentów

Docelowe źródła danych:
- pliki PDF, skany i zdjęcia dokumentów po OCR;
- DOCX, XLSX i CSV;
- wyciągi bankowe i eksporty transakcji w formatach udostępnianych przez bank;
- potwierdzenia przelewów i płatności;
- dokumenty księgowe i kadrowo-płacowe;
- dane wprowadzane ręcznie i zatwierdzane przez użytkownika.

Przepływ importu:
1. zachować oryginalny plik, sumę kontrolną, czas importu i źródło;
2. wydobyć proponowane dane i oznaczyć je jako niezweryfikowane;
3. rozpoznać kwoty, waluty, daty, kontrahentów, numery dokumentów i pozycje;
4. wykryć duplikaty na podstawie kilku cech (numer, wystawca, data, kwota, waluta, suma kontrolna), nie tylko nazwy pliku;
5. dopasować transakcje bankowe do dokumentów i pozycji ewidencji, pokazując stopień zgodności i rozbieżności;
6. pozwolić na częściowe przypisanie dokumentu do kilku celów z jawną metodą alokacji;
7. skierować niejednoznaczne lub niekompletne pozycje do ręcznego przeglądu;
8. dopiero po zatwierdzeniu zapisać pozycję w rejestrze operacyjnym.

OCR i LLM mogą proponować klasyfikację, lecz nie mogą samodzielnie zatwierdzać kosztu, przychodu, darowizny, wypłaty, zobowiązania ani dekretacji księgowej.

### 13.6. Kontrole finansowe i raporty

Wspólna warstwa ma zapewniać:
- kontrolę zgodności wydatku z celem darowizny, dotacji, grantu lub rachunku celowego;
- kontrolę limitów i budżetów dla biura, zarządu, delegacji, diet i wynagrodzeń;
- wykrywanie podwójnego finansowania, duplikatów dokumentów i ponownego rozliczenia tego samego wydatku;
- porównanie kwot wnioskowanych, zatwierdzonych, naliczonych, wypłaconych i rozliczonych;
- uzgadnianie wpływów i wypływów z wyciągiem bankowym;
- rozliczanie zaliczek i sald nierozliczonych;
- zestawienia według osoby, funkcji, organu, projektu, źródła finansowania, rachunku celowego i okresu;
- raporty dla organów organizacji, grantodawców, dysponentów środków i instytucji publicznych, z zakresem danych dostosowanym do uprawnionego odbiorcy;
- eksport danych do księgowości w uzgodnionym formacie, z zachowaniem identyfikatorów i śladu audytowego.

Nie wolno prezentować ewidencji pomocniczej jako zatwierdzonych ksiąg rachunkowych ani raportu ustawowego. Klasyfikację podatkową, rachunkową i budżetową należy zatwierdzać zgodnie z właściwymi kompetencjami.

### 13.7. Uprawnienia, konflikty interesów i kontrola wypłat

System ma rozdzielać role: wnioskodawca, beneficjent, osoba opisująca dokument, osoba weryfikująca, organ zatwierdzający, płatnik i osoba rozliczająca. Jedna osoba nie może automatycznie zatwierdzać własnego wynagrodzenia lub własnego zwrotu kosztów, jeżeli właściwe przepisy, statut, umowa lub polityka kontroli wymagają niezależnej decyzji.

Dla każdego świadczenia i wydatku wymagane są osobne stany:
- przygotowany;
- niekompletny;
- zweryfikowany dokumentacyjnie;
- oczekujący na decyzję właściwego organu;
- zatwierdzony;
- zlecony do wypłaty;
- wypłacony;
- rozliczony;
- skorygowany;
- odrzucony lub zwrócony.

Złożenie wniosku nie oznacza przyznania świadczenia. Zatwierdzenie budżetu nie oznacza zatwierdzenia konkretnej wypłaty. Zatwierdzenie wypłaty nie oznacza, że przelew został wykonany. Agent nie może wykonywać przelewów ani dyspozycji bankowych w ramach tego modułu bez odrębnej, jawnej integracji i osobnej zgody na konkretną transakcję.

### 13.8. Widoki aplikacji

Dodać wspólny obszar „Funkcje, uposażenia i rozliczenia” z widokami:
- „Moje funkcje i mandaty”;
- „Dokumenty funkcji i organów”;
- „Uposażenia i wynagrodzenia”;
- „Diety i ryczałty”;
- „Zwroty kosztów i delegacje”;
- „Biuro i pracownicy”;
- „Darowizny i wpłaty”;
- „Rachunki celowe i źródła finansowania”;
- „Dokumenty finansowe”;
- „Uzgadnianie transakcji”;
- „Budżety i limity”;
- „Wnioski, uchwały i akceptacje”;
- „Sprawozdania i audyt”.

Każdy widok ma respektować uprawnienia i nie ujawniać danych osobowych, majątkowych ani bankowych osobom nieuprawnionym.

### 13.9. Priorytet wdrożenia i testy

Kolejność:
1. wspólne typy domenowe funkcji, świadczeń, diet, kosztów i źródeł finansowania;
2. rejestr dokumentów i pochodzenia każdej wartości;
3. ewidencja darowizn, rachunków celowych i dokumentów finansowych;
4. import OCR/CSV/PDF oraz wykrywanie duplikatów;
5. dopasowywanie wpływów i wypływów do dokumentów;
6. katalog odrębnych ścieżek funkcji samorządowych, parlamentarnych i organizacyjnych;
7. generator wniosków o diety, uposażenia i zwroty kosztów;
8. niezależna akceptacja i raportowanie;
9. dopiero po walidacji reżimu prawnego — adaptery urzędowe i integracje z instytucjami.

Obowiązkowe testy:
- odróżnienie sołtysa, członka rady sołeckiej i radnego gminy;
- radny gminy, miasta, powiatu i sejmiku — różne organy, uchwały i limity;
- dieta radnego a zwrot kosztów podróży;
- uposażenie posła a dieta parlamentarna i środki na biuro;
- faktura biura poselskiego a prywatny wydatek posła;
- wynagrodzenie pracownika biura a zwrot wydatku;
- funkcja w mikronacji bez dowodu uznania/akredytacji;
- status NGO przy ONZ a akredytacja osoby i udział w wydarzeniu;
- darowizna celowa wydana niezgodnie z celem;
- jedna faktura przypisana do dwóch źródeł bez prawidłowego podziału;
- duplikat dokumentu z inną nazwą pliku;
- wyciąg bankowy bez dokumentu źródłowego;
- koszt mieszany prywatno-organizacyjny bez metody alokacji;
- wniosek o własne wynagrodzenie zatwierdzany przez beneficjenta;
- kwota wnioskowana mylona z zatwierdzoną lub wypłaconą;
- OCR błędnie odczytujący kwotę, datę, numer rachunku lub walutę.

Kryterium odbioru: każda funkcja, świadczenie, darowizna, transakcja i dokument ma jawne źródło, status weryfikacji, podstawę i historię zmian; żaden wynik OCR/LLM nie staje się zatwierdzonym zapisem finansowym bez przeglądu i właściwej akceptacji.


## 14. Wolontariat, świadczenia wzajemne i dotacje celowe od organizacji pozarządowych

Moduł ma obejmować pełny obieg dokumentów i rozliczeń związanych z wolontariatem oraz dotacjami celowymi przekazywanymi przez organizacje pozarządowe, w tym organizacje korzystające ze zwolnień podatkowych. Należy odróżniać świadczenia otrzymywane przez wolontariusza, świadczenia i wkład przekazywane przez wolontariusza, zwrot kosztów, darowiznę, dotację, wynagrodzenie i inne formy współpracy. Samo określenie „wolontariat” ani zwolnienie podatkowe organizacji przekazującej środki nie przesądza o skutkach podatkowych lub prawie do finansowania po stronie odbiorcy.

### 14.1. Rejestr wolontariuszy i dokumentacja współpracy

Dla każdej osoby i okresu współpracy system ma prowadzić:
- dane identyfikacyjne w minimalnym zakresie niezbędnym do zawarcia i wykonania porozumienia;
- organizację korzystającą ze świadczenia i osobę uprawnioną do jej reprezentacji;
- opis świadczeń, zadań, miejsca, harmonogramu i okresu współpracy;
- porozumienie wolontariackie, jego zmiany, aneksy i zakończenie;
- zakres odpowiedzialności, zasady nadzoru, osobę koordynującą i sposób potwierdzania wykonania;
- wymagane instruktaże, szkolenia, badania lub kwalifikacje — wyłącznie jeśli wynikają z charakteru czynności i właściwych przepisów;
- ewidencję godzin, zadań, rezultatów i potwierdzeń wykonania;
- dokumenty dotyczące bezpieczeństwa, ryzyka, wypadków, ubezpieczenia i zgłoszeń;
- wydane zaświadczenia, referencje, potwierdzenia doświadczenia i dokumenty zakończenia współpracy.

System musi rozpoznawać różnice między wolontariuszem, pracownikiem, zleceniobiorcą, wykonawcą, członkiem organu i osobą świadczącą pomoc nieformalną. Nie może automatycznie klasyfikować odpłatnej pracy jako wolontariatu ani sugerować, że nazwanie relacji wolontariatem uchyla obowiązki pracownicze, podatkowe lub ubezpieczeniowe.

### 14.2. Świadczenia na rzecz wolontariusza

Rejestrować świadczenia i wsparcie udzielane wolontariuszowi, w szczególności:
- zwrot niezbędnych i udokumentowanych kosztów podróży oraz diet, jeżeli przewiduje je porozumienie i właściwe przepisy;
- zwrot innych kosztów poniesionych w związku z wykonywanymi świadczeniami, w granicach uzgodnionych zasad;
- pokrycie kosztów szkoleń, materiałów, odzieży ochronnej, środków higienicznych i wyposażenia niezbędnego do zadań;
- zapewnienie posiłków, zakwaterowania, transportu lub innych świadczeń rzeczowych, jeśli są uzasadnione i dopuszczalne;
- ubezpieczenie NNW, OC lub inne wymagane albo uzgodnione zabezpieczenie;
- badania, środki ochrony i działania z zakresu bezpieczeństwa, jeśli wymagane;
- wsparcie organizacyjne, dostęp do narzędzi, pomieszczeń i systemów;
- świadczenia szkoleniowe, rozwojowe, integracyjne i dokumentujące doświadczenie;
- świadczenia w razie wypadku lub zdarzenia związanego z wykonywaniem zadań, zgodnie z właściwym reżimem.

Każda pozycja musi wskazywać, czy jest zwrotem kosztów, świadczeniem rzeczowym, pokryciem kosztu bezpośrednio przez organizację, ubezpieczeniem, pomocą socjalną, świadczeniem przewidzianym porozumieniem czy inną kategorią. Należy zapisać podstawę, cel, wartość, sposób kalkulacji, dowód, okres, źródło finansowania, limit, zatwierdzenie oraz ewentualny skutek podatkowy. Nie należy automatycznie traktować zwrotu rzeczywiście poniesionego kosztu jako wynagrodzenia ani automatycznie uznawać każdego świadczenia rzeczowego za zwolnione z podatku.

### 14.3. Świadczenia i wkład przekazywane przez wolontariusza

Rejestrować wkład wolontariusza na rzecz organizacji lub projektu:
- pracę i czas poświęcony na zadania;
- wiedzę, umiejętności, konsultacje i usługi nieodpłatne;
- użyczenie lub nieodpłatne udostępnienie rzeczy, sprzętu, lokalu, pojazdu lub infrastruktury;
- przekazanie materiałów, wyposażenia lub innych rzeczy;
- darowizny pieniężne, rzeczowe i inne świadczenia, jeśli rzeczywiście mają charakter darowizny;
- pokrycie przez wolontariusza kosztów we własnym zakresie bez żądania zwrotu;
- inne uzgodnione świadczenia nieodpłatne.

Dla każdej pozycji odnotować: opis, datę, okres, jednostkę miary, ilość godzin lub sztuk, sposób potwierdzenia, wartość ewidencyjną (jeśli jest zasadna), metodę wyceny, odbiorcę, cel, warunki, dokument przekazania i informację, czy wolontariusz oczekuje zwrotu. Wycena wkładu niefinansowego ma być wyraźnie oznaczona jako szacunkowa lub sprawozdawcza; nie może być automatycznie księgowana jako przychód, darowizna, koszt ani zobowiązanie.

Jeżeli wolontariusz ponosi wydatek i rezygnuje z jego zwrotu, system ma rozróżniać: rzeczywiste poniesienie kosztu, prawo lub możliwość ubiegania się o zwrot, oświadczenie o rezygnacji ze zwrotu oraz ewentualną odrębną darowiznę. Nie wolno tworzyć fikcyjnej faktury, fikcyjnego przychodu ani pozornego przepływu pieniężnego.

### 14.4. Porozumienia, oświadczenia i formularze wolontariackie

Generator dokumentów ma obsługiwać, stosownie do sytuacji:
- porozumienie o wykonywaniu świadczeń wolontariackich;
- aneks, zmianę zakresu lub harmonogramu i rozwiązanie porozumienia;
- opis stanowiska/zadań i instrukcję organizacyjną;
- ewidencję godzin, zadań i rezultatów;
- potwierdzenie wykonania świadczeń;
- wniosek o zwrot kosztów, rozliczenie podróży i zaliczki;
- oświadczenie dotyczące rezygnacji ze zwrotu kosztów — jeśli dopuszczalne i właściwie sformułowane;
- protokół przekazania rzeczy lub udostępnienia sprzętu;
- dokumentację szkoleń, instruktażu i bezpieczeństwa;
- potwierdzenie objęcia ubezpieczeniem lub informację o podstawie ubezpieczenia;
- protokół wypadku lub zdarzenia;
- zaświadczenie o wolontariacie, referencje i potwierdzenie doświadczenia;
- klauzule informacyjne i upoważnienia do przetwarzania danych w zakresie wymaganym;
- dokumenty dotyczące małoletnich i zgód przedstawicieli ustawowych, jeżeli wolontariusz jest osobą małoletnią i dana czynność tego wymaga.

Wzory muszą być dobierane do statusu organizacji, czasu i rodzaju świadczeń oraz aktualnych przepisów. Agent ma wskazywać brakujące dane i nie może wypełniać oświadczeń woli za stronę bez jej wyraźnego potwierdzenia.

### 14.5. Dotacje celowe od organizacji pozarządowych

Dodać odrębny proces dla dotacji, grantów i innych środków przekazywanych przez fundacje, stowarzyszenia i inne NGO, w tym organizacje, które korzystają ze zwolnień podatkowych. Proces ma rozróżniać:
- dotację celową w rozumieniu właściwych przepisów;
- grant lub dofinansowanie na podstawie umowy;
- darowiznę pieniężną z określonym celem;
- darowiznę rzeczową;
- zakup usługi lub świadczenie wzajemne;
- patronat, sponsoring i inne odpłatne albo nieodpłatne formy wsparcia.

Nie kwalifikować wpłaty jako dotacji tylko dlatego, że strony użyły takiej nazwy. O kwalifikacji decydują treść umowy, charakter prawny stron, cel, obowiązki, zasady rozliczenia i właściwe przepisy.

Dla każdego grantodawcy prowadzić kartę:
- pełna nazwa, forma prawna, dane rejestrowe i reprezentacja;
- statut i cele, w zakresie potrzebnym do weryfikacji;
- dokumenty potwierdzające status organizacji i ewentualne zwolnienie podatkowe, z zakresem i okresem obowiązywania;
- źródło środków i informacja, czy środki są własne, publiczne, unijne, darowane lub powierzone;
- regulamin konkursu, ogłoszenie, kryteria, terminy, katalog kosztów kwalifikowalnych;
- wymagania dotyczące wkładu własnego, wolontariatu i wkładu niefinansowego;
- wzory wniosków, umów, sprawozdań i dokumentów rozliczeniowych;
- ograniczenia podwykonawstwa, zakupów, zmian budżetowych, promocji i trwałości rezultatów;
- sposób kontaktu, składania wniosków, odwołań i raportowania.

### 14.6. Wnioski o dotacje i obsługa całego cyklu grantu

Agent ma wspierać:
1. wyszukanie i weryfikację naboru oraz grantodawcy;
2. analizę kwalifikowalności wnioskodawcy, partnerów i działań;
3. dopasowanie projektu do celów konkursu bez zmieniania faktów lub deklarowania nieistniejących rezultatów;
4. przygotowanie opisu, harmonogramu, wskaźników, budżetu i uzasadnienia;
5. rozdzielenie kosztów bezpośrednich, pośrednich, administracyjnych, osobowych i rzeczowych;
6. wyodrębnienie wkładu finansowego, rzeczowego i osobowego/wolontariackiego;
7. przygotowanie oświadczeń, załączników, uchwał i dokumentów reprezentacji;
8. kontrolę spójności wniosku, budżetu, harmonogramu i wskaźników;
9. złożenie po odrębnym zatwierdzeniu konkretnego pakietu;
10. rejestrację umowy, transz, warunków, terminów i obowiązków;
11. monitorowanie wydatków, zmian, wskaźników i ryzyk;
12. przygotowanie wniosków o zmianę budżetu lub harmonogramu;
13. przygotowanie sprawozdań częściowych i końcowych oraz rozliczenie niewykorzystanych środków;
14. archiwizację korespondencji, decyzji, potwierdzeń i dowodów rozliczenia.

System musi odróżniać kwotę wnioskowaną, rekomendowaną, przyznaną, zakontraktowaną, otrzymaną na rachunek, wydatkowaną, zaakceptowaną w rozliczeniu i zwróconą.

### 14.7. Zwolnienie podatkowe grantodawcy a skutki po stronie odbiorcy

To krytyczna reguła walidacyjna: **zwolnienie podatkowe organizacji przekazującej środki nie oznacza automatycznie, że dotacja, darowizna lub świadczenie jest zwolnione z podatku u odbiorcy**. System ma analizować odrębnie:
- status podatkowy grantodawcy i zakres jego zwolnienia;
- podstawę prawną przekazania środków;
- status podatkowy odbiorcy (osoba fizyczna, fundacja, stowarzyszenie, inna osoba prawna, jednostka organizacyjna);
- rodzaj wpływu i jego rzeczywistą treść prawną;
- cel statutowy i sposób wykorzystania środków;
- warunki umowy, obowiązek zwrotu, rozliczenia i sprawozdawczości;
- ewentualne skutki w CIT, PIT, VAT, podatku od spadków i darowizn oraz obowiązki płatnika — tylko w zakresie, w jakim mogą mieć zastosowanie do konkretnego stanu faktycznego;
- obowiązek prowadzenia wyodrębnionej ewidencji i dokumentacji;
- źródło publiczne/prywatne i ewentualne zasady pomocy publicznej lub finansowania unijnego.

Nie wolno stosować automatycznej reguły „NGO zwolniona z podatku → dotacja nieopodatkowana”. Każda kwalifikacja ma wskazywać odbiorcę, podstawę, okres obowiązywania przepisów, warunki i poziom pewności. W razie braku danych system oznacza sprawę jako wymagającą weryfikacji podatkowej, zamiast generować kategoryczne oświadczenie.

### 14.8. Połączenie wolontariatu z budżetem i ewidencją finansową

Integracja z sekcją 13 ma umożliwiać:
- powiązanie wolontariusza z projektem, zadaniem, funkcją, okresem i pozycją budżetową;
- odrębną ewidencję godzin wolontariatu oraz rzeczywistych wydatków pieniężnych;
- ewidencję zwrotów kosztów, diet, zaliczek, ubezpieczeń i świadczeń rzeczowych;
- rejestrowanie darowizn wolontariuszy bez mieszania ich z godzinami pracy;
- wycenę wkładu osobowego i rzeczowego według reguł konkretnego konkursu, bez automatycznego uznawania jej za wydatek pieniężny;
- rozliczanie wkładu własnego i wkładu niefinansowego;
- powiązanie faktur, rachunków, przelewów, umów, list obecności, ewidencji czasu i protokołów;
- kontrolę, czy ta sama godzina, faktura lub rzecz nie została wykazana w dwóch projektach albo dwóch źródłach finansowania;
- raporty wartości świadczeń otrzymanych przez wolontariuszy i wkładu przekazanego przez nich na rzecz organizacji;
- raportowanie grantodawcy w układzie wymaganym przez jego umowę i regulamin.

Wartość pracy wolontariusza może być wkładem osobowym wykazywanym w projekcie tylko wtedy, gdy regulamin i umowa grantowa na to pozwalają oraz gdy zastosowano wymaganą metodę wyceny i dokumentowania. Nie może być automatycznie wykazywana jako wydatek gotówkowy, wynagrodzenie wypłacone ani koszt poniesiony.

### 14.9. Kontrole, role i audyt

Role: wolontariusz, koordynator wolontariatu, opiekun projektu, osoba ewidencjonująca, księgowość, osoba weryfikująca, organ zatwierdzający, grantodawca i osoba rozliczająca. Zakres dostępu do danych wolontariusza ma być ograniczony do niezbędnego minimum.

Wymagane kontrole:
- kompletność i okres obowiązywania porozumienia;
- zgodność zadań z zakresem uzgodnionym;
- prawidłowe rozliczenie kosztów i zaliczek;
- odrębność zwrotu kosztów od wynagrodzenia;
- odrębność darowizny od wkładu pracy i użyczenia;
- weryfikacja warunków ubezpieczenia i bezpieczeństwa;
- zgodność kosztu z budżetem i umową dotacji;
- zgodność wydatku z celem dotacji i okresem kwalifikowalności;
- kontrola podwójnego finansowania;
- terminowość sprawozdań i zwrotów;
- kontrola uprawnień reprezentacji i akceptacji;
- ślad zmian, korekt i zatwierdzeń.

### 14.10. Widoki aplikacji i testy odbiorcze

Dodać widoki:
- „Wolontariusze i porozumienia”;
- „Godziny i zadania wolontariackie”;
- „Świadczenia dla wolontariuszy”;
- „Wkład i darowizny wolontariuszy”;
- „Zwroty kosztów i ubezpieczenia”;
- „Dotacje i grantodawcy NGO”;
- „Wnioski o dotacje”;
- „Umowy, transze i warunki”;
- „Budżet i wkład własny”;
- „Rozliczenia i sprawozdania grantowe”;
- „Kontrola podatkowa i kwalifikowalność”.

Testy obowiązkowe:
- zwrot kosztów podróży wolontariusza z dowodami i bez dowodów;
- świadczenie rzeczowe dla wolontariusza a wynagrodzenie;
- darowizna pieniężna wolontariusza a rejestr godzin;
- użyczenie sprzętu a darowizna rzeczy;
- rezygnacja ze zwrotu kosztów a odrębna darowizna;
- wolontariat nazwany umową, która w rzeczywistości ma cechy odpłatnego zatrudnienia;
- brak porozumienia lub nieprawidłowa reprezentacja organizacji;
- świadczenie dla wolontariusza bez podstawy w porozumieniu lub przepisach;
- grant od NGO zwolnionej z CIT, lecz odbiorca o innym statusie podatkowym;
- środki grantowe pochodzące z dotacji publicznej przekazane przez NGO jako operatora;
- darowizna nazwana dotacją, lecz bez obowiązku realizacji i rozliczenia właściwego dla dotacji;
- wkład osobowy ujęty jako wydatek gotówkowy;
- te same godziny wolontariatu wykazane w dwóch grantach;
- faktura lub koszt rozliczony podwójnie;
- zmiana budżetu bez wymaganej zgody grantodawcy;
- niewykorzystana transza i obowiązek zwrotu;
- przekroczenie terminu sprawozdania;
- błędna automatyczna kwalifikacja podatkowa wynikająca wyłącznie ze zwolnienia grantodawcy.

Kryterium odbioru: system potrafi prześledzić odrębnie świadczenie przekazane wolontariuszowi, wkład wniesiony przez wolontariusza, zwrot kosztów, darowiznę, dotację i wydatek projektu; każda pozycja ma dokument, podstawę, źródło finansowania, status i historię zatwierdzeń.
