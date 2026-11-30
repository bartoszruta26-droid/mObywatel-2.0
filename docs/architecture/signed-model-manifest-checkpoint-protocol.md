// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2

# Protokół podpisanego checkpointu świeżości manifestu AI

## Zakres

Ten etap dodaje wyłącznie weryfikator kryptograficzny krótkotrwałej odpowiedzi checkpointu. Nie implementuje klienta HTTP, usługi wydawniczej, trwałej kotwicy monotonicznej ani provisionowania klucza głównego. Weryfikator nie może być przedstawiany jako kompletna ochrona anti-rollback.

## Przebieg żądania

1. Klient generuje kryptograficznie losowy nonce o długości co najmniej 32 znaków z alfabetu URL-safe. Nonce musi być nowy dla każdego żądania.
2. Klient przekazuje nonce do niezależnej usługi autorytetu wydawniczego.
3. Usługa zwraca checkpoint związany z aktualną rewizją i skrótem SHA-256 dokładnych bajtów manifestu, podpisany kluczem prywatnym odpowiadającym przypiętemu kluczowi głównemu.
4. Klient sprawdza podpis, dokładną składnię, zgodność nonce, okno ważności i dopuszczalną rozbieżność zegara.
5. Dopiero zweryfikowany `ModelManifestCheckpoint` może być przekazany do niezależnego, monotonicznego dostawcy `ModelManifestFreshnessAnchor`.

Nonce zapobiega ponownemu użyciu przechwyconej odpowiedzi w innym żądaniu. Nie zastępuje TLS, przypięcia klucza, kontroli monotoniczności ani bezpiecznego przechowywania checkpointu.

## Kanoniczny format podpisywanych bajtów

Kodowanie to ASCII, zakończenia linii LF, dokładnie siedem pól w podanej kolejności oraz końcowy LF. Wersja schematu 2 wymaga jawnego pola domeny `domain=ai-model-manifest-checkpoint`; domena jest częścią podpisywanych bajtów, a inna lub brakująca wartość powoduje odmowę. Podpis RSA/SHA-256 obejmuje wszystkie bajty, łącznie z końcowym LF.

```text
schemaVersion=2
domain=ai-model-manifest-checkpoint
revision=42
manifestSha256=<64 małe znaki hex>
nonce=<32..128 znaków A-Z a-z 0-9 _ ->
issuedAtEpochSeconds=1800000000
expiresAtEpochSeconds=1800000300
```

Nie wolno normalizować, przepisywać ani ponownie serializować treści przed weryfikacją podpisu. Weryfikator odrzuca inną kolejność, dodatkowe pola, brak lub podmianę domeny, starszą wersję schematu, CRLF, brak końcowego LF, wartości spoza zakresu, niekanoniczny skrót oraz podpis o nieprawidłowej długości.

## Polityka czasu

- Domyślny maksymalny okres ważności odpowiedzi: 300 sekund.
- Domyślna tolerancja różnicy zegara: 30 sekund.
- Usługa powinna wystawiać krótki okres ważności i aktualny checkpoint dla danego nonce.
- Czas urządzenia jest wejściem do weryfikacji i może być błędny. Weryfikacja czasu sama nie zapewnia zaufanego zegara; istotne wdrożenie musi określić źródło czasu i zachowanie przy jego braku lub cofnięciu.
- Dla operacji wysokiego ryzyka należy odświeżyć checkpoint online; nie należy traktować długo przechowywanej odpowiedzi jako aktualnej.

## Granice zaufania i wymagania przed produkcją

- Klucz publiczny autorytetu musi być dostarczony poza kanałem, którego wiarygodność ma potwierdzać; nie wolno pobierać go razem z checkpointem i ufać mu automatycznie.
- Rotacja klucza głównego wymaga osobnego, podpisanego i wersjonowanego protokołu rotacji oraz odzyskiwania.
- Dostawca `ModelManifestFreshnessAnchor` musi atomowo odrzucać niższą rewizję i konflikt skrótu dla tej samej rewizji, a także przechowywać stan poza domeną cofnięcia zwykłych danych aplikacji.
- Odpowiedź podpisana poprawnym kluczem może nadal być nieaktualna. Weryfikator wymaga nonce i krótkiego okna czasu, ale nie może samodzielnie dowieść, że serwer podał najwyższą istniejącą rewizję.
- Urządzenie zrootowane lub skompromitowany system operacyjny może podważyć lokalne przechowywanie i źródło czasu. Nie deklarujemy ochrony sprzętowej bez potwierdzonej implementacji i testów na konkretnych urządzeniach.

## Testy

Testy jednostkowe obejmują poprawny podpis i nonce, odpowiedź przechwyconą z innego żądania, podmianę lub brak domeny mimo poprawnego podpisu, odrzucenie starszej wersji schematu, wygaśnięcie, odpowiedź z przyszłości, nadmierny okres ważności, modyfikację bajtów, niekanoniczną kolejność, brak końcowego LF, błędne pola, słaby klucz RSA i podpis od nieuprawnionego klucza.

## Stan wdrożenia

Weryfikator jest elementem biblioteki aplikacji i nie jest jeszcze połączony z endpointem ani produkcyjnym kluczem root. Nie pobiera modeli, nie instaluje ich i nie zmienia aktywnego modelu.
