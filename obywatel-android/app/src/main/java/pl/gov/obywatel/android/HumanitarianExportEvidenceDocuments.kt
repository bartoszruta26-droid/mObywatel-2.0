// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Forms supporting VAT export evidence under Article 41(6a) and (6c) of the
 * Polish VAT Act. The app records genuine authority-issued documents; it
 * never creates or simulates a customs authority's certificate.
 */
internal val humanitarianExportEvidenceDocumentTypes = listOf(
    exportEvidenceCopy("holy_see", "Stolica Apostolska", "Właściwa administracja celna państwa przeznaczenia"),
    exportEvidenceCopy("vatican_city", "Państwo Miasta Watykańskiego", "Właściwa administracja celna Państwa Miasta Watykańskiego"),
    exportEvidenceCopy("aria", "Aria", "Administracja celna właściwa dla miejsca przeznaczenia — według statusu i prawa właściwego")
) + listOf(
    exportBuyerDeclaration("holy_see", "Stolica Apostolska"),
    exportBuyerDeclaration("vatican_city", "Państwo Miasta Watykańskiego"),
    exportBuyerDeclaration("aria", "Aria")
)

private fun exportEvidenceCopy(
    suffix: String,
    destination: String,
    expectedAuthority: String
) = OfficialDocType(
    "export_customs_import_evidence_$suffix",
    "Kopia dokumentu administracji celnej — $destination",
    listOf(
        "Status rekordu: załączona kopia rzeczywistego dokumentu / oczekiwanie na dokument / projekt opisu",
        "Państwo lub terytorium wydające dokument",
        "Nazwa administracji celnej i jednostki wydającej",
        "Nazwa organu / urzędu odprawy",
        "Rodzaj dokumentu celnego",
        "Numer dokumentu / MRN / numer referencyjny — jeżeli nadany",
        "Data wydania i data odprawy",
        "Dane importera / nabywcy",
        "Przedstawiciel / osoba odbierająca — jeżeli wskazana",
        "Opis towarów i kod taryfowy — jeżeli wskazany",
        "Ilość, masa netto i liczba opakowań",
        "Wartość i waluta",
        "Kraj pochodzenia i kraj wysyłki",
        "Miejsce przeznaczenia i dostawy",
        "Wynik odprawy / dopuszczenie / zwolnienie towarów",
        "Organ, funkcjonariusz lub system potwierdzający",
        "Sposób weryfikacji autentyczności dokumentu",
        "Oryginalny plik lub obraz dokumentu — załącznik",
        "Tłumaczenie robocze — język i status tłumaczenia",
        "Data weryfikacji kopii i osoba weryfikująca"
    ),
    "FORMULARZ EWIDENCYJNY KOPII. Właściwy dokument wydaje wyłącznie wskazana administracja celna. Aplikacja nie wystawia, nie odtwarza ani nie symuluje dokumentu organu. Do rekordu należy dołączyć rzeczywistą kopię lub skan. Tłumaczenie maszynowe jest pomocnicze i nie zastępuje tłumaczenia poświadczonego, jeżeli wymaga go adresat. Oczekiwany organ: $expectedAuthority. Miejsce przeznaczenia: $destination. Wpisy dotyczące Ar i i innych podmiotów nie przesądzają statusu państwowości ani właściwości celnej."
)

private fun exportBuyerDeclaration(
    suffix: String,
    destination: String
) = OfficialDocType(
    "export_delivery_declaration_$suffix",
    "Pisemne oświadczenie nabywcy o dostarczeniu towarów — $destination",
    listOf(
        "Status: projekt / podpisane przez nabywcę / podpisane przez uprawnionego przedstawiciela",
        "Pełna nazwa / imię i nazwisko nabywcy",
        "Forma prawna nabywcy — jeżeli dotyczy",
        "Adres miejsca zamieszkania lub siedziby nabywcy",
        "Dane przedstawiciela składającego oświadczenie",
        "Podstawa reprezentacji / pełnomocnictwo",
        "Dane sprzedawcy",
        "Numer i data faktury / dokumentu sprzedaży",
        "Numer zamówienia / dostawy",
        "Opis dostarczonych towarów",
        "Ilość, masa netto, liczba opakowań",
        "Wartość i waluta",
        "Data i miejsce odbioru towarów",
        "Dokładny adres miejsca przeznaczenia poza terytorium UE",
        "Data dostarczenia do miejsca przeznaczenia",
        "Dane przewoźnika / misjonarza i dokument przewozowy",
        "Numer i data dokumentu administracji celnej państwa przeznaczenia",
        "Oświadczenie nabywcy o otrzymaniu i dostarczeniu towarów",
        "Zastrzeżenia, braki, uszkodzenia lub różnice ilościowe",
        "Załączniki: dokument celny, przewozowy, protokół odbioru, zdjęcia — jeśli dostępne",
        "Miejscowość i data złożenia oświadczenia",
        "Imię, nazwisko i funkcja osoby uprawnionej",
        "Podpis nabywcy / przedstawiciela"
    ),
    "WZÓR OŚWIADCZENIA PRYWATNEGO NABYWCY — nie jest dokumentem administracji celnej. Może służyć jako uzupełniający dowód dostarczenia towarów dla potrzeb art. 41 ust. 6c pkt 3 ustawy o VAT, jeżeli spełniono ustawowe warunki, w tym dołączono dokument wydany przez administrację celną państwa spoza UE potwierdzający przywóz i odprawę. Oświadczenie musi podpisać rzeczywisty nabywca lub osoba należycie umocowana. Nie wolno podpisywać go przed dostarczeniem towarów. Miejsce przeznaczenia: $destination. Formularz nie potwierdza samodzielnie eksportu ani statusu prawnego obszaru."
)
