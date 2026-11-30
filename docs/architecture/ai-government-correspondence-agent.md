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

**Poza zakresem:** automatyczne podpisywanie za użytkownika, obchodzenie uwierzytelnienia, automatyczne składanie niezweryfikowanych oświadczeń, masowa wysyłka, podszywanie się pod organ lub inną osobę oraz deklarowanie prawnego skutku doręczenia bez potwierdzenia właściwego kanału.
