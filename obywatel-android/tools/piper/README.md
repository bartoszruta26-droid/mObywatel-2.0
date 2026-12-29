# Utwórz szybki głos Piper

Android przygotowuje próbki i odtwarza gotowy głos offline. Komputer trenuje osobny model jednego mówcy. Nie da się wczytać wektora Chatterbox jako modelu Piper.

1. W Lektorze AI wybierz profil, do którego masz prawa, i wariant jakości. Low używa 16 kHz, Medium 22 050 Hz, High 22 050 Hz i większego dekodera. High może czytać wolniej.
2. Wyeksportuj pakiet do prywatnego katalogu. Zawiera przetworzone nagrania z profilu, opcjonalne zdania syntetyczne oraz identyfikator próbki. Plik nie jest szyfrowany. Zachowaj profil w aplikacji do instalacji.
3. Na komputerze z Linux, FFmpeg, Pythonem 3.11, kompilatorem C++, CMake i najlepiej GPU przygotuj środowisko zgodnie z [instrukcją Piper](https://github.com/OHF-Voice/piper1-gpl/blob/30dbae43de808be99772ec9b5563dde1b3cec483/docs/TRAINING.md).

```bash
git clone https://github.com/OHF-Voice/piper1-gpl.git
cd piper1-gpl
git checkout 30dbae43de808be99772ec9b5563dde1b3cec483
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -e '.[train]'
python -m pip install faster-whisper onnx
./build_monotonic_align.sh
python setup.py build_ext --inplace
```

W aktywnym środowisku przejdź do katalogu obywatel-android/tools/piper. Przygotuj lokalny wielojęzyczny model Whisper w formacie CTranslate2. Dodaj do katalogu nagrania oryginalne pliki WAV jednego mówcy podzielone na wypowiedzi po 0,5–21 sekund. Plik o tej samej nazwie z rozszerzeniem .txt w UTF-8 zastąpi automatyczną transkrypcję. Opcję --extra można pominąć. Dla High zaplanuj na pierwszą próbę dostrajania 2–4 godziny czystej naturalnej mowy. Syntetyczne zdania mogą przenosić błędy wymowy.

```bash
python piper_voice.py prepare praca --archive zadanie.zip --asr /modele/whisper-ct2 --extra nagrania
```

Sprawdź quality.json i odsłuchaj próbki. Kontrola wykrywa ciszę, przesterowanie i dokładne duplikaty. Popraw metadata.csv ręcznie, zachowując format plik.wav|tekst, małe litery i liczby zapisane słownie. Usuń błędne pary. Minimum techniczne dziesięciu fraz nie gwarantuje jakości.

```bash
python piper_voice.py train praca --checkpoint /modele/baza.ckpt --epochs 2000 --batch 4
```

Używaj tylko zaufanych, zgodnych wag treningowych z odpowiednią licencją, architekturą, alfabetem tekstowym NFD i częstotliwością. Zwykły plik ONNX ani model eSpeak nie jest taką bazą. Bez --checkpoint trening rozpoczyna się od zera. Dobierz liczbę epok na podstawie odsłuchu. Używaj nowego katalogu dla każdej próby. Po treningu program sprawdza ONNX i pakuje model z konfiguracją. Aby wyeksportować inny punkt tego samego treningu, wykonaj

```bash
python piper_voice.py export praca --checkpoint /modele/wybrany.ckpt
```

W aplikacji wyłącz udostępnianie głosu, wybierz ten sam profil i wskaż wygenerowany pakiet piper-high.zip (lub odpowiedni inny wariant). Instalator próbuje syntezy i aktywuje głos po weryfikacji. Przechowuj kopie pakietów przed zastąpieniem danego wariantu. Porównaj tę samą frazę w obu silnikach. RTF poniżej 1 oznacza generację szybszą od czasu trwania dźwięku. Podobieństwo wektorów jest orientacyjne.

Aby używać głosu poza aplikacją, świadomie włącz udostępnianie i wybierz silnik aplikacji w ustawieniach zamiany tekstu na mowę Androida. Inne aplikacje będą mogły generować mowę tym głosem. Sprawdź odczyt polskiego tekstu przez ponad trzy minuty i zatrzymanie odczytu. Wyłącz udostępnianie po teście.

Testy przygotowania danych wymagają FFmpeg i używają atrapy rozpoznawania mowy. Uruchom je poleceniem `python -m unittest -v test_piper_voice.py`.
