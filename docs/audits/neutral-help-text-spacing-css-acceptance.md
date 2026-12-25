<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->
# Neutralna Pomoc: odstępy tekstu i nawigacja klawiaturą

**Status: instrukcja odbioru; próba przeglądarkowa niewykonana.** Uruchom lokalną kopię [neutralnego przykładu](fixtures/neutral-help-accordion.html), nie aplikację ani stronę produkcyjną.

## Ustawienia próby

Zapisz nazwę i wersję przeglądarki oraz szerokość obszaru treści. Otwórz przykład z domyślną czcionką, a potem zastosuj wszystkie poniższe nadpisania jednocześnie, wyłącznie w tymczasowej kopii demonstracji. To próba [WCAG 2.2, 1.4.12](https://www.w3.org/WAI/WCAG22/Understanding/text-spacing.html), nie zalecenie zmiany domyślnego wyglądu.

```css
main, main * {
  line-height: 1.5 !important;
  letter-spacing: .12em !important;
  word-spacing: .16em !important;
}
main p {
  margin-block-end: 2em !important;
}
```

## Co sprawdzić

1. Naciśnij **Tab**, a następnie **Enter** na „Przejdź do tematów”. Pełna etykieta i obrys fokusu pozostają widoczne, nawet gdy tekst przechodzi do następnego wiersza.
2. Rozwiń każdy z dwóch tematów klawiszem **Enter** lub **Spacja**. Akapit nie znika i nie zasłania następnego tytułu. Zapisz oddzielnie, czy przeglądarka grupuje otwarte tematy; nie jest to warunek tej próby.
3. Przejdź do „Wróć na początek strony”, użyj **Shift+Tab** i wróć do odsyłacza. Sprawdź, czy odstępy nie ucięły etykiety lub obrysu żadnego z tych elementów.
4. Powtórz przy 320 pikselach CSS jako osobny profil, bez zmiany pozostałych parametrów. Zapisz wynik osobno dla każdej szerokości.

Wynik pozytywny oznacza brak utraty treści i działania kontrolek w **sprawdzonym profilu**. Sama lektura HTML/CSS nie potwierdza działania w przeglądarce, zgodności całej strony ani dostępności aplikacji.
