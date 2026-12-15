<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# WHO / FHIR — etap 3

Wpis „Klasyfikacje WHO i FHIR” w kategorii Zdrowie i trasa nawigacji do HealthReferenceEntry. Dwa systemowe pickery dla pakietów FHIR i własnego schematu metadanych klasyfikacji, odczyt na Dispatchers.IO. Limity 500 000 i 4096 bajtów, ścisły UTF-8, zamykanie strumienia, rozróżnienie błędów, czyszczenie podglądu i blokada ponownego wyboru podczas odczytu. Surowe treści nie są zapisywane, przekazywane do AI, wysyłane przez aplikację ani logowane przez nowy moduł; dostawca dokumentu może korzystać z sieci. Wynik FHIR to liczniki, nie pełna walidacja lub diagnoza. Brak zapisu do archiwum medycznego. Dodano 10 przypadków JUnit. Nie dodano SDK FHIR ani API WHO. Zmiana MainActivity ograniczona do dwóch wpisów; skoordynować z #897 i #899.
