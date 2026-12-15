<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# WHO / FHIR — etap 4

Źródła: https://icd.who.int/docs/icd-api/APIDoc-Version2/ ; https://icd.who.int/docs/icd-api/SupportedClassifications/ ; https://icd.who.int/docs/icd-api/ReleaseNotes-Version2.6/ ; https://hl7.org/fhir/R4/bundle.html ; https://github.com/OpenSRP/fhircore ; https://github.com/ohs-foundation/android-fhir .

WHO API v2 udostępnia liniaryzacje mms i icf. Dodano konstrukcję żądania metadanych wydania (bez transmisji, tokena i danych pacjenta), nagłówki API-Version, Accept i Accept-Language oraz udokumentowany snapshot języków wydania 2026-01. Polski nie jest wymieniony w tym wydaniu dla mms lub icf; niemiecki mms jest prerelease. Dostęp wymaga rejestracji, a sekret OAuth nie może trafić do APK. Preferować zatwierdzone zaplecze albo oficjalne lokalne wdrożenie API. Nie kopiować klasyfikacji bez sprawdzenia licencji. Nie uruchomiono klienta sieciowego.

OpenSRP i Android FHIR SDK: upstream Apache-2.0; FHIR Core wymaga API 26, zgodnie z obecnym minSdk aplikacji. To nie jest potwierdzenie zgodności wszystkich artefaktów. Remote storage OpenSRP wymaga odrębnej konfiguracji HAPI FHIR i Keycloak. Przed wprowadzeniem SDK: wybrać konkretny stabilny artefakt, sprawdzić JVM 17, AGP/Kotlin, transitive licenses, wersje HAPI, Room i zależności kryptograficzne; wykonać izolowany build oraz test API 26. Nie podłączać zdalnej synchronizacji danych medycznych domyślnie.

FHIR searchset: rozróżniać lokalną liczbę wpisów i deklarowaną przez pakiet liczbę dopasowań. Zwracać wyłącznie flagę następnej strony bez adresu URL, nie wykonywać pobierania.

15 nowych przypadków JVM i 2 testy Compose. Wymagają CI. Pełny SDK, kliniczna walidacja FHIR oraz dostęp GDHCN nadal nie zostały wdrożone.
