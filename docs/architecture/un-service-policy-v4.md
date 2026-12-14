<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Usługi międzynarodowe — etap 4

GovStack: https://specs.govstack.global/information-mediator/mediator-development/8-service-apis . Information Mediator opisuje katalog usług i specyfikacje OpenAPI. Dodano ograniczony lokalny podgląd publicznego dokumentu OpenAPI JSON 3.0/3.1, liczący deklarowane ścieżki i operacje, wraz z systemowym wyborem pliku. To nie jest klient Information Mediator, pełna walidacja OpenAPI ani uruchamianie operacji. Brak rozwiązywania $ref, przekazywania dokumentu do sieci i wykonywania żądań. Limit 250 000 bajtów. W przyszłości sprawdzić konkretną wersję kontraktu i uprawniony sandbox operatora.

Inji: https://github.com/inji/vc-verifier (MPL-2.0). README dokumentuje artefakt Android AAR io.mosip:vc-verifier-aar; numer wersji trzeba ustalić w Maven Central i przypiąć. Instrukcje upstream wymieniają wykluczenia bibliotek kryptografii i JSON-LD dla konfliktów klas. Obecny mObywatel używa bcpkix-jdk18on 1.86 oraz wyklucza starszą rodzinę jdk15to18; DSS/PAdES zależą od kompatybilnego zestawu. NIE przenosić globalnych wykluczeń upstream automatycznie. Sprawdzić POM konkretnej wersji, drzewo zależności i testy PAdES; koordynować z PR #882. Oddzielić poprawność kryptograficzną od zaufania do wystawcy. Nie dodano zależności i nie zmieniono istniejącego portfela. UN Digital ID i GDHCN nadal wymagają formalnego dostępu.

10 nowych testów JVM i 2 testy Compose; wymagają CI. GENIE pozostaje demonstracją lokalną.
