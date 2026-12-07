<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Profile głosowe, klonowanie i adaptacja mówcy

## Cel

Umożliwić tworzenie lokalnych profili głosowych na podstawie próbek nagrań, a następnie syntezę tekstu z zachowaniem cech konkretnego, uprawnionego mówcy. Funkcja współpracuje z klasyfikatorem gatunku tekstu i planem prozodii: profil określa tożsamość barwy głosu, natomiast gatunek i styl określają sposób wykonania.

## Rozróżniane tryby techniczne

1. **Zero-shot reference** – model generuje mowę na podstawie próbki referencyjnej bez trenowania nowych wag. Wymaga modelu, który jawnie obsługuje conditioning próbką mówcy.
2. **Speaker embedding** – z nagrań wyznaczany jest wektor cech mówcy; embedding jest przechowywany lokalnie w postaci zaszyfrowanej i przekazywany do zgodnego modelu.
3. **Adaptacja parametryczna** – dostrojenie wybranych warstw lub adapterów na próbkach mówcy, jeśli licencja i architektura modelu na to pozwalają.
4. **Pełne dostrajanie** – kosztowniejszy wariant wymagający danych, zasobów obliczeniowych, walidacji i kontroli pochodzenia wag.

To odrębne mechanizmy. Samo dodanie profilu i próbek nie oznacza, że wybrany model TTS umie klonować głos.

## Ograniczenie obecnego kandydata TTS

Polski Matcha-TTS-PL jest kandydatem do syntezy polskiej mowy z kontrolą wybranych parametrów stylu. Nie należy zakładać, że obsługuje referencyjne klonowanie głosu lub speaker embeddings. Przed wyborem backendu klonowania trzeba sprawdzić grafy ONNX, wejścia/wyjścia, liczbę mówców, sposób kondycjonowania i licencję.

Należy utrzymywać rozdzielone adaptery syntezy i prozodii, ekstrakcji cech mówcy, conditioning/adaptacji mówcy oraz ewentualnej konwersji głosu. Nie wolno dopisywać fikcyjnego wejścia speaker_id do grafu, który go nie obsługuje.

## Wymagania dotyczące nagrań

Aplikacja powinna prowadzić użytkownika przez nagranie kontrolne i ocenę jakości:
- ciche pomieszczenie, stała odległość mikrofonu, bez muzyki i pogłosu;
- preferowane bezstratne PCM WAV jako materiał źródłowy, jeśli urządzenie to umożliwia;
- zachowanie oryginału i metadanych częstotliwości próbkowania, kanałów i czasu;
- sprawdzenie przesterowania, szumu, ciszy, clippingu i zbyt niskiego poziomu;
- próbki z naturalną intonacją, pytaniami, zdaniami oznajmującymi i różnorodnymi głoskami języka polskiego;
- kontrola, czy próbka nie zawiera wielu mówców ani podkładu muzycznego.

Minimalna długość, liczba próbek i format wejściowy muszą wynikać z wymagań konkretnego modelu, nie z arbitralnej stałej aplikacji.

## Zgoda, pochodzenie i bezpieczeństwo

Profil może być używany wyłącznie po potwierdzeniu uprawnienia do wykorzystania głosu. Wymagane są:
- jawne potwierdzenie tożsamości/uprawnienia przez osobę dostarczającą głos;
- zakres zgody (np. synteza osobista, adaptacja, użycie komercyjne, eksport profilu, demonstracja publiczna);
- data udzielenia i opcjonalna data wygaśnięcia;
- możliwość cofnięcia zgody i blokada dalszego użycia;
- lokalny rejestr źródła próbek i wersji modelu;
- brak domyślnego przesyłania nagrań, embeddingów lub tekstów do usług zewnętrznych;
- szyfrowanie próbek i embeddingów w pamięci aplikacji oraz kontrola dostępu;
- usuwanie profilu, próbek i artefaktów adaptacji zgodnie z polityką retencji i żądaniem osoby uprawnionej.

Zgoda na syntezę osobistą nie oznacza automatycznie zgody na użycie komercyjne, eksport ani publiczną demonstrację. Każdy zakres jest odrębny.

## Architektura domenowa

TtsVoiceProfile.kt definiuje tryby adaptacji, status zgody i zakresy użycia, metadane lokalnej próbki, profil mówcy i odwołanie do zaszyfrowanego embeddingu oraz walidację zgody, terminu, zakresu i jakości próbek.

Warstwa domenowa przechowuje wyłącznie odwołania i metadane. Surowe audio oraz embeddingi powinny być przechowywane w zaszyfrowanym, prywatnym magazynie aplikacji. Adresy HTTP/HTTPS nie są dopuszczalne jako źródła próbek.

## Integracja z gatunkiem i prozodią

Kolejność przetwarzania:
1. rozpoznanie gatunku i rejestru tekstu;
2. wybór sposobu wykonania i planu prozodii;
3. wybór zatwierdzonego profilu mówcy;
4. sprawdzenie zgodności możliwości modelu z wymaganym stylem i trybem adaptacji;
5. synteza lokalna;
6. odtworzenie segmentów z pauzami.

Tożsamość mówcy i emocjonalny sposób wykonania są różnymi osiami. Profil głosu nie powinien automatycznie narzucać emocji ani gatunku.

## Plan dalszej implementacji

1. Zbadać modele open-source obsługujące polski TTS i referencyjne klonowanie mówcy; zweryfikować ONNX, Android API 26, ABI, pamięć, opóźnienie i licencję.
2. Wybrać ekstraktor speaker embeddings i model syntezy, które są ze sobą kompatybilne.
3. Dodać ekran rejestracji głosu, zgodę, nagrywanie próbek, ocenę jakości i zarządzanie profilami.
4. Dodać szyfrowany magazyn próbek i embeddingów oraz usuwanie danych.
5. Zaimplementować adapter modelu i testy na głosie, do którego użytkownik ma uprawnienie.
6. Wykonać testy odsłuchowe: podobieństwo mówcy, naturalność, zrozumiałość polskiej wymowy, stabilność prozodii, WER, TTFA, RTF i RAM.
7. Rozważyć adaptację na urządzeniu lub stację roboczą; nie obiecywać pełnego dostrajania na każdym telefonie.

## Stan implementacji

Wersja domenowa profili i walidacji zgody jest szkieletem kontraktu. Nie ma jeszcze nagrywania, ekstrakcji embeddingów, modelu klonującego, treningu, syntezy referencyjnej ani interfejsu użytkownika. Te elementy wymagają wyboru i sprawdzenia kompatybilnego modelu.
