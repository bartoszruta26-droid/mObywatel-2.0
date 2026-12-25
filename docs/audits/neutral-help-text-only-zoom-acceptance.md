<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Neutralna Pomoc: powiększenie tylko tekstu w Firefox

Próba dotyczy wyłącznie [samodzielnej makiety](fixtures/neutral-help-accordion.html)
w komputerowej wersji Firefox. Nie zmieniaj domyślnej czcionki profilu,
odstępów ani szerokości okna. To osobna próba od [zwężania
widoku](neutral-help-reflow-acceptance.md) i od [zmiany domyślnej
czcionki](neutral-help-default-font-size-acceptance.md).

1. Otwórz lokalną makietę w profilu testowym. Zapisz wersję przeglądarki,
   szerokość widoku i początkowy poziom powiększenia. Przy 100% przejdź
   Tabem do odsyłacza „Przejdź do tematów”, aktywuj go, a następnie
   sprawdź działanie tytułów A i B.
2. W menu **Widok → Powiększenie** włącz powiększanie tylko tekstu
   (ang. **Zoom Text Only**) i ustaw np. 200%. Zapisz faktyczną wartość.
   Jeżeli tej opcji nie ma, zapisz „nie sprawdzono”; zwykłe powiększenie
   strony nie zastępuje tej próby.
3. Ponów nawigację Tab i Shift+Tab. Otwórz oba tematy po kolei; sprawdź,
   czy tytuły i tekst otwartego tematu są czytelne bez ucięcia, element
   z fokusem pozostaje widoczny, a „Wróć na początek strony” nadal
   prowadzi do początku. Oceniaj miejsce przewinięcia i położenie
   fokusu osobno: zmiana położenia widoku nie potwierdza fokusu.
4. Zanotuj osobno ewentualne ucięcie i niedostępną kontrolkę. Przywróć
   poziom powiększenia oraz poprzedni stan opcji powiększania samego
   tekstu albo zamknij profil testowy.

Źródło ustawienia: [Pomoc Mozilla: rozmiar tekstu i powiększenie](https://support.mozilla.org/en-US/kb/font-size-and-zoom-increase-size-of-web-pages).
Sprawdzono strukturę źródłową makiety i odsyłacze w instrukcji. Przebiegu
w oknie Firefox nie wykonano. Instrukcja nie dotyczy aplikacji.
