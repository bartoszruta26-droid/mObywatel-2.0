<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# ICF — lokalny opis funkcjonowania (tor medyczny)

Źródło klasyfikacji: https://www.who.int/classifications/international-classification-of-functioning-disability-and-health

Pierwszy etap obejmuje wyłącznie model notatki roboczej. Rozpoznajemy postać kategorii b/s/d/e o 3–5 cyfrach; nie potwierdzamy istnienia kategorii w konkretnej wersji ICF. Nie importujemy klasyfikacji ani tłumaczeń bez sprawdzenia warunków licencji. Kody rozdziałów oraz zapisy łączące kategorię z kwalifikatorem nie są obsługiwane przez ten parser. Notatka o kwalifikatorze jest ręcznym tekstem, nie obliczeniem ani walidacją kliniczną.

Źródło obserwacji (obserwacja bezpośrednia, samoopis, przegląd dokumentacji) pozostaje osobne. Moduł nie nadaje stopnia niepełnosprawności, nie ustala świadczeń ani nie wystawia orzeczeń. Dane wejściowe mają jawne limity; błędy nie zawierają treści notatek. Nie ma jeszcze interfejsu, trwałego zapisu, połączenia z kartoteką ani eksportu.

## Kolejne etapy i warunki odbioru

1. Katalog ICF: zatwierdzona wersja i licencja, walidacja rzeczywistej kategorii i kwalifikatorów właściwych dla komponentu.
2. Edytor notatki: rozdzielenie obserwacji od wniosków, jawny stan projektu i przegląd przez uprawnionego specjalistę.
3. Kartoteka: lokalny szyfrowany magazyn, identyfikator pacjenta izolowany od innych kartotek, kontrola dostępu i rejestr zmian bez treści medycznej w logach.
4. Dokumenty orzecznicze: osobno autentyczne otrzymane decyzje oraz własne materiały przygotowawcze; brak automatycznego wydawania orzeczeń.
5. Nextcloud Patient: ustalenie faktycznej aplikacji, wersji i udokumentowanego API. Najpierw testy lokalne i syntetyczne. Dopiero po potwierdzeniu uprawnień, podstawy przetwarzania i mapowania pól możliwa synchronizacja po wyraźnym działaniu użytkownika.
6. Konflikty i usuwanie: brak cichego nadpisania, testy odzyskiwania i odwołania dostępu.
7. Testy odbiorowe i ocena kliniczna przed użyciem z danymi rzeczywistymi.

Nie jest to kompletna implementacja ICF ani system wspomagania decyzji klinicznych. Testy tej zmiany dotyczą struktury, nie trafności oceny funkcjonalnej.
