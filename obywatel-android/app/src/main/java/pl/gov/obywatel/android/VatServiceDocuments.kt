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
    )
)
