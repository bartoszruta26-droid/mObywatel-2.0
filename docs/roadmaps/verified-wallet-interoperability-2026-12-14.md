<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->
# Interoperacyjność portfela zweryfikowanych poświadczeń — 2026-12-14

Baza analizy: `5033552d7b6589c898b29f266d8c0ca4ec9de55a`. Zakres: wyłącznie weryfikacja poświadczeń wydanych przez niezależnych uprawnionych wystawców oraz testy na jawnie syntetycznych danych. Nie jest to integracja wykonawcza ani uznanie prawne. Nie zmienia wyglądu dokumentów ani nie nadaje lokalnym oświadczeniom statusu urzędowego.

Źródła do audytu: [EUDI Wallet UI](https://github.com/eu-digital-identity-wallet/eudi-app-android-wallet-ui) (GitHub wskazuje EUPL-1.2), [Multipaz SDK](https://github.com/openwallet-foundation/multipaz) (GitHub wskazuje Apache-2.0). Przed importem trzeba przypiąć SHA, przeczytać licencje plików i audytować zależności. Nie zakłada się zgodności SDK ani istniejących API.

## Kolejka szeregowa B (10 zadań, wszystkie oczekują na wdrożenie)

| ID | Zadanie | Kryterium odbioru |
| --- | --- | --- |
| B01 | Inwentaryzacja istniejących klas poświadczeń | Mapa plików i testów z przypiętym SHA |
| B02 | Audyt źródeł EUDI | Konkretne wersje i licencje |
| B03 | Audyt źródeł Multipaz | Konkretne wersje i licencje |
| B04 | Macierz zgodności Gradle, Kotlin, Android API | Raport bez dodawania niezweryfikowanych zależności |
| B05 | Model zaufania wystawcy | Domyślna odmowa przy braku zaufania |
| B06 | Kontrakt wyniku weryfikacji | Rozróżnienie niezweryfikowanego, błędnego, wygasłego i poprawnego poświadczenia |
| B07 | Izolowane dane syntetyczne | Brak rzeczywistych dokumentów, danych osobowych i znaków urzędowych |
| B08 | Testy negatywne | Odrzucenie zmienionej treści, nieznanego wystawcy i niepoprawnego podpisu |
| B09 | Prywatność | Zgoda na ujawnianie danych; brak danych poświadczenia w logach |
| B10 | Odbiór | Testy CI na dokładnym SHA, bez twierdzenia o certyfikacji produkcyjnej |

## Granice
Nie tworzyć ani nie modyfikować dokumentów w celu pozorowania poświadczeń urzędowych. Samodzielne oświadczenia pozostają jednoznacznie odrębne od zweryfikowanych poświadczeń. Żadne klucze testowe nie mają zaufania produkcyjnego. Nie wykonywać prezentacji zewnętrznej bez wyraźnej zgody posiadacza. Nie zgłaszać wdrożenia, certyfikacji ani wyniku testów bez dowodu.
