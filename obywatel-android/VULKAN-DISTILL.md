# Qwen3.8 Distill i eksperymentalny Vulkan

## Budowanie

Domyślnie aplikacja korzysta z CPU. W katalogu obywatel-android uruchom polecenie
`./gradlew :app:assembleDebug -PobywatelVulkan=true` w środowisku Android SDK i NDK projektu.
Wariant GPU wymaga bibliotek i nagłówków Vulkan dla Androida, narzędzia glslc na PATH,
pakietu CMake SPIRV-Headers oraz kompilatorów C i C++ na komputerze budującym.
Sprawdź wykrycie glslc i SPIRV-Headers przez CMake dla obu ABI. Nie podmieniaj
biblioteki Vulkan Androida na bibliotekę komputera. W razie problemu z kompilacją
wróć do standardowego assembleDebug bez właściwości GPU.

## Próba porównawcza na tablecie

1. W ustawieniach AI wybierz profil Xiaomi, 2 wątki i kontekst 1024. Zacznij od CPU.
2. Jeśli używasz własnego JSON, wyeksportuj go przed przywróceniem katalogu aplikacji.
   W filtrze Qwen3.8 Distill włącz wszystkie modele, aby zobaczyć również większe pliki.
3. Dla 0.6B Q4_K_M wykonaj ponowną weryfikację pobrania i test aktywacji.
   Powtórz dla 2B Q4_K_M i dopiero potem 4B Q4_K_M, o ile wystarcza RAM.
   Próba zgodności po błędzie silnika używa CPU, FP16, ChatML dla Distill i wyłącza mmap.
   Błąd sumy kontrolnej lub brak pamięci nie są powodem do pominięcia weryfikacji.
4. W wydaniu Vulkan wybierz dwie warstwy, ponownie aktywuj i sprawdź komunikat.
   Gdy aktywacja przejdzie na CPU, wynik nie mierzy GPU. Jeśli sterownik kończy proces,
   przed kolejną aktywacją wybierz CPU. Automatyczna druga próba wymaga działającego procesu.
5. Przy tej samej historii i wyłączonym tłumaczeniu porównaj czas pierwszego tokenu,
   tokeny/s i stan termiczny dla CPU, 2 i 4 warstw. Zlecona liczba warstw nie jest
   potwierdzeniem rzeczywistego wykonania na GPU. Zweryfikuj obciążenie w profilerze.
