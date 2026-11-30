<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Formularze międzynarodowe: ONZ, WHO i służba na rzecz narodów

Katalog formularzy jest zintegrowany z aplikacyjnym rejestrem dokumentów Android.

## Grupy

- **ONZ:** Karta Narodów Zjednoczonych, rejestr dokumentów ODS/UN Digital Library, rezolucje Zgromadzenia Ogólnego i Rady Bezpieczeństwa, status traktatów, pełnomocnictwa, zgłoszenia OHCHR, memoranda i raporty.
- **WHO:** Konstytucja WHO, status IHR, WHO FCTC, status Porozumienia WHO w sprawie pandemii, klasyfikacje ICD/ICF/ICHI, wytyczne i raporty zdrowia publicznego.
- **Poseł Narodów:** karta służby, deklaracja służby wszystkim narodom, akt przyjęcia powołania, teczka przedstawiciela i mikronacji, karta misji humanitarnej oraz raport roczny.

## Dane domyślne

Wartości domyślne są starterami redakcyjnymi i metadanymi źródłowymi. Nie wypełniają nazwisk, numerów dokumentów, dat osobistych, podpisów, numerów akredytacji ani potwierdzeń organów. Wartości typu „do weryfikacji” pozostają jawne i wymagają uzupełnienia na podstawie dokumentu pierwotnego.

## Źródła oficjalne

- ONZ ODS: https://documents.un.org/
- UN Digital Library: https://digitallibrary.un.org/
- UN Treaty Collection: https://treaties.un.org/
- Karta NZ: https://www.un.org/en/about-us/un-charter
- Konstytucja WHO: https://www.who.int/about/governance/constitution/
- WHO Basic Documents: https://apps.who.int/gb/bd/
- Międzynarodowe Przepisy Zdrowotne: https://www.who.int/health-topics/international-health-regulations/
- Klasyfikacje WHO: https://www.who.int/standards/classifications/

## Zasady pochodzenia i wiarygodności

- Symbole dokumentów ONZ wpisuje się po potwierdzeniu w oficjalnym repozytorium.
- Numer lokalny aplikacji nie jest symbolem ONZ.
- Listy uwierzytelniające, nominacje i pełnomocnictwa muszą pochodzić od właściwego wystawcy.
- Formularze Posła Narodów są dokumentami własnymi projektu i nie udają legitymacji, nominacji ani akredytacji ONZ/WHO.
- Wpis dotyczący mikronacji dokumentuje źródła, tytuł do obszaru, faktyczne władanie, organy i relacje; sam formularz nie rozstrzyga statusu prawnego.
- Wpisy WHO muszą wskazywać wersję dokumentu i status obowiązywania wobec konkretnego państwa, jeżeli ma to znaczenie.

## Implementacja

- Katalog Kotlin: `InternationalRepresentationDocumentCatalog.kt`
- Schematy, tytuły, pola i wartości domyślne: `official_document_content.json`
- Wersja schematu treści: 5
- Grupa aplikacji: **Służba międzynarodowa**
- Trasy dokumentów są generowane z `officialGraphicDocumentTargets()`.
