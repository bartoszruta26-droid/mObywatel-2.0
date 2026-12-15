<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# WHO / FHIR — etap 2

- Lokalny kodek JSON metadanych ICD-11 i ICF, z wersją schematu oraz zachowaniem oryginalnej etykiety, bez deklarowania autentyczności etykiety.
- Osobny ograniczony podgląd FHIR R4 dla kolekcji i wyników wyszukiwania. Wyklucza dokumenty, wiadomości i transakcje, rozróżnia błędy struktury i limity. Wynik zawiera tylko liczniki zasobów.
- Panel Compose wyświetla odsyłacze WHO/FHIR, metadane klasyfikacji oraz status podglądu. Przyjmuje callback wyboru pliku, ale nie jest jeszcze połączony z pickerem ani nawigacją. Nie przechowuje surowego pliku w stanie UI.
- 17 nowych przypadków JUnit. Nie dodano bibliotek FHIR SDK, nie wykonuje się pełnej walidacji medycznej. Nie zapisuje się danych w istniejącym archiwum rodzinnym.
- Specyfikacja: https://hl7.org/fhir/R4/bundle.html . API ICD/ICF i dostęp do GDHCN wymagają odrębnych ustaleń.
