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
