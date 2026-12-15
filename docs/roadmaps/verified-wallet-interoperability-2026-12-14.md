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

## Przypięte źródła i zgodność (rozpoznanie statyczne)

- EUDI UI: [0f7e3b3db1918aa6bd04a24acd34faf4f4b92f99](https://github.com/eu-digital-identity-wallet/eudi-app-android-wallet-ui/commit/0f7e3b3db1918aa6bd04a24acd34faf4f4b92f99), katalog `gradle/libs.versions.toml`: Kotlin 2.4.21, AGP 9.5.3, Wallet Core 1.0.0.
- Multipaz: [bfaef6d8de13bde56cc862c46685de75b44988fb](https://github.com/openwallet-foundation/multipaz/commit/bfaef6d8de13bde56cc862c46685de75b44988fb), katalog `gradle/libs.versions.toml`: Kotlin 2.4.21, AGP 8.13.2, minSdk 26, compileSdk 37, targetSdk 36.
- mObywatel (baza analizy): `obywatel-android/build.gradle.kts` deklaruje AGP 9.1.1 oraz wtyczkę Compose 2.2.10; `app/build.gradle.kts` deklaruje minSdk 26, compileSdk 37 i targetSdk 35.
- Istniejący `OwdCredentialVerifier.kt` używa odrębnie zaufanych kluczy wystawców; klucz dostarczony przez poświadczenie nie jest kotwicą zaufania. Nie jest to dowód zgodności z EUDI ani Multipaz.

Wniosek: zgodność binarna, zależności przechodnie, licencje plików i wynik kompilacji pozostają niepotwierdzone. Nie zmieniono Gradle ani nie importowano kodu. B01–B04 mają częściowe wyniki rozpoznania; żadna z pozycji nie jest uznana za gotową do wdrożenia. Dalszy audyt ma dotyczyć wyłącznie weryfikacji prawdziwych poświadczeń i jednoznacznie syntetycznych testów.

## Odczyt licencji źródłowych (B02–B03)

- [EUDI LICENSE.txt](https://github.com/eu-digital-identity-wallet/eudi-app-android-wallet-ui/blob/0f7e3b3db1918aa6bd04a24acd34faf4f4b92f99/LICENSE.txt): potwierdzono EUPL-1.2.
- [EUDI NOTICE.txt](https://github.com/eu-digital-identity-wallet/eudi-app-android-wallet-ui/blob/0f7e3b3db1918aa6bd04a24acd34faf4f4b92f99/NOTICE.txt): wskazuje prawa autorskie Komisji Europejskiej oraz pliki pochodzące z google/identity-credential na Apache-2.0, z modyfikacjami EUPL-1.2. Zachować informacje o pochodzeniu oraz właściwe noty.
- [Multipaz LICENSE](https://github.com/openwallet-foundation/multipaz/blob/bfaef6d8de13bde56cc862c46685de75b44988fb/LICENSE): potwierdzono Apache-2.0.

Kryterium dopuszczenia: dla każdego rzeczywiście wybranego artefaktu lub pliku zapisać rewizję, ścieżkę, licencję, atrybucję, zakres modyfikacji i zależności przechodnie; sprawdzić warunki dystrybucji przed importem. Odczyt licencji głównych nie zastępuje audytu poszczególnych plików. Nie dołączono żadnego kodu ani materiałów graficznych. Wyłącznie weryfikacja poświadczeń pozostaje celem integracji.

## Stan odbioru — 2026-12-14

- B05/B07/B08: dodano syntetyczne testy odmowy przy braku zaufania, nieprawidłowym czasie i pustych identyfikatorach. Nie potwierdzono jeszcze kompletności testów podpisu ani interoperacyjności SDK.
- B09: diagnostyka walidacji schematu nie zwraca nazw nieznanych pól ani identyfikatorów schematu; test regresyjny jest zapisany. Zgoda na ujawnienie danych pozostaje osobnym wymaganiem.
- B10: rewizja `845ad0169d472a9669acb57bbbb162410d2e6258` zaliczyła [REUSE](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49375124134) i [kompilację](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49375124135). [GUI](https://github.com/bartoszruta26-droid/mObywatel-2.0/actions/runs/49375124107) niezaliczone: test blokady usuwania aktywnego modelu. Poprawka wspólnego ekranu przeszła GUI w niezależnym [PR #883](https://github.com/bartoszruta26-droid/mObywatel-2.0/pull/883) na `433b4945557a61fef7f66ba290bf2f2086fd79ad`; nie jest jeszcze częścią tej gałęzi. Wymagany odbiór po integracji. Brak certyfikacji produkcyjnej.
