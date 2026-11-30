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

## Rozszerzona podstawa prawna i funkcje obywatelskie

Rozwinięte opracowanie prawne znajduje się w:
- `docs/audits/rozszerzona-podstawa-prawna-mikropanstwo-sluzba-narodow-who.md` — mikropaństwo/enklawa, kryteria Montevideo, tytuł terytorialny, funkcja „Posła Narodów”, zdrowie, rozwój, gospodarność, reprezentacja w ONZ i WHO;
- `obywatel-android/app/src/main/assets/content/legal_reference_texts.json` — cztery nowe teksty w sekcji `texts`: `micronation_statehood`, `nations_un_service`, `international_representation`, `who_health_representation`. Wersja schematu tekstów prawnych: 5.

### Zasady prezentacji prawnej

- Argumenty wspierające społeczną i rzeczniczą działalność należy eksponować wprost: Karta NZ art. 1, 55–56; Konstytucja WHO; ICESCR art. 12; Deklaracja o prawie do rozwoju; Karta NZ art. 71.
- Nazwa „Poseł Narodów” jest w projekcie opisana jako funkcja obywatelsko-rzecznicza, o ile nie istnieje odrębne, formalne uwierzytelnienie przez właściwy organ ONZ.
- Reprezentacja własnego podmiotu, pełnomocnictwo cywilne, udział NGO w konsultacjach ECOSOC i reprezentacja państwa członkowskiego w ONZ są odrębnymi trybami.
- Konwencja Montevideo stanowi podstawę argumentacji o kryteriach państwowości i niezależności istnienia politycznego od uznania; dokumentacja musi oddzielnie wykazać kryteria art. 1 i tytuł do terytorium.
- Nie wolno utożsamiać najmu, dzierżawy, użyczenia lub własności nieruchomości z przeniesieniem suwerenności terytorialnej.
- Informacje o warunkach proceduralnych i zakresie kompetencji są zachowywane, aby opis prawny nie sugerował skutków, których dany przepis nie ustanawia.

## Dokumenty do udziału w procedurach ONZ i współpracy z WHO

W katalogu aplikacji dodano edytowalne teczki i formularze przygotowawcze:

- `un_ecosoc_consultative_status_application` — wniosek NGO o status konsultacyjny ECOSOC;
- `un_dgc_association_application` — wniosek o stowarzyszenie z Departamentem Komunikacji Globalnej ONZ;
- `un_event_adhoc_accreditation_request` — akredytacja ad hoc na konkretne wydarzenie ONZ;
- `un_ecosoc_written_statement` — oświadczenie pisemne NGO do ECOSOC;
- `un_ecosoc_oral_statement_request` — przygotowanie wniosku o dopuszczenie wystąpienia ustnego;
- `ohchr_special_procedures_submission` — zgłoszenie osoby, grupy lub NGO do procedur specjalnych OHCHR;
- `who_civil_society_engagement_request` — wniosek o określoną formę współpracy z WHO;
- `un_individual_civil_society_submission` — indywidualne memorandum lub informacja obywatelska do właściwego adresata ONZ.

Każdy formularz jest dokumentem przygotowawczym. Wniosek ECOSOC składa organizacja spełniająca kryteria kwalifikacyjne, w tym wymóg co najmniej dwóch lat oficjalnego istnienia, rzeczywistej działalności, demokratycznego zarządzania i rozliczalności. DGC, akredytacje ad hoc, OHCHR i WHO stosują odrębne kanały i warunki. Samo przygotowanie lub wysłanie formularza nie oznacza przyznania statusu, akredytacji, przyjęcia stanowiska ani prawa do wystąpienia.

Źródła proceduralne:
- ECOSOC NGO Branch — kryteria i udział NGO: https://www.un.org/en/desa/giving-civil-society-voice-united-nations
- DGC Civil Society Platform — profile i akredytacja ad hoc: https://www.un.org/en/node/229903
- DGC — wymagane dokumenty do akredytacji wydarzeniowej: https://www.un.org/en/node/229901
- OHCHR — formularz zgłoszenia do procedur specjalnych: https://spsubmission.ohchr.org/
- WHO — Konstytucja i właściwe mechanizmy współpracy: https://www.who.int/about/governance/constitution/
