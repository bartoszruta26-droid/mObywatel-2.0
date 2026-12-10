<!--
SPDX-FileCopyrightText: 2026 bartoszruta26-droid
SPDX-License-Identifier: CC0-1.0
-->

# Ręczna kontynuacja AI: anulowanie szkicu i limit odpowiedzi

**10 grudnia 2026, 06:36:33 Europe/Warsaw. Stan: `implemented_on_branch_pending_main`.**
Dwie kolejne poprawki zapisano na istniejącej gałęzi
[`fix/ai-model-repairs-20261210`](https://github.com/bartoszruta26-droid/mObywatel-2.0/tree/fix/ai-model-repairs-20261210).
Punktem wyjścia był `fd34c1ab705a374aa52e8966897c7bfec46eaa07` z poprzednim
[raportem integracji](ai-model-continuation-2026-12-10.md). Nie powtarzano tamtych napraw.

## Anulowanie przygotowania szkicu

**Ustalenie: `DOCUMENT_DRAFT_CANCELLATION_BOUNDARIES`; właściciel: MASTER-03-02.**
`DocumentDraftAssistantWorkflow` nie sprawdzał jawnie aktywności korutyny między
synchronicznymi etapami. Callback postępu mógł anulować żądanie i wrócić bez wyjątku,
po czym kod nadal uruchamiał dostawcę albo parser. Anulowanie podczas `VALIDATING`
po zakończeniu prawidłowego strumienia mogło zakończyć się zwróceniem `Success`.

[Poprawka `9011fb817453f99c726b074fc04720e3f4f100b6`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/9011fb817453f99c726b074fc04720e3f4f100b6)
sprawdza anulowanie przy wejściu, wokół etapu `GENERATING`, przy odbiorze i zakończeniu
strumienia, po `VALIDATING` oraz przed zwróceniem szkicu. Jeżeli generowanie nie zostało
jeszcze rozpoczęte, workflow nie wywołuje `provider.cancel` dla nieuruchomionego żądania.
Po rozpoczęciu dostawca otrzymuje anulowanie, a wyjątek anulowania jest przekazywany dalej.

Cztery nowe regresje obejmują anulowany kontekst początkowy, anulowanie w `GENERATING`,
anulowanie w `VALIDATING` i anulowanie przez synchroniczny parser. Test walidacji używa
zwykłego, kooperatywnego strumienia, który wcześniej poprawnie się zakończył.

Naprawa dotyczy istniejącego komponentu domenowego. Nie oznacza podłączenia generowania
szkiców do ekranu rozmowy ani kompletnego odbioru MASTER-03-02.

## Znacznik STOP przy granicy odpowiedzi

**Ustalenie: `LLM_STOP_OUTPUT_LIMIT_ACCOUNTING`; właściciel: MASTER-01-01.**
`LlamaStreamText` sprawdzał limit przed odrzuceniem znacznika STOP i tekstu za nim.
Po opublikowaniu dokładnie 65 536 jednostek UTF-16 kolejny fragment `<END>ignored`
powodował `RESOURCE_EXHAUSTED`, mimo że cała widoczna odpowiedź mieściła się w limicie.
To samo dotyczyło znacznika rozdzielonego między fragmenty.

[Poprawka `a5918a0360cf3a87aec262e2bcac9d81e4e717b5`](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/a5918a0360cf3a87aec262e2bcac9d81e4e717b5)
określa `MAX_OUTPUT_UTF16` jako limit publikowanego tekstu. Obie ścieżki zwracania
tekstu sprawdzają ten limit po rozpoznaniu STOP i zatrzymaniu jego możliwego prefiksu.
Wstrzymany prefiks zostaje policzony, gdy staje się zwykłym tekstem przy niedopasowaniu
albo końcu strumienia. STOP nie pozwala ukryć rzeczywistego nadmiaru widocznego tekstu.

Cztery nowe metody obejmują STOP w jednym lub kilku fragmentach, dokładny limit przy
EOS i `LENGTH`, rzeczywiste przekroczenie limitu oraz za duży pojedynczy fragment.
Zachowano surowe dekodowanie UTF-8, wcześniejszą poprawkę niepełnego znaku przy `LENGTH`,
ochronę par surogatów i limit 16 384 bajtów pojedynczego fragmentu.

## Dowody weryfikacji

| Zestaw JVM | Przed poprawką | Po poprawce | Nowe metody | Pliki produkcyjne | Czas JUnit po poprawce |
|---|---|---|---:|---:|---:|
| `DocumentDraftAssistantWorkflowTest` | 20 testów, 4 błędy nowych regresji | 20/20 | 4 | 5 | 0,190 s |
| `LlamaCppProviderTest` | 23 testy, 2 błędy nowych regresji | 23/23 | 4 | 18 | 0,292 s |

Łącznie **43 zaliczone testy w dwóch odrębnych, celowanych przebiegach**, w tym osiem
nowych metod regresyjnych. Kotlin 2.2.21, JUnit 4.13.2, coroutines 1.9.0, JVM target 17.
Testy LLM korzystają z atrapy mostu natywnego. Nie wykonywano ponownie całego wcześniejszego
zestawu 105 testów ani nowej instrumentacji Androida, emulatora czy natywnej inferencji.
Niezależny przegląd poprawki STOP oraz przegląd granic anulowania nie wykazały pozostałego
konkretnego błędu w zmienionym zakresie. `git diff --check` przechodzi.

Logi tymczasowe i dokładne polecenia znajdują się w `jvm-validation/runs/`:
szkic przed/po: `mobywatel-manual-_czq1v89` / `mobywatel-manual-erj3f_g6`;
LLM przed/po: `mobywatel-manual-cub0yc8g` / `mobywatel-manual-_ss3e16z`.
Sprawdzone bloby oraz zakresy kompilacji zapisano w `progress.aiManualRepairContinuation`.

## Pochodzenie i dalsza praca

API GitHub potwierdziło oba zapisane commity, ich rodziców i drzewa. Commit szkicu ma
rodzica `fd34c1a…` i drzewo `92a34a22523419b844ae6be501d6b810f68af1d6`; commit limitu
ma rodzica `9011fb8…` i końcowe drzewo kodu `fb850f174bda0ce12fe7136f3b0fbb489386e21c`.
To samo końcowe drzewo ma lokalny commit `701579ccedcdf038d2fa1e9e5c9af67e9f0d7670`.

Main pozostawał na `00248dddb06bc6b2809d6d18cc2a39027705c662`. Dla gałęzi napraw
API Actions zwróciło zero przebiegów. Nie zmieniano harmonogramu, źródeł #398/#399,
main ani APK. Wcześniejsze dowody 105/105, 61/61, 79/79 oraz CI i APK po #397 pozostają
przypisane do swoich wersji. MASTER zachowują 35 otwartych pozycji i jedną ukończoną.

Następny przebieg powinien odczytać bieżącą głowę tej gałęzi i aktualną roadmapę.
Pozostają produkcyjny katalog i dowody zaufania, podłączenie LLM do rozmowy i przepływu
szkicu oraz odrębne uzgodnienie istniejących PR i odbiór integracji do main.
