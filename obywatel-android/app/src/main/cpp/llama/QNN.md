# Qualcomm i Vulkan na ARM64

Wariant z `-PobywatelVulkan=true` zawiera implementację Vulkan dla llama.cpp
oraz ONNX Runtime z QNN. Instalacja nie zmienia formatu wag.

* Bielik GGUF używa llama.cpp. Po wyborze warstw Vulkan ponów test modelu.
* W ustawieniach pamięci włącz QNN dla czatu ONNX i wykonaj test modelu.
  Parametr trafia do osobnego procesu przez Binder. Jeżeli inicjalizacja lub
  pierwszy krok obliczeń zawiedzie, aplikacja ponawia go na CPU. Po emisji
  tokenów nie odtwarza automatycznie rozpoczętej odpowiedzi.
* Dla Chatterbox wybierz Qualcomm QNN w ustawieniach akceleracji. Koder i
  dekoder osobno próbują HTP, NNAPI i CPU. Zbyt mały zapas RAM lub wysoka
  temperatura wyłącza próby przyspieszania. Po błędzie danego dostawcy
  ponowna próba nastąpi najwcześniej za dwie minuty.

Rejestracja dostawcy nie potwierdza wykonania operatorów na DSP.
Dla konkretnej wersji systemu i modelu porównaj na tym samym wejściu
czas pierwszego tokenu, tokeny/s oraz RTF trzech powtórzeń syntezy.
Potwierdzenie użycia HTP wymaga profilu wykonania na urządzeniu.

W wariancie Vulkan sprawdź zależności przez
`gradle -PobywatelVulkan=true :app:dependencies --configuration debugRuntimeClasspath`.
Tylko pakiet onnxruntime-android-qnn może dostarczać klasy ai.onnxruntime.
Zwykły onnxruntime-android dołączany tranzytywnie powoduje konflikt manifestów.

## Porównanie wydajności po scaleniu modułów Androida

Na Xiaomi Pad 6 sprawdź kolejno CPU i 2, 4, 8 warstw Vulkan. Przy każdym
wariancie ponownie aktywuj ten sam plik GGUF. Utrzymaj te same wątki,
kontekst, długość odpowiedzi i treść pytania w nowej rozmowie.
Najpierw wykonaj jedno rozgrzewkowe wywołanie. Porównaj mediany czasu
pierwszego tokenu i szybkości generowania oraz wynik po 10 minutach.
Wynik testu aktywacji oznacza poprawną odpowiedź, nie przewagę nad CPU.
Dla najlepszego ustawienia powtórz serię z trybem wydajności HyperOS,
zaczynając od porównywalnej temperatury i bez ładowania tabletu.
Osobno sprawdź rozmowę z włączonym odczytem Chatterbox.

Weryfikacja pakietu po scaleniu z main: zadanie Android Vulkan APK
musi zakończyć się sprawdzeniem podpisu i zależności libvulkan.so.
Wybierz artefakt z tego samego SHA, z którego wykonano testy.

## Automatyczny wybór

Wybierz porównanie w ustawieniach, następnie „Testuj i aktywuj”. GGUF
porównuje CPU i mieszane wykonanie Vulkan (2/4/8 warstw w granicach
budżetu). Czat ONNX porównuje CPU oraz QNN GPU, DSP i HTP. Wynik to
średnia z dwóch poprawnych prób w odwróconej kolejności, z kontrolą
pliku i uruchomieniem. To pomiar aktywacji, a nie liczby tokenów na sekundę.

Dla Chatterbox wybierz „Porównaj CPU i QNN”. Pierwszy odczyt wykonuje
oddzielne pomiary etapów na tych samych wejściach. Wynik jest zapamiętany
według wersji aplikacji, etapu, profilu i wątków. Po zmianie próbki użyj
przycisku powtórzenia. Główny generator tokenów mowy pozostaje na CPU.

Próby QNN wskazują odpowiednio libQnnGpu.so, libQnnDsp.so i libQnnHtp.so.
Biblioteka DSP zawiera wariant V66 w tym APK. Możliwość jej użycia przez
ONNX Runtime zależy od sterownika i grafu. Brak operatora QNN w profilu
pierwszego wykonania wyklucza próbę. Profil nie potwierdza pełnego
przeniesienia grafu ani konkretnej architektury sprzętu.

## Test APK ARM64 po rozszerzeniu profili głosowych

Porównaj odczyt tego samego zdania dla jednej próbki oraz dla profilu
z 20 nagrań po 20 sekund. Po zmianie profilu powtórz pomiar akceleracji.
Zapisz osobno czas pierwszego odczytu i kolejnego odczytu z bufora,
wybrany układ dla kodera i dekodera oraz szczytowe użycie RAM.
Po przywróceniu starszego archiwum sprawdź ponownie odczyt i nazwę głosu.
Przy porównywaniu wyników podaj SHA rewizji i sumę SHA-256 pliku APK.
