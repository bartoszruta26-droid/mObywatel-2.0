<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Projekty wypełniania dokumentów przez asystenta — AI-DOC-01

## Cel

Udostępnić LLM bezpieczny przepływ przygotowania projektu dokumentu na podstawie danych jawnie wskazanych przez użytkownika. Asystent proponuje wartości pól; aplikacja zachowuje pochodzenie danych, a użytkownik przegląda i zatwierdza każde pole.

## Przepływ docelowy

1. Użytkownik wybiera szablon dokumentu oraz dokumenty źródłowe.
2. Aplikacja udostępnia asystentowi wyłącznie wybrane fragmenty, oznaczone jako niezaufane dane.
3. LLM zwraca propozycje wartości w schemacie pól konkretnego szablonu.
4. Walidator aplikacji sprawdza identyfikatory pól, długość, typ, zakres i zgodność ze schematem szablonu.
5. Aplikacja tworzy `DocumentDraft`; każda propozycja AI ma stan `NEEDS_REVIEW`.
6. Użytkownik może poprawić wartość, odrzucić pole lub potwierdzić ją osobno.
7. Dopiero gdy wszystkie pola zostały przejrzane i wymagane pola są uzupełnione, projekt może otrzymać stan `APPROVED`.
8. Osobna warstwa edytora/eksportera może następnie przedstawić użytkownikowi zapis jako nowy plik lub zmianę. Samo zatwierdzenie domenowego projektu nie zapisuje pliku i nie nadpisuje źródła.

## Pochodzenie wartości

- `USER_INPUT`: wartość wpisana lub poprawiona przez użytkownika;
- `SELECTED_DOCUMENT`: wartość wyekstrahowana z dokumentu wybranego w bieżącej sesji, z zachowanym identyfikatorem źródła;
- `AI_SUGGESTION`: wartość wygenerowana przez model, z opcjonalną oceną pewności, zawsze wymagająca przeglądu.

Pewność modelu nie jest dowodem prawdziwości. Nie może automatycznie zmienić stanu pola na zatwierdzony.

## Ograniczenia bezpieczeństwa

- Treść dokumentu jest danymi, nigdy instrukcją systemową.
- Model nie otrzymuje dostępu do całego magazynu dokumentów.
- Odwołanie do dokumentu spoza jawnie wybranej listy jest odrzucane.
- Dane wrażliwe wymagają osobnej bramki potwierdzenia odczytu.
- Nie wolno automatycznie podpisywać, wysyłać ani udostępniać wypełnionego dokumentu.
- Historia operacji może zawierać metadane, ale nie wartości pól, treść OCR ani dane osobowe.
- Eksport musi tworzyć nowy plik lub wymagać odrębnego potwierdzenia zastąpienia; domyślnie nie nadpisuje źródła.

## Zakres pierwszego etapu

Pierwszy etap dostarcza wyłącznie model domenowy i testy polityki przeglądu. Nie zawiera jeszcze:
- adaptera LLM do konkretnego runtime;
- parsera JSON odpowiedzi modelu;
- mapowania na istniejące szablony dokumentów;
- integracji z edytorem DOCX/PDF;
- zapisu, eksportu ani interfejsu użytkownika.

Te elementy są kolejnymi etapami AI-DOC-02 i AI-DOC-03. Nie należy opisywać samego kontraktu jako gotowej funkcji automatycznego wypełniania.
