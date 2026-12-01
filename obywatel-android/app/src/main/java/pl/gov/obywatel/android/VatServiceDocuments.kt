// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Working forms for export transactions. These are private transaction records,
 * not customs declarations, export confirmations or tax rulings.
 * Machine-translated copies must remain linked to the Polish source.
 */
internal val vatServiceDocumentTypes = listOf(
    OfficialDocType(
        "vat_export_transaction_checklist",
        "Karta transakcji eksportowej / Export transaction record",
        listOf(
            "Sprzedawca: pełna nazwa, adres, NIP/VAT ID / Seller: legal name, address, VAT ID",
            "Nabywca: pełna nazwa, adres, państwo, identyfikator / Buyer: legal name, address, country, identifier",
            "Numer EORI sprzedawcy, nabywcy lub przedstawiciela — jeśli dotyczy / EORI number, if applicable",
            "Numer i data zamówienia / Purchase order number and date",
            "Numer i data faktury / Invoice number and date",
            "Towary: opis, CN/HS, ilość, jednostka, wartość i waluta / Goods: description, CN/HS, quantity, unit, value and currency",
            "Kraj i dokładne miejsce przeznaczenia poza UE / Country and exact destination outside the EU",
            "Podmiot organizujący transport i odpowiedzialność za wywóz / Party arranging transport and export responsibility",
            "Przewoźnik, numer przesyłki, MRN i urząd wywozu — jeśli dostępne / Carrier, shipment reference, MRN and customs office, if available",
            "Data wydania, data wywozu i data dostarczenia / Dispatch, exit and delivery dates",
            "Dowód wywozu z UE: rodzaj, numer, data, źródło, załącznik / Evidence of exit from EU: type, number, date, source, attachment",
            "Dowód dostarczenia poza UE / Proof of delivery outside the EU",
            "Dokument importowy i odprawa w kraju przeznaczenia — jeśli stosowany art. 41 ust. 6c pkt 3 / Import and customs-clearance document where relying on Article 41(6c)(3)",
            "Oświadczenie nabywcy o dostarczeniu — jeśli stosowany art. 41 ust. 6c pkt 3 / Buyer's delivery declaration where relying on Article 41(6c)(3)",
            "Data otrzymania dowodów i termin rozliczenia VAT / Date evidence received and VAT filing deadline",
            "Osoba weryfikująca, data kontroli i uwagi / Reviewer, review date and notes"
        ),
        "Karta kontrolna sprzedawcy. Stawka 0% nie jest automatycznym zwolnieniem nabywcy. Zastosowanie wymaga rzeczywistego eksportu w rozumieniu art. 2 pkt 8 ustawy o VAT oraz dowodów określonych w art. 41 ust. 6–7a. Nie zaznaczać spełnienia warunku bez dokumentu źródłowego."
    ),
    OfficialDocType(
        "vat_export_buyer_delivery_declaration",
        "Oświadczenie nabywcy o dostarczeniu towarów / Buyer's declaration of delivery",
        listOf(
            "Nabywca i adres siedziby / Buyer and registered address",
            "Osoba podpisująca, funkcja i podstawa reprezentacji / Signatory, title and authority",
            "Sprzedawca i dane kontaktowe / Seller and contact details",
            "Numer faktury, zamówienia i przesyłki / Invoice, order and shipment references",
            "Opis, ilość i identyfikacja dostarczonych towarów / Description, quantity and identification of goods received",
            "Państwo i dokładny adres miejsca dostarczenia poza UE / Country and exact delivery address outside the EU",
            "Data odbioru i potwierdzenie zgodności / Receipt date and confirmation of conformity",
            "Przewoźnik i dokument przewozowy / Carrier and transport document",
            "Numer dokumentu celnego importowego i organ wydający / Import customs document reference and issuing authority",
            "Różnice, braki, uszkodzenia lub zastrzeżenia / Discrepancies, shortages, damage or reservations",
            "Wykaz załączników / List of attachments",
            "Miejscowość, data i podpis osoby uprawnionej / Place, date and authorized signature"
        ),
        "Prywatne oświadczenie nabywcy. W szczególności może być jednym z elementów zestawu dowodowego z art. 41 ust. 6c pkt 3, ale tylko łącznie z dokumentem administracji celnej państwa spoza UE potwierdzającym przywóz i odprawę. Nie zastępuje dokumentu celnego."
    ),
    OfficialDocType(
        "vat_export_customs_evidence_register",
        "Rejestr dokumentu celnego i potwierdzenia wywozu / Customs evidence register",
        listOf(
            "Państwo i administracja celna / Country and customs authority",
            "Urząd odprawy i urząd wyprowadzenia / Office of clearance and office of exit",
            "Rodzaj dokumentu i system źródłowy / Document type and source system",
            "MRN, numer zgłoszenia lub inny identyfikator / MRN, declaration number or other reference",
            "Data przyjęcia zgłoszenia, odprawy i wyprowadzenia / Declaration acceptance, clearance and exit dates",
            "Dane eksportera, importera i przedstawiciela / Exporter, importer and representative",
            "Towary, kody CN/HS, ilości i masa / Goods, CN/HS codes, quantities and weight",
            "Wynik odprawy i potwierdzenie fizycznego wyprowadzenia / Clearance result and confirmation of physical exit",
            "Oryginalny plik elektroniczny, podpis lub dane walidacyjne / Original electronic file, signature or validation data",
            "Adres źródła i sposób sprawdzenia autentyczności / Source location and authenticity verification method",
            "Tłumaczenie robocze, język, silnik i data / Working translation, language, engine and date",
            "Status kontroli: niezweryfikowany / zweryfikowany / zakwestionowany / Review status: unverified / verified / disputed"
        ),
        "Rejestr załącznika. Dokument urzędowy wydaje właściwa administracja celna. Aplikacja nie generuje MRN, komunikatu IE-599 ani potwierdzenia organu i nie może zastępować oryginalnego pliku."
    ),
    OfficialDocType(
        "vat_export_transport_evidence",
        "Potwierdzenie przewozu i dostarczenia / Transport and delivery evidence",
        listOf(
            "Przewoźnik lub operator pocztowy / Carrier or postal operator",
            "Numer listu przewozowego, przesyłki lub tracking / Waybill, shipment or tracking number",
            "Nadawca, odbiorca i adres dostawy / Consignor, consignee and delivery address",
            "Opis przesyłki, liczba opakowań i masa / Shipment description, package count and weight",
            "Miejsce nadania, trasa i miejsce docelowe poza UE / Dispatch point, route and destination outside the EU",
            "Data odbioru przez przewoźnika i doręczenia / Carrier acceptance and delivery dates",
            "Potwierdzenie doręczenia z systemu przewoźnika / Carrier-system proof of delivery",
            "Dane osoby odbierającej / Recipient details",
            "Oryginalny dokument lub eksport danych z systemu / Original document or system data export",
            "Uwagi o zwrocie, zmianie trasy lub niedoręczeniu / Return, rerouting or non-delivery notes"
        ),
        "Dokument przewoźnika lub operatora pocztowego może stanowić dowód na warunkach art. 41 ust. 6c pkt 1–2. Zapis aplikacji nie zastępuje oryginalnego dokumentu od przewoźnika."
    ),
    OfficialDocType(
        "vat_export_sale_terms",
        "Uzgodnienie warunków sprzedaży eksportowej / Export sale and delivery terms",
        listOf(
            "Strony umowy i dane rejestrowe / Contracting parties and registration details",
            "Towary, specyfikacja, ilość, cena i waluta / Goods, specification, quantity, price and currency",
            "Państwo przeznaczenia poza UE / Destination country outside the EU",
            "Uzgodniona reguła Incoterms 2020, miejsce i wersja / Agreed Incoterms 2020 rule, named place and version",
            "Strona odpowiedzialna za zgłoszenie wywozowe / Party responsible for export declaration",
            "Strona organizująca transport i ubezpieczenie / Party arranging transport and insurance",
            "Obowiązek przekazania MRN i dowodu wyprowadzenia / Obligation to provide MRN and exit evidence",
            "Obowiązek przekazania dokumentu importowego i potwierdzenia dostawy / Obligation to provide import and delivery evidence",
            "Termin przekazania dokumentów / Deadline for providing evidence",
            "Postępowanie w razie braku wywozu, zwrotu lub braku dowodów / Procedure if export fails, goods are returned or evidence is missing",
            "Czy strony ustanawiają odrębną zwrotną kaucję zabezpieczającą dokumenty eksportowe — tak/nie / Separate refundable security deposit for export evidence — yes/no",
            "Kwota kaucji, waluta i sposób obliczenia (np. równowartość kwoty VAT) / Deposit amount, currency and calculation method (e.g. equivalent to VAT amount)",
            "Wyraźne potwierdzenie, że kaucja nie jest częścią ceny ani zaliczką i nie podlega automatycznemu zaliczeniu na cenę / Express confirmation that deposit is not part of price or advance and is not automatically credited to price",
            "Warunki, lista dowodów i termin zwrotu kaucji / Deposit release conditions, evidence list and refund deadline",
            "Przypadki zatrzymania lub potrącenia, tryb rozliczenia części bezspornej / Grounds for retention or set-off and settlement of undisputed amount",
            "Dowód wpłaty i odrębna ewidencja kaucji / Deposit payment evidence and separate ledger",
            "Prawo właściwe, język umowy i rozstrzyganie sporów / Governing law, contract language and dispute resolution",
            "Data, podpisy i załączniki / Date, signatures and annexes"
        ),
        "Projekt uzgodnienia handlowego. Nie tworzy prawa do stawki 0% i nie wiąże organu podatkowego. Strony powinny uzgodnić odpowiedzialność za transport, zgłoszenie celne i termin przekazania autentycznych dowodów."

    ),
    OfficialDocType(
        "vat_export_security_deposit",
        "Umowa kaucji zabezpieczającej dowody eksportu / Export evidence security deposit agreement",
        listOf(
            "Sprzedawca, nabywca i dane rejestrowe / Seller, buyer and registration details",
            "Numer umowy, zamówienia i faktury / Agreement, order and invoice references",
            "Towary, cena netto, waluta i kraj przeznaczenia poza UE / Goods, net price, currency and destination outside the EU",
            "Kwota kaucji i metoda kalkulacji, w tym równowartość VAT — jeśli tak uzgodniono / Deposit amount and calculation, including VAT-equivalent amount if agreed",
            "Oświadczenie, że kaucja jest zwrotna, odrębna od ceny i nie jest zaliczką / Statement that deposit is refundable, separate from price and not an advance",
            "Dowód wpłaty, data i rachunek/pozycja ewidencyjna / Payment evidence, date and separate ledger reference",
            "Lista dowodów wymaganych do zwolnienia kaucji / Evidence required to release the deposit",
            "Termin dostarczenia dowodów i termin zwrotu po ich akceptacji / Evidence submission deadline and refund deadline after acceptance",
            "Osoba weryfikująca, kryteria akceptacji i obowiązek wskazania braków / Reviewer, acceptance criteria and duty to identify deficiencies",
            "Częściowy wywóz lub odbiór, uszkodzenie, utrata, zwrot i rozbieżności / Partial export or receipt, damage, loss, return and discrepancies",
            "Podstawa, limit i procedura zatrzymania lub potrącenia kaucji / Grounds, limit and procedure for retaining or setting off the deposit",
            "Data i dowód zwrotu, kwota zwrócona i ewentualnie zatrzymana / Refund date and evidence, refunded amount and any retained amount",
            "Potwierdzenie, że kaucja nie zastępuje wymogów celnych ani warunków stawki 0% / Confirmation that deposit does not replace customs requirements or zero-rate conditions",
            "Prawo właściwe, język, podpisy i załączniki / Governing law, language, signatures and annexes"
        ),
        "Wzór umowy cywilnej. Kaucja musi być rzeczywiście zwrotna, gwarancyjna i niezaliczana na cenę. Jeżeli w istocie jest częścią ceny lub zaliczką, jej nazwa nie wyłącza skutków VAT. Warunki zwrotu, zatrzymania i potrącenia wymagają indywidualnego uzgodnienia."
    ),
    OfficialDocType(
        "vat_export_seller_due_diligence",
        "Protokół weryfikacji dowodów eksportu przez sprzedawcę / Seller's export evidence due diligence record",
        listOf(
            "Dokument, wystawca, państwo, organ, numer i data / Document, issuer, country, authority, reference and date",
            "Sposób otrzymania dokumentu i lokalizacja oryginalnego pliku / How the document was received and original file location",
            "Powiązanie z fakturą, towarem, ilością, masą i przesyłką / Link to invoice, goods, quantity, weight and shipment",
            "Sprawdzenie danych stron, numerów referencyjnych i zgodności pozycji / Check of parties, references and line-item consistency",
            "Dostępny kanał weryfikacji źródła i wynik sprawdzenia / Available source-verification channel and result",
            "Sprawdzenie podpisu, kodu QR, domeny, sumy kontrolnej lub metadanych — jeśli dostępne / Signature, QR, domain, checksum or metadata checks, if available",
            "Kontakt z wystawcą lub nabywcą: data, kanał, pytanie i odpowiedź / Contact with issuer or buyer: date, channel, question and response",
            "Ograniczenia techniczne, brak dostępu do systemu lub brak publicznego rejestru / Technical limitations, unavailable system access or absence of a public register",
            "Sygnały ostrzegawcze, rozbieżności i sposób ich wyjaśnienia / Red flags, discrepancies and how they were addressed",
            "Wynik: spójny w zakresie możliwym do sprawdzenia / wymaga wyjaśnień / istotne rozbieżności / brak możliwości dalszej weryfikacji / Result: consistent within available checks / clarification required / material discrepancies / no further verification possible",
            "Uzasadnienie, osoba weryfikująca, data i załączniki / Rationale, reviewer, date and attachments"
        ),
        "Protokół dokumentuje racjonalne czynności i obiektywne granice weryfikacji sprzedawcy. Nie jest urzędowym potwierdzeniem autentyczności ani wiążącą oceną podatkową. Brak dostępu sprzedawcy do wewnętrznego systemu celnego nie oznacza sam przez się winy; sprzedawca powinien opisać dostępne kontrole i konkretne sygnały ostrzegawcze."
    ),
    OfficialDocType(
        "vat_export_mngo_status_record",
        "Karta statusu fundacji prowadzącej działalność międzynarodową (M-NGO) / International NGO status record",
        listOf(
            "Nazwa fundacji, numer KRS, NIP i REGON / Foundation name, KRS, tax and statistical identifiers",
            "Aktualny odpis KRS i data pobrania / Current KRS extract and retrieval date",
            "Statut, wersja, data uchwalenia i wpisu do KRS / Articles of association, version, adoption and registration dates",
            "Postanowienie sądu rejestrowego dotyczące wpisu lub zmiany statutu / Registry court order on registration or statute amendment",
            "Postanowienia statutu dotyczące działalności międzynarodowej / Articles governing international activities",
            "Państwa, partnerzy, placówki i projekty międzynarodowe / Countries, partners, facilities and international projects",
            "Dowody rzeczywiście prowadzonej działalności poza Polską / Evidence of actual activities outside Poland",
            "Status OPP: tak/nie, podstawa i dokument KRS / Public-benefit status: yes/no, legal basis and KRS record",
            "Odrębne decyzje, akty uznania lub interpretacje organów — jeśli istnieją / Separate recognition acts, decisions or tax rulings, if any",
            "Stanowisko organizacji w sprawie określenia M-NGO i data jego przyjęcia / Organization's position on the M-NGO designation and adoption date"
        ),
        "Karta dokumentuje stanowisko, że polska fundacja wpisana do KRS, której statut i rzeczywista działalność obejmują wymiar międzynarodowy, jest polską NGO prowadzącą działalność międzynarodową (M-NGO). Nie wymaga podawania numeru nieustalonego formularza rejestracji M-NGO. Karta nie zastępuje odrębnych przesłanek szczególnego zwrotu podatku z § 6c rozporządzenia MF ani indywidualnej oceny VAT."
    ),
    OfficialDocType(
        "vat_refund_mngo_application_6c",
        "Wniosek o zwrot VAT dla organizacji międzynarodowej / M-NGO — § 6c i § 7c",
        listOf(
            "Adresat: Naczelnik Drugiego Urzędu Skarbowego Warszawa-Śródmieście — wyłącznie dla kategorii § 6c ust. 1 pkt 1 / Addressee: Head of Second Tax Office Warszawa-Śródmieście — only for § 6c(1)(1) category",
            "Wnioskodawca: Fundacja Wspierania Rodzin - ARIA / Applicant: Fundacja Wspierania Rodzin - ARIA",
            "KRS 0000956857, NIP 9710730770, REGON 521459465 / Registry and tax identifiers",
            "Adres: ul. Termalna 1, 09-500 Gostynin, Polska / Registered address",
            "Aktualny odpis KRS, statut i postanowienia sądu / Current KRS extract, articles and court orders",
            "Uzasadnienie statusu organizacji międzynarodowej/M-NGO oraz dokumenty uznania, jeżeli istnieją / Rationale for international NGO status and recognition documents, if any",
            "Okres kwartalny objęty wnioskiem / Quarterly claim period",
            "Wartość i ilość nabytych towarów / Value and quantity of purchased goods",
            "Kwota żądanego zwrotu VAT / VAT refund amount requested",
            "Numer rachunku bankowego Fundacji / Foundation bank account number",
            "Zestawienie faktur i numery KSeF, jeżeli zostały nadane / Invoice schedule and KSeF IDs, if assigned",
            "Dowody pełnej zapłaty należności obejmującej VAT / Proof of full payment including VAT",
            "Dokumenty potwierdzające wywóz poza UE / Evidence of export outside the EU",
            "Dokumentacja wykazująca wyłączne przeznaczenie towarów na działalność humanitarną, charytatywną lub edukacyjną poza UE / Evidence of exclusive humanitarian, charitable or educational use outside the EU",
            "Wyłączenie alkoholu i wyrobów tytoniowych / Exclusion of alcohol and tobacco products",
            "Podpisy zgodne z aktualnym sposobem reprezentacji KRS i uchwała, jeżeli wymagana / Signatures under current KRS representation rules and board resolution if required"
        ),
        "Projekt wniosku sporządzanego w formie pisma, ponieważ § 7c nie ustanawia odrębnego urzędowego wzoru dla tej kategorii zwrotu. Nie mylić z formularzem dla podmiotów z państw trzecich z Dz.U. 2026 poz. 736. Wniosek nie może być wysłany bez danych faktur, kwot, ilości, numeru rachunku i kompletu dowodów. Sam opis M-NGO nie przesądza o spełnieniu kategorii z § 6c ust. 1 pkt 1."
    ),
    OfficialDocType(
        "vat_refund_mngo_evidence_schedule",
        "Zestawienie dowodów do wniosku o zwrot VAT — § 6c",
        listOf(
            "Numer pozycji, dostawca, NIP i adres dostawcy / Item, supplier, tax ID and supplier address",
            "Numer i data faktury oraz numer KSeF, jeżeli nadany / Invoice number, date and KSeF ID if assigned",
            "Opis towaru, ilość, jednostka, wartość i kwota VAT / Goods description, quantity, unit, value and VAT amount",
            "Data i dowód pełnej zapłaty faktury / Date and proof of full invoice payment",
            "Dokument wywozu poza UE, MRN i dane urzędu / Export document, MRN and customs office",
            "Kraj i miejsce wykorzystania towarów poza UE / Country and place of use outside the EU",
            "Nazwa programu humanitarnego, charytatywnego lub edukacyjnego / Humanitarian, charitable or educational programme",
            "Dokumenty wykazujące wyłączne przeznaczenie towarów na ten program / Evidence of exclusive allocation to that programme",
            "Potwierdzenie odbioru i wydania beneficjentowi / Receipt and beneficiary handover evidence",
            "Kontrola wyłączeń: napoje alkoholowe, tytoń i wyroby tytoniowe / Exclusion check: alcoholic beverages and tobacco",
            "Suma wartości towarów, ilości i VAT objętego wnioskiem / Totals of goods value, quantity and VAT claimed"
        ),
        "Załącznik roboczy do wniosku z § 7c. Każda pozycja musi być powiązana z fakturą, pełną zapłatą, dowodem wywozu i dokumentacją przeznaczenia towarów. Nie wpisywać danych szacunkowych jako rzeczywistych."
    ),
    OfficialDocType(
        "vat_export_third_party_access_limits",
        "Protokół braku dostępu do danych osób trzecich / Third-party information access limitations",
        listOf(
            "Osoba lub podmiot posiadający informację / Person or entity holding the information",
            "Rodzaj informacji, której sprzedawca nie może uzyskać / Type of information unavailable to the seller",
            "Czy osoba trzecia jest stroną umowy ze sprzedawcą? / Is the third party a contracting party of the seller?",
            "Czy istnieje przepis lub umowa nakładająca obowiązek odpowiedzi? / Is there a statutory or contractual duty to respond?",
            "Czy sprzedawca ma prawną podstawę żądania danych i ich przetwarzania? / Does the seller have a legal basis to request and process the data?",
            "Czy istnieje publiczny rejestr lub kanał weryfikacji dostępny sprzedawcy? / Is a public register or verification channel available?",
            "Próby kontaktu, daty, kanały i odpowiedzi — jeśli podejmowane / Contact attempts, dates, channels and replies, if made",
            "Powód braku informacji: brak obowiązku odpowiedzi / ochrona danych / tajemnica / brak kanału / odmowa / Reason: no duty to respond / data protection / secrecy / no channel / refusal",
            "Czy sprzedawca posiada dokumenty wymagane przez art. 41 ust. 6–6c? / Does the seller hold evidence required by VAT Act Article 41(6)–(6c)?",
            "Czy brak danych tylko uniemożliwia dalsze potwierdzenie, czy podważa autentyczność lub powiązanie dowodu z dostawą? / Does missing information only prevent further verification or undermine authenticity/link to the supply?",
            "Ryzyko podatkowe, umowne zabezpieczenia i dalsze działania / Tax risk, contractual safeguards and next steps"
        ),
        "Brak odpowiedzi osoby trzeciej, która nie ma obowiązku odpowiadać, nie jest sam przez się dowodem winy sprzedawcy. Nie zastępuje to jednak ustawowych dowodów eksportu. Protokół rozdziela brak możliwości pozyskania dodatkowych danych od braku dokumentów wymaganych do stawki 0%."
    )
)
