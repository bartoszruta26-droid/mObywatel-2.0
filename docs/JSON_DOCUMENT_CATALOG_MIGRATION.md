<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Katalog JSON — etap 1
- `filesDir/document-catalog-v1/groups/index.json` i osobny plik każdej grupy.
- `documents/builtin/<id>.json` dla ogólnych formularzy officialDocTypes i privateSourceRecords. Zachowanie identyfikatorów oraz odrębnego szyfrowanego magazynu danych.
- `documents/custom/<id>.json` dla zatwierdzonych własnych szablonów. Bez nadpisywania identyfikatorów, bez kodu wykonywalnego, bez automatycznych skutków prawnych.
- Grupy zawierają także identyfikatory istniejących specjalnych ekranów, lecz nie migrują ich logiki.
- Format importu: {"schemaVersion":1,"id":"custom_example","group":"Moje dokumenty","title":"Notatka","fields":["Temat","Treść"],"defaults":{},"note":""}
- Przy uruchomieniu aplikacji tworzony jest katalog metadanych. Ekran formularzy korzysta z osobnych plików JSON, a stary zbiorczy plik stanowi ścieżkę zgodności podczas migracji. W pierwszym etapie nowe szablony są dostępne w panelu formularzy; nie są jeszcze kafelkami głównego portfela. Wbudowane formularze nadal mają zgodnościowy adapter Kotlin; pełny transfer źródeł do assets, pozostałych edytorów, grup własnych oraz stabilnych kluczy pól wymaga dalszej migracji z testami zgodności.
- Żadnych danych pacjentów, osobowych, haseł, podpisów ani wartości z zapisanych rekordów w katalogu szablonów.
