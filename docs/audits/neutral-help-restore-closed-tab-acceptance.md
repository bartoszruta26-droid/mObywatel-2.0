<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: nawigacja po przywróceniu zamkniętej karty

Użyj lokalnej [samodzielnej makiety](fixtures/neutral-help-accordion.html)
i pustej karty obok. Ta próba dotyczy funkcji przeglądarki „Przywróć
zamkniętą kartę”, nie przełączania otwartych kart, cofania, odświeżania
ani przywracania całej sesji.

1. W makiecie przejdź odsyłaczem **Przejdź do tematów**. Klawiszem Enter
   rozwiń **Rozmiar czcionki (temat A)**. Tabem przejdź do **Nawigacja
   klawiaturą (temat B)**, ale go nie rozwijaj. Zapisz adres z fragmentem
   `#tematy`, stan A i B oraz miejsce fokusu.
2. Zamknij tylko kartę makiety, pozostawiając okno z pustą kartą. Przywróć
   zamkniętą kartę funkcją przeglądarki. Jeśli funkcji nie ma albo nie
   przywraca stron lokalnych, oznacz próbę jako niewykonaną. Nie zastępuj
   jej ręcznym wpisaniem adresu.
3. Po przywróceniu, przed aktywacją jakiegokolwiek elementu, zapisz adres,
   stan obu tematów i miejsce fokusu, jeśli da się je ustalić. Jeżeli
   fokus jest w pasku przeglądarki, zanotuj to osobno. Sam podświetlony
   nagłówek `#tematy` nie oznacza aktywnego fokusu. Przeglądarka może
   przywrócić otwarty temat albo zacząć od zamkniętej makiety. Sam stan
   A po powrocie nie rozstrzyga o usterce.
4. Wróć do dokumentu zgodnie z obsługą przeglądarki. Sprawdź Tabem, że oba
   nagłówki tematów można osiągnąć bez klikania i że sam Tab ich nie
   otwiera. Po świadomym rozwinięciu B sprawdź, że jego treść jest czytelna.
   Na końcu aktywuj **Wróć na początek strony** i sprawdź cel `#poczatek`.

Zapisz nazwę i wersję przeglądarki, metodę przywrócenia oraz trzy obserwacje:
stan tematów, zachowanie adresu i kolejność fokusu po powrocie do dokumentu.
Nie utożsamiaj przywrócenia karty z testem zapisu preferencji.

Sprawdzono statycznie cele odsyłaczy, kolejność i domyślny stan tematów
oraz brak skryptu makiety. Nie przeprowadzono powyższej próby w przeglądarce
ani w aplikacji Android.
