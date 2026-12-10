<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Cofnięcie potwierdzenia pola szkicu — 10 grudnia 2026

**Zadanie:** MASTER-03-02. **Status:** zaimplementowano na gałęzi; nie scalono do main.

## Przyczyna i zakres

Model `DocumentDraft` miał `confirmField` i `updateFieldValue`, ale nie miał operacji cofnięcia samego potwierdzenia. Użytkownik mógł wymusić ponowny przegląd jedynie przez zmianę wartości, co zastępowało pochodzenie propozycji AI / wybranego dokumentu metadanymi wpisu użytkownika. Dodano `DocumentDraft.unconfirmField(fieldId)`, które zmienia wyłącznie `review` z `USER_CONFIRMED` na `NEEDS_REVIEW`. Nieznane identyfikatory są odrzucane, a zatwierdzony dokument pozostaje niezmienny. Wywołanie na już niepotwierdzonym polu zwraca dotychczasowy obiekt. Ekran `AssistantDocumentDraftReviewPanel` pokazuje akcję „Cofnij potwierdzenie” dla potwierdzonych pól w szkicu, korzystając z istniejącego właściciela stanu `onDraftChanged`.

## Dowody

- **Kod:** [3d5f533](https://github.com/bartoszruta26-droid/mObywatel-2.0/commit/3d5f533afcc5f2d9a252ee3148322faa96968354).
- **Weryfikacja lokalna JVM:** 12/12 scenariuszy bezpośrednio na `DocumentDraft`; 6/6 nowych testów `DocumentDraftUnconfirmTest`. Testy uruchomiono lokalnym `kotlinc` z lekkim zamiennikiem API `org.junit`; nie wykonywano Gradle ani Android CI. Przed zmianą kompilacja scenariuszy nie powiodła się na braku `unconfirmField`.
- **Interfejs:** przegląd statyczny w `AssistantDocumentDraftReviewPanel.kt`. Nie przeprowadzono kompilacji ani testów Compose/Android dla nowej gałęzi.
- **Reguły:** po cofnięciu zatwierdzenie całego szkicu znów wymaga potwierdzenia pola; zachowane są źródło dokumentu, wartość, ocena AI, pozostałe pola i wynik ręcznej korekty.

## Kolejny krok

Dokończyć `MASTER-03-02` (przepływ dokumentu analiza → szkic → przegląd → zatwierdzenie i zapis). Scalenie kumulatywnej gałęzi wymaga osobnego przeglądu i wymaganych kontroli dokładnego SHA. Nie oznaczać całego modułu jako ukończonego, nie deklarować nowego APK.
