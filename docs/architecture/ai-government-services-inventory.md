<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Zakładka Usługi — punkty wejścia dla asystenta

Stan źródeł Androida na `main` w commicie `6deb1816d0df2ba2d4e88c3efc9a43b684215d2e`. Zestawienie obejmuje statyczne trasy ekranu głównego. Dostępność uprawnień użytkownika, działanie portali oraz zgodność konkretnych procedur wymagają osobnej weryfikacji.

## Kafelki aplikacji

`MainActivity.kt` filtruje 34 wpisy listy `services` i przekazuje tytuł do `openService`. Ten sam mechanizm obsługuje wyniki wyszukiwania. Przy projektowaniu narzędzi agenta warto powiązać trasę ze stabilnym identyfikatorem, ponieważ obecna nawigacja zależy od polskiego napisu.

| Kafelek | Cel w kodzie |
|---|---|
| Ewidencja QR przesyłek VAT | `showVatQrRegistry` |
| Portfel | `showDemoDocuments` |
| Odpis z rejestru podmiotów | `EntityRegistryExtractScreen` |
| Polak za granicą | `ServiceDetailScreen` |
| Płatności | `ServiceDetailScreen` |
| Zdrowie | `ServiceDetailScreen` |
| eKarta Szczepień | `FamilyHealthRecordsScreen` |
| Dane dzieci | `FamilyHealthRecordsScreen` |
| Formularze dokumentów | `OfficialDocumentsScreen` |
| Dokumenty Rodowe | `FamilyEntityDocumentsScreen` |
| Dokumenty rejestru podmiotów | `FamilyEntityDocumentsScreen` |
| Dokumenty Kościelne | `ChurchDocumentsScreen` |
| Zasoby identyfikacji dokumentów | `InstitutionalSymbolCatalogPanel + DocumentBrandAssetsScreen` |
| Dokumenty PDF i podpisy elektroniczne | `SignedPdfDocumentsScreen` |
| Transport | `ServiceDetailScreen` |
| Mandaty | `ServiceDetailScreen` |
| Sprawdź PESEL | `ServiceDetailScreen` |
| Zastrzeż PESEL | `ServiceDetailScreen` |
| Bilety | `ServiceDetailScreen` |
| Bezpieczeństwo | `ServiceDetailScreen` |
| Środowisko | `ServiceDetailScreen` |
| Ustawienia | `selectedTab = 4` |
| Zaświadczenia | `showCertificates` |
| Sprawy rodzinne | `ServiceDetailScreen` |
| Edukacja | `ServiceDetailScreen` |
| Praca | `ServiceDetailScreen` |
| Finanse i podatki | `ServiceDetailScreen` |
| Nieruchomości | `ServiceDetailScreen` |
| Prawo i obywatel | `ServiceDetailScreen` |
| Kultura i dziedzictwo | `ServiceDetailScreen` |
| Sport | `ServiceDetailScreen` |
| Organizacje społeczne | `ServiceDetailScreen` |
| Kościół i wspólnoty | `ServiceDetailScreen` |
| Pozostałe | `ServiceDetailScreen` |

`ServiceDetailScreen` wyświetla opis. Dla „Zdrowia” i „Bezpieczeństwa” udostępnia też przejście do portfela. „Formularze dokumentów” otwierają `OfficialDocumentsScreen(readOnly = false)`. „Dane dzieci”, „eKarta Szczepień” i „Dokumenty PDF i podpisy elektroniczne” otwierają widoki z `readOnly = true`. Każdy adapter do uzupełniania pól wymaga odrębnego sprawdzenia modelu formularza, walidacji i miejsca zapisu. Nazwa „Płatności” prowadzi do opisu usługi.

## Przeglądarka usług publicznych

Dodatkowa karta w zakładce otwiera `ui.services.PublicServicesScreen` poprzez `showPublicServicesBrowser`. W aktywnej liście `govServices` znajdują się poniższe 24 wpisy. Adresy i etykiety pochodzą z kodu aplikacji. Flaga `direct` służy ekranowi do liczenia pozycji online. Uprawnienie narzędzia AI do wykonania operacji wymaga osobnej decyzji. Osobny plik `PublicServicesBrowserScreen.kt` ma własną listę i nie jest celem tego przycisku.

| Wpis portalu | Adres zapisany w aplikacji | Dostęp według katalogu |
|---|---|---|
| Katalog usług dla obywatela | `https://www.gov.pl/web/gov/uslugi-dla-obywatela` | Katalog |
| mObywatel — portal | `https://mobywatel.gov.pl/` | Portal |
| Profil Zaufany | `https://pz.gov.pl/` | Wymaga logowania |
| Pismo ogólne do urzędu | `https://www.gov.pl/web/gov/wyslij-pismo-ogolne` | Wymaga logowania |
| e-Doręczenia | `https://www.gov.pl/web/e-doreczenia` | Wymaga logowania |
| ePUAP | `https://epuap.gov.pl/` | Wymaga logowania |
| Dowód osobisty | `https://www.gov.pl/web/gov/uzyskaj-dowod-osobisty` | Część online |
| Paszport | `https://www.gov.pl/web/gov/uzyskaj-paszport` | Część online |
| Zastrzeż PESEL | `https://www.gov.pl/web/gov/zastrzez-swoj-numer-pesel-lub-cofnij-zastrzezenie` | Wymaga logowania |
| Punkty karne | `https://www.gov.pl/web/gov/sprawdz-swoje-punkty-karne` | Wymaga logowania |
| Historia pojazdu | `https://historiapojazdu.gov.pl/` | Usługa online |
| Internetowe Konto Pacjenta | `https://pacjent.gov.pl/internetowe-konto-pacjenta` | Wymaga logowania |
| e-Urząd Skarbowy | `https://www.podatki.gov.pl/e-urzad-skarbowy/` | Wymaga logowania |
| Twój e-PIT | `https://www.podatki.gov.pl/twoj-e-pit/` | Wymaga logowania |
| PUE / eZUS | `https://www.zus.pl/portal/logowanie.npi` | Wymaga logowania |
| CEIDG | `https://ceidg.gov.pl/` | Usługa online |
| Biznes.gov.pl | `https://www.biznes.gov.pl/` | Część online |
| KRS — eKRS | `https://ekrs.ms.gov.pl/` | Część online |
| Księgi wieczyste | `https://ekw.ms.gov.pl/` | Usługa online |
| Geoportal | `https://www.geoportal.gov.pl/` | Usługa online |
| PFRON | `https://www.pfron.org.pl/` | Portal |
| Emp@tia | `https://empatia.mpips.gov.pl/` | Wymaga logowania |
| Dane.gov.pl | `https://dane.gov.pl/` | Katalog |
| Jakość powietrza GIOŚ | `https://powietrze.gios.gov.pl/` | Usługa online |

## Pierwsze adaptery testowe

1. Nawigacja może otworzyć konkretny lokalny formularz. Test powinien potwierdzić jego identyfikator, uprawnienie do edycji i brak zmiany danych po samym otwarciu.
2. Dla e-Doręczeń ministerstwo dokumentuje osobno wyszukiwanie adresu przez SE API i operacje na wiadomościach przez UA API. W aplikacji istnieje odsyłacz do portalu. Testowy adapter może zwrócić fikcyjny adres i przygotować podgląd przesyłki. Źródło: https://www.gov.pl/web/e-doreczenia/interfejsy-api
3. Integracja z Węzłem Krajowym wymaga przejścia przez procedurę przyłączenia dostawcy usług. Otwarcie portalu przez użytkownika i sesja testowego adaptera powinny zachować odrębne granice uprawnień. Źródło: https://www.gov.pl/web/cyfryzacja/wezel-krajowy---dokumentacja-dotyczaca-integracji-z-wezlem-krajowym

## Lokalny podgląd formularza

`OfficialFormDraftAdapter.template` korzysta z identyfikatora dokumentu i etykiet rozstrzygniętych dla otwartego edytora. `preview` odwzorowuje zatwierdzone pola `field_N` na klucze wartości `fN` używane przez `OfficialDocumentsScreen`. Sprawdza zgodność formularza, etykiety, pozycji i zgody na wartość. Zwraca kopię rekordu do podglądu. Testy wywołują adapter na fikcyjnych danych. W trybie edycji przycisk „Uzupełnij dane osobowe z dokumentu” otwiera listę lokalnych źródeł. Po wyborze źródła adapter proponuje imię lub nazwisko tylko dla pustego pola z jednoznaczną, identyczną etykietą. Każde pole wymaga przeglądu, a zaakceptowane wartości trafiają do edytora. Zapis nadal wymaga oddzielnej czynności. Funkcja nie uruchamia modelu ani portalu.

Powiązane usługi, ograniczenia ich integracji oraz lokalne zasady potwierdzania opisuje [moduł logowania](ai-government-login.md).

Test interfejsu `OfficialFormPrefillTest` używa fikcyjnego rekordu Karty Dużej Rodziny. Sprawdza odrzucenie propozycji, osobne potwierdzenie pola i zatwierdzenie projektu. Dopiero ostatnia czynność zmienia lokalny edytor. Test porównuje także dane dokumentu źródłowego i wcześniej wypełnione pole.

Zmiana formularza docelowego albo jego schematu pól zamyka rozpoczęty przegląd. Test przełącza formularz i przesuwa pole na inną pozycję już po potwierdzeniu wartości. Każdy nowy schemat wymaga ponownego wyboru źródła i zgody.
