// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Additional open-catalog evidence records for humanitarian export and final-recipient delivery. */
internal val vatServiceAdditionalEvidenceDocumentTypes = listOf(
    OfficialDocType(
        "vat_export_missionary_baggage_declaration",
        "Oświadczenie osoby przewożącej towary w bagażu",
        listOf(
            "Osoba przewożąca: imię i nazwisko, dokument/kontakt / Person carrying goods: name and contact",
            "Podmiot, na rzecz którego odbywa się przewóz / Principal on whose behalf the goods are carried",
            "Rola osoby: przewoźnik/powiernik, bez przeniesienia prawa do rozporządzania — jeżeli zgodne z ustaleniami / Role: carrier/custodian, without transfer of disposal rights where accurate",
            "Numer faktury lub zamówienia oraz identyfikator przesyłki / Invoice or order number and consignment ID",
            "Lista przedmiotów: opis, ilość i kody QR / Item list: description, quantity and QR codes",
            "Miejsce i data rozpoczęcia przewozu / Dispatch place and date",
            "Trasa i planowane przejścia graniczne — jeśli znane / Route and planned border crossings if known",
            "Miejsce docelowe i odbiorca końcowy / Destination and final recipient",
            "MRN, CN/HS i masa — wyłącznie jeżeli występują lub są wymagane / MRN, CN/HS and weight only if available or required",
            "Dokumenty celne, bilety lub inne źródła potwierdzające podróż — jeżeli dostępne / Customs documents, tickets or other journey evidence if available",
            "Data i miejsce wydania odbiorcy oraz podpis odbiorcy / Date and place of handover and recipient signature",
            "Oświadczenie o zgodności listy z rzeczywistym bagażem, data i podpis / Declaration that list matches baggage, date and signature"
        ),
        "Prywatne oświadczenie osoby przewożącej. Nie zastępuje wymaganej deklaracji celnej ani dokumentu potwierdzającego wyprowadzenie. Osoba przewożąca powinna opisać fakty zgodnie ze swoją wiedzą i wskazać podmiot, na którego rzecz działa."
    ),
    OfficialDocType(
        "vat_export_witness_statement",
        "Zeznanie / oświadczenie świadka zdarzenia eksportowego",
        listOf(
            "Dane świadka i dane kontaktowe / Witness identity and contact",
            "Dokument tożsamości lub sposób identyfikacji / Identity document or identification method",
            "Relacja świadka z nadawcą, przewoźnikiem lub odbiorcą / Relationship to sender, carrier or recipient",
            "Data, godzina i miejsce obserwowanego zdarzenia / Date, time and place of observed event",
            "Opis zdarzenia zaobserwowanego osobiście / Description of facts personally observed",
            "Towar: opis, ilość, opakowania, numery seryjne lub kody QR / Goods: description, quantity, packages, serials or QR codes",
            "Osoby uczestniczące i ich funkcje / Persons involved and their roles",
            "Miejsce wydania, trasa lub miejsce odbioru — w zakresie własnej wiedzy / Dispatch, route or receipt location within personal knowledge",
            "Dokumenty, zdjęcia, nagrania lub inne załączniki / Documents, photographs, recordings or other attachments",
            "Rozróżnienie faktów własnych od informacji zasłyszanych / Distinction between firsthand facts and hearsay",
            "Oświadczenie o prawdziwości relacji, data i podpis / Truthfulness declaration, date and signature"
        ),
        "Prywatne oświadczenie świadka. W postępowaniu podatkowym dowód z zeznań świadka przeprowadza organ na zasadach Ordynacji podatkowej, w szczególności art. 181 i 190. Formularz nie jest protokołem przesłuchania."
    ),
    OfficialDocType(
        "vat_export_recipient_receipt",
        "Oświadczenie odbiorcy końcowego o otrzymaniu towarów",
        listOf(
            "Odbiorca: osoba, placówka lub organizacja / Recipient: person, facility or organization",
            "Dane i podstawa umocowania osoby potwierdzającej / Identity and authority of confirming person",
            "Numer przesyłki, faktury, zamówienia i partii / Shipment, invoice, order and batch references",
            "Miejsce i data odbioru / Place and date of receipt",
            "Lista otrzymanych przedmiotów, ilości i stan / List of items received, quantities and condition",
            "Identyfikatory QR, numery seryjne lub numery partii / QR identifiers, serials or batch numbers",
            "Braki, nadwyżki, uszkodzenia i zastrzeżenia / Shortages, excess, damage and reservations",
            "Potwierdzenie osobistego odbioru lub wskazanie osoby, która odebrała / Personal receipt or identity of actual receiving person",
            "Zdjęcia, dokument magazynowy i inne załączniki / Photographs, warehouse record and other attachments",
            "Podpis, data, pieczęć organizacji — jeśli stosowana / Signature, date and organization stamp if used"
        ),
        "Oświadczenie dokumentuje odbiór w zakresie wiedzy podpisującego. Dla zastosowania art. 41 ust. 6c pkt 3 ustawy o VAT wymagany jest łącznie dokument administracji celnej państwa spoza UE potwierdzający przywóz i odprawę oraz pisemne oświadczenie nabywcy."
    ),
    OfficialDocType(
        "vat_export_humanitarian_organization_report",
        "Raport organizacji pomocowej z dostawy i rozdysponowania darowizny",
        listOf(
            "Nazwa organizacji, forma prawna, rejestr i kraj działania / Organization name, legal form, register and country",
            "Osoba sporządzająca raport, funkcja i umocowanie / Report author, role and authority",
            "Darczyńca, nabywca, sprzedawca i podmiot transportujący / Donor, buyer, seller and transporting party",
            "Cel działania humanitarnego i grupa odbiorców / Humanitarian purpose and beneficiary group",
            "Numer faktury, przesyłki, partii i dokumentów przewozowych / Invoice, shipment, batch and transport document references",
            "Wykaz towarów, ilości, kody QR i numery partii / Goods list, quantities, QR codes and batch numbers",
            "Data i miejsce przyjęcia towarów / Date and place of goods receipt",
            "Dokument magazynowy i osoby przyjmujące / Warehouse record and receiving staff",
            "Sposób rozdysponowania i ilości wydane beneficjentom / Distribution method and quantities delivered to beneficiaries",
            "Rejestr wydań z ograniczeniem danych osobowych / Issue register with data minimization",
            "Zwroty, straty, zniszczenia lub pozostały zapas / Returns, losses, destruction or remaining stock",
            "Załączniki: protokoły, zdjęcia, potwierdzenia, listy / Attachments: minutes, photographs, receipts, lists",
            "Data, podpis osoby odpowiedzialnej i dane kontaktowe / Date, responsible person's signature and contact details"
        ),
        "Raport organizacji pomocowej jest dowodem uzupełniającym przebieg i cel dystrybucji. Nie zastępuje samodzielnie dokumentu potwierdzającego wyprowadzenie towaru z UE."
    ),
    OfficialDocType(
        "vat_export_handover_protocol",
        "Protokół wydania i odbioru towarów",
        listOf(
            "Strona wydająca i osoba wydająca / Releasing party and person",
            "Strona odbierająca i podstawa umocowania / Receiving party and authority",
            "Data, godzina i dokładne miejsce wydania / Date, time and exact handover location",
            "Numer zamówienia, faktury, przesyłki i partii / Order, invoice, shipment and batch references",
            "Lista przedmiotów, ilości, stan i opakowania / Items, quantities, condition and packages",
            "Kody QR, numery seryjne i numery partii / QR codes, serials and batch numbers",
            "Wynik skanowania każdego kodu QR / Scan result for each QR code",
            "Dokumenty przewozowe i celne dołączone do protokołu / Transport and customs documents attached",
            "Uwagi, braki, uszkodzenia i zastrzeżenia / Notes, shortages, damage and reservations",
            "Podpisy stron i świadków / Parties' and witnesses' signatures"
        ),
        "Protokół potwierdza wydanie i odbiór w miejscu wskazanym w dokumencie. Nie przesądza samodzielnie o przekroczeniu zewnętrznej granicy UE."
    ),
    OfficialDocType(
        "vat_export_qr_inventory",
        "Ewidencja przedmiotów i kodów QR przesyłki eksportowej",
        listOf(
            "Identyfikator przesyłki i numer faktury / Consignment ID and invoice number",
            "Sprzedawca, nabywca, organizator zakupu i przewoźnik / Seller, buyer, purchasing organizer and carrier",
            "Opis każdego przedmiotu, ilość, partia i numer seryjny / Each item's description, quantity, batch and serial",
            "Unikalny identyfikator przedmiotu i token QR / Unique item ID and QR token",
            "Deklarowane miejsce przeznaczenia i odbiorca końcowy / Declared destination and final recipient",
            "Data nadania kodu QR i osoba rejestrująca / QR issuance date and registering person",
            "Historia skanowań, osoba skanująca, funkcja, data i miejsce / Scan history, scanning person, role, date and place",
            "Zdjęcia i dokumenty powiązane z każdym skanem / Photographs and documents linked to each scan",
            "Status: zarejestrowany, wydany, w transporcie, odebrany, rozbieżność / Status: registered, dispatched, in transit, received, discrepancy",
            "Eksport CSV/JSON, data wygenerowania i suma kontrolna / CSV/JSON export, generation date and checksum",
            "Potwierdzenie odbioru przez odbiorcę końcowego / Final-recipient receipt confirmation"
        ),
        "Kod QR identyfikuje pozycję ewidencji. Zapis skanu potwierdza, że aplikacja odczytała przypisany token i zarejestrowała zdarzenie; sam skan nie jest dowodem odprawy celnej ani niezależnym potwierdzeniem lokalizacji urządzenia."
    ),
    OfficialDocType(
        "vat_export_institutional_attestation",
        "Oświadczenie przedstawiciela instytucji, organizacji lub wspólnoty o odbiorze",
        listOf(
            "Instytucja, organizacja lub wspólnota i państwo / Institution, organization or community and country",
            "Osoba składająca oświadczenie, funkcja i dane kontaktowe / Declarant, office and contact details",
            "Dokument umocowania i zakres reprezentacji / Authority document and scope of representation",
            "Charakter oświadczenia: własna obserwacja, dokumentacja instytucji lub relacja osoby trzeciej / Basis: firsthand observation, institutional records or third-party account",
            "Data, miejsce i okoliczności odbioru / Date, place and circumstances of receipt",
            "Towary, ilości, numery seryjne, partie i kody QR / Goods, quantities, serials, batches and QR codes",
            "Osoba lub komórka organizacyjna przyjmująca / Receiving person or organizational unit",
            "Dokumentacja źródłowa i załączniki / Source records and attachments",
            "Oświadczenie o zakresie wiedzy i prawdziwości / Statement of knowledge scope and truthfulness",
            "Data, podpis i sposób weryfikacji podpisu / Date, signature and signature verification method"
        ),
        "Formularz jest dostępny dla przedstawicieli organizacji pomocowych, placówek medycznych, władz i wspólnot religijnych. Funkcja wystawcy nie nadaje automatycznie dokumentowi statusu dokumentu urzędowego ani kompetencji celnych."
    )
)
