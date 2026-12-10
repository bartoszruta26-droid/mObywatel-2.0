// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

/** Explicit Polish count-noun forms used by the normalizer. */
internal object TtsPolishCountNounLexicon {
    // Explicit count-noun forms. Only nominative/accusative count phrases and
    // matching genitive-plural constructions are expanded; oblique cases stay numeric.
    val feminineSingularCountNouns = setOf(
        "osoba", "kobieta", "godzina", "minuta", "sekunda", "tabletka",
        "kapsułka", "dawka", "kropla", "łyżka", "szklanka", "strona",
        "grupa", "jednostka", "pacjentka", "lekarka", "pielęgniarka",
        "położna", "diagnostka", "terapeutka", "fizjoterapeutka",
        "nerka", "wątroba", "śledziona", "tętnica", "żyła", "komórka",
        "tkanka", "kość", "kończyna", "rana", "blizna", "próbka",
        "komora", "jama", "chrząstka", "płytka", "błona", "siatkówka",
        "macica", "trzustka"
    )
    val femininePluralCountNouns = setOf(
        "osoby", "kobiety", "godziny", "minuty", "sekundy", "tabletki",
        "kapsułki", "dawki", "krople", "łyżki", "szklanki", "strony",
        "grupy", "jednostki", "pacjentki", "lekarki", "pielęgniarki",
        "położne", "diagnostki", "terapeutki", "fizjoterapeutki",
        "nerki", "wątroby", "śledziony", "tętnice", "żyły", "komórki",
        "tkanki", "kości", "kończyny", "rany", "blizny", "próbki",
        "komory", "jamy", "chrząstki", "płytki", "błony", "siatkówki",
        "macice", "trzustki"
    )
    val feminineGenitivePluralCountNouns = setOf(
        "osób", "kobiet", "godzin", "minut", "sekund", "kropli", "tabletek",
        "kapsułek", "dawek", "kropel", "łyżek", "szklanek", "stron",
        "grup", "jednostek", "pacjentek", "lekarek", "pielęgniarek",
        "położnych", "diagnostek", "terapeutek", "fizjoterapeutek",
        "nerek", "wątrób", "śledzion", "tętnic", "żył", "komórek",
        "tkanek", "kości", "kończyn", "ran", "blizn", "próbek",
        "komór", "jam", "chrząstek", "płytek", "błon", "siatkówek",
        "macic", "trzustek"
    )
    val neuterSingularCountNouns = setOf(
        "badanie", "miejsce", "okno", "zalecenie", "ćwiczenie", "zdarzenie",
        "rozpoznanie", "świadczenie", "pytanie", "zadanie", "urządzenie", "dziecko",
        "stężenie", "ciśnienie", "złamanie", "zakażenie", "zapalenie",
        "uszkodzenie", "krwawienie", "znieczulenie", "podanie", "wkłucie",
        "stłuczenie", "przemieszczenie", "powikłanie", "zwężenie",
        "wstrzyknięcie", "przetoczenie", "przeszczepienie"
    )
    val neuterPluralCountNouns = setOf(
        "badania", "miejsca", "okna", "zalecenia", "ćwiczenia", "zdarzenia",
        "rozpoznania", "świadczenia", "pytania", "zadania", "urządzenia",
        "stężenia", "ciśnienia", "złamania", "zakażenia", "zapalenia",
        "uszkodzenia", "krwawienia", "znieczulenia", "podania", "wkłucia",
        "stłuczenia", "przemieszczenia", "powikłania", "zwężenia",
        "wstrzyknięcia", "przetoczenia", "przeszczepienia"
    )
    val neuterGenitivePluralCountNouns = setOf(
        "badań", "miejsc", "okien", "zaleceń", "ćwiczeń", "zdarzeń",
        "rozpoznań", "świadczeń", "pytań", "zadań", "urządzeń",
        "stężeń", "ciśnień", "złamań", "zakażeń", "zapaleń",
        "uszkodzeń", "krwawień", "znieczuleń", "podań", "wkłuć",
        "stłuczeń", "przemieszczeń", "powikłań", "zwężeń",
        "wstrzyknięć", "przetoczeń", "przeszczepień"
    )
    val masculinePersonalSingularCountNouns = setOf(
        "pacjent", "lekarz", "terapeuta", "fizjoterapeuta", "ratownik",
        "pielęgniarz", "uczestnik", "pracownik", "opiekun", "chirurg",
        "diagnosta", "farmaceuta", "specjalista", "konsultant", "student",
        "wolontariusz", "asystent", "rehabilitant"
    )
    val masculinePersonalGenitivePluralCountNouns = setOf(
        "pacjentów", "lekarzy", "terapeutów", "fizjoterapeutów", "ratowników",
        "pielęgniarzy", "uczestników", "pracowników", "opiekunów", "chirurgów",
        "diagnostów", "farmaceutów", "specjalistów", "konsultantów", "studentów",
        "wolontariuszy", "asystentów", "rehabilitantów"
    )
    val masculinePersonalNominativePluralForms = setOf(
        "pacjenci", "lekarze", "terapeuci", "fizjoterapeuci", "ratownicy",
        "uczestnicy", "pracownicy", "chirurdzy", "diagności", "farmaceuci",
        "specjaliści", "konsultanci", "studenci", "asystenci", "rehabilitanci"
    )
    val masculinePersonalIrregularUnsupportedForms = setOf(
        "terapeucie", "fizjoterapeucie", "farmaceucie", "diagnoście", "specjaliście"
    )
    val masculinePersonalStemPrefixes = setOf(
        "pacjent", "lekarz", "terapeut", "fizjoterapeut", "ratownik",
        "pielęgniarz", "uczestnik", "pracownik", "opiekun", "chirurg",
        "diagnost", "farmaceut", "specjalist", "konsultant", "student",
        "wolontariusz", "asystent", "rehabilitant"
    )
    // Only unambiguous feminine accusative singular forms are supported for the value 1.
    // Forms that can also be instrumental (for example "położną") remain numeric.
    val feminineAccusativeSingularCountNouns = setOf(
        "osobę", "kobietę", "pacjentkę", "lekarkę", "pielęgniarkę",
        "diagnostkę", "terapeutkę", "fizjoterapeutkę", "godzinę", "minutę",
        "sekundę", "tabletkę", "kapsułkę", "dawkę", "kroplę", "łyżkę",
        "szklankę", "stronę", "grupę", "jednostkę"
    )
    // Explicit genitive-singular surface forms. Only the numeral 1 is expanded;
    // ambiguous or other oblique-case forms remain numeric.
    val feminineGenitiveSingularCountNouns = setOf(
        "osoby", "kobiety", "godziny", "minuty", "sekundy", "tabletki",
        "kapsułki", "dawki", "kropli", "łyżki", "szklanki", "strony",
        "grupy", "jednostki", "pacjentki", "lekarki", "pielęgniarki",
        "położnej", "diagnostki", "terapeutki", "fizjoterapeutki",
        "nerki", "wątroby", "śledziony", "tętnicy", "żyły", "komórki",
        "tkanki", "kości", "kończyny", "rany", "blizny", "próbki",
        "komory", "jamy", "chrząstki", "płytki", "błony", "siatkówki",
        "macicy", "trzustki"
    )
    val neuterGenitiveSingularCountNouns = setOf(
        "badania", "miejsca", "okna", "zalecenia", "ćwiczenia", "zdarzenia",
        "rozpoznania", "świadczenia", "pytania", "zadania", "urządzenia", "dziecka",
        "stężenia", "ciśnienia", "złamania", "zakażenia", "zapalenia",
        "uszkodzenia", "krwawienia", "znieczulenia", "podania", "wkłucia",
        "stłuczenia", "przemieszczenia", "powikłania", "zwężenia",
        "wstrzyknięcia", "przetoczenia", "przeszczepienia"
    )
    val masculinePersonalGenitiveSingularCountNouns = setOf(
        "pacjenta", "lekarza", "terapeuty", "fizjoterapeuty", "ratownika",
        "pielęgniarza", "uczestnika", "pracownika", "opiekuna", "chirurga",
        "diagnosty", "farmaceuty", "specjalisty", "konsultanta", "studenta",
        "wolontariusza", "asystenta", "rehabilitanta"
    )
    // Exact dative-plural surface forms. Collective numerals and uncertain forms
    // (notably values ending in 1 outside 11–19) remain numeric.
    val dativePluralCountNouns = setOf(
        "probówkom", "pipetom", "kuwetom",
        "wynikom", "pomiarom", "narządom", "stawom", "mięśniom",
        "wnioskodawcom", "pełnomocnikom", "świadkom", "wnioskodawczyniom", "pełnomocniczkom",
        "osobom", "kobietom", "godzinom", "minutom", "sekundom",
        "tabletkom", "kapsułkom", "dawkom", "kroplom", "łyżkom", "szklankom",
        "stronom", "grupom", "jednostkom", "pacjentkom", "lekarkom",
        "pielęgniarkom", "położnym", "diagnostkom", "terapeutkom",
        "fizjoterapeutkom", "nerkom", "wątrobom", "śledzionom", "tętnicom",
        "żyłom", "komórkom", "tkankom", "kościom", "kończynom", "ranom",
        "bliznom", "próbkom", "komorom", "jamom", "chrząstkom", "płytkom",
        "błonom", "siatkówkom", "macicom", "trzustkom",
        "badaniom", "miejscom", "oknom", "zaleceniom", "ćwiczeniom",
        "zdarzeniom", "rozpoznaniom", "świadczeniom", "pytaniom", "zadaniom",
        "urządzeniom", "stężeniom", "ciśnieniom", "złamaniom", "zakażeniom",
        "zapaleniom", "uszkodzeniom", "krwawieniom", "znieczuleniom",
        "podaniom", "wkłuciom", "stłuczeniom", "przemieszczeniom",
        "powikłaniom", "zwężeniom", "wstrzyknięciom", "przetoczeniom",
        "przeszczepieniom",
        "pacjentom", "lekarzom", "terapeutom", "fizjoterapeutom",
        "ratownikom", "pielęgniarzom", "uczestnikom", "pracownikom",
        "opiekunom", "chirurgom", "diagnostom", "farmaceutom",
        "specjalistom", "konsultantom", "studentom", "wolontariuszom",
        "asystentom", "rehabilitantom"
    )
    // Exact feminine instrumental-plural forms. "Dwiema" is selected for feminine nouns;
    // ambiguous forms such as "położnymi" and irregular "dziećmi" remain numeric.
    val feminineInstrumentalPluralCountNouns = setOf(
        "probówkami", "pipetami", "kuwetami",
        "wnioskodawczyniami", "pełnomocniczkami",
        "osobami", "kobietami", "godzinami", "minutami", "sekundami",
        "tabletkami", "kapsułkami", "dawkami", "kroplami", "łyżkami", "szklankami",
        "stronami", "grupami", "jednostkami", "pacjentkami", "lekarkami",
        "pielęgniarkami", "diagnostkami", "terapeutkami", "fizjoterapeutkami",
        "nerkami", "wątrobami", "śledzionami", "tętnicami", "żyłami",
        "komórkami", "tkankami", "kośćmi", "kończynami", "ranami", "bliznami",
        "próbkami", "komorami", "jamami", "chrząstkami", "płytkami",
        "błonami", "siatkówkami", "macicami", "trzustkami",
        "rękami", "nogami", "stopami"
    )
    // Exact instrumental-plural forms for neuter and masculine-personal nouns.
    // No suffix-based guessing is used.
    val instrumentalPluralCountNouns = feminineInstrumentalPluralCountNouns + setOf(
        "wynikami", "pomiarami", "narządami", "stawami", "mięśniami",
        "wnioskodawcami", "pełnomocnikami", "świadkami",
        "badaniami", "miejscami", "oknami", "zaleceniami", "ćwiczeniami",
        "zdarzeniami", "rozpoznaniami", "świadczeniami", "pytaniami", "zadaniami",
        "urządzeniami", "stężeniami", "ciśnieniami", "złamaniami", "zakażeniami",
        "zapaleniami", "uszkodzeniami", "krwawieniami", "znieczuleniami",
        "podaniami", "wkłuciami", "stłuczeniami", "przemieszczeniami",
        "powikłaniami", "zwężeniami", "wstrzyknięciami", "przetoczeniami",
        "przeszczepieniami",
        "pacjentami", "lekarzami", "terapeutami", "fizjoterapeutami",
        "ratownikami", "pielęgniarzami", "uczestnikami", "pracownikami",
        "opiekunami", "chirurgami", "diagnostami", "farmaceutami",
        "specjalistami", "konsultantami", "studentami", "wolontariuszami",
        "asystentami", "rehabilitantami"
    )
    // Exact locative-plural forms grouped by grammatical gender/personhood.
    // The surface form alone is not used to infer a noun class.
    private val feminineLocativePluralCountNouns = setOf(
        "probówkach", "pipetach", "kuwetach",
        "wnioskodawczyniach", "pełnomocniczkach",
        "osobach", "kobietach", "godzinach", "minutach", "sekundach",
        "tabletkach", "kapsułkach", "dawkach", "kroplach", "łyżkach",
        "szklankach", "stronach", "grupach", "jednostkach", "pacjentkach",
        "lekarkach", "pielęgniarkach", "diagnostkach", "terapeutkach",
        "fizjoterapeutkach", "nerkach", "wątrobach", "śledzionach",
        "tętnicach", "żyłach", "komórkach", "tkankach", "kościach",
        "kończynach", "ranach", "bliznach", "próbkach", "komorach",
        "jamach", "chrząstkach", "płytkach", "błonach", "siatkówkach",
        "macicach", "trzustkach", "rękach", "nogach", "stopach"
    )
    private val neuterLocativePluralCountNouns = setOf(
        "więzadłach", "ścięgnach",
        "badaniach", "miejscach", "oknach", "zaleceniach", "ćwiczeniach",
        "zdarzeniach", "rozpoznaniach", "świadczeniach", "pytaniach",
        "zadaniach", "urządzeniach", "stężeniach", "ciśnieniach",
        "złamaniach", "zakażeniach", "zapaleniach", "uszkodzeniach",
        "krwawieniach", "znieczuleniach", "podaniach", "wkłuciach",
        "stłuczeniach", "przemieszczeniach", "powikłaniach", "zwężeniach",
        "wstrzyknięciach", "przetoczeniach", "przeszczepieniach"
    )
    private val masculinePersonalLocativePluralCountNouns = setOf(
        "wnioskodawcach", "pełnomocnikach", "świadkach",
        "pacjentach", "lekarzach", "terapeutach", "fizjoterapeutach",
        "ratownikach", "pielęgniarzach", "uczestnikach", "pracownikach",
        "opiekunach", "chirurgach", "diagnostach", "farmaceutach",
        "specjalistach", "konsultantach", "studentach", "wolontariuszach",
        "asystentach", "rehabilitantach"
    )
    val locativePrepositionPattern = Regex("""(?iu)\b(?:w|we|na|przy|o|po)\s+$""")
    val locativePluralCountNouns = feminineLocativePluralCountNouns +
        neuterLocativePluralCountNouns + masculinePersonalLocativePluralCountNouns +
        setOf("wynikach", "pomiarach", "narządach", "stawach", "mięśniach", "kręgach", "nerwach")
    val unsupportedCaseCountNouns = setOf(
        "osobie", "osobą", "osobom", "osobami", "osobach",
        "kobiecie", "kobietą", "kobietom", "kobietami", "kobietach",
        "pacjentce", "pacjentką", "pacjentkom", "pacjentkami", "pacjentkach",
        "lekarce", "lekarką", "lekarkom", "lekarkami", "lekarkach",
        "pielęgniarce", "pielęgniarką", "pielęgniarkom", "pielęgniarkami", "pielęgniarkach",
        "położną", "położnym", "położnymi",
        "diagnostce", "diagnostką", "diagnostkom", "diagnostkami", "diagnostkach",
        "terapeutce", "terapeutką", "terapeutkom", "terapeutkami", "terapeutkach",
        "fizjoterapeutce", "fizjoterapeutką", "fizjoterapeutkom", "fizjoterapeutkami", "fizjoterapeutkach",
        "godzinie", "godzinom", "godzinami", "godzinach",
        "minucie", "minutom", "minutami", "minutach",
        "sekundzie", "sekundom", "sekundami", "sekundach",
        "tabletce", "tabletką", "tabletkom", "tabletkami", "tabletkach",
        "kapsułce", "kapsułką", "kapsułkom", "kapsułkami", "kapsułkach",
        "dawce", "dawką", "dawkom", "dawkami", "dawkach",
        "kroplą", "kroplom", "kroplami", "kroplach",
        "łyżce", "łyżką", "łyżkom", "łyżkami", "łyżkach",
        "szklance", "szklanką", "szklankom", "szklankami", "szklankach",
        "stronie", "stroną", "stronom", "stronami", "stronach",
        "grupie", "grupą", "grupom", "grupami", "grupach",
        "jednostce", "jednostką", "jednostkom", "jednostkami", "jednostkach",
        "badaniu", "badaniom", "badaniami", "badaniach",
        "miejscu", "miejscom", "miejscami", "miejscach",
        "oknie", "oknom", "oknami", "oknach",
        "zaleceniu", "zaleceniom", "zaleceniami", "zaleceniach",
        "ćwiczeniu", "ćwiczeniom", "ćwiczeniami", "ćwiczeniach",
        "zdarzeniu", "zdarzeniom", "zdarzeniami", "zdarzeniach",
        "rozpoznaniu", "rozpoznaniom", "rozpoznaniami", "rozpoznaniach",
        "świadczeniu", "świadczeniom", "świadczeniami", "świadczeniach",
        "pytaniu", "pytaniom", "pytaniami", "pytaniach",
        "zadaniu", "zadaniom", "zadaniami", "zadaniach",
        "urządzeniu", "urządzeniom", "urządzeniami", "urządzeniach",
        "dzieci"
    ) + setOf(
        "osobą", "kobietą",
        "pacjentką", "lekarką", "pielęgniarką", "diagnostką", "terapeutką", "fizjoterapeutką",
        "godziną", "minutą", "sekundą",
        "tabletką", "kapsułką", "dawką", "kroplą", "łyżką", "szklanką", "stroną", "grupą", "jednostką",
        "badaniem", "miejscem", "oknem", "zaleceniem", "ćwiczeniem", "zdarzeniem",
        "rozpoznaniem", "świadczeniem", "pytaniem", "zadaniem", "urządzeniem",
        "dziecku", "dzieckiem", "dzieciom", "dziećmi", "dzieciach"
    ) + setOf(
        "nerce", "nerką", "nerkom", "nerkami", "nerkach",
        "wątrobie", "wątrobą", "wątrobom", "wątrobami", "wątrobach",
        "śledzionie", "śledzioną", "śledzionom", "śledzionami", "śledzionach",
        "tętnicą", "tętnicom", "tętnicami", "tętnicach",
        "żyle", "żyłą", "żyłom", "żyłami", "żyłach",
        "komórce", "komórką", "komórkom", "komórkami", "komórkach",
        "tkance", "tkanką", "tkankom", "tkankami", "tkankach",
        "kością", "kościom", "kościami", "kościach",
        "kończynie", "kończyną", "kończynom", "kończynami", "kończynach",
        "ranie", "raną", "ranom", "ranami", "ranach",
        "bliźnie", "blizną", "bliznom", "bliznami", "bliznach",
        "próbce", "próbką", "próbkom", "próbkami", "próbkach",
        "komorze", "komorą", "komorom", "komorami", "komorach",
        "jamie", "jamą", "jamom", "jamami", "jamach",
        "chrząstce", "chrząstką", "chrząstkom", "chrząstkami", "chrząstkach",
        "płytce", "płytką", "płytkom", "płytkami", "płytkach",
        "błonie", "błoną", "błonom", "błonami", "błonach",
        "siatkówce", "siatkówką", "siatkówkom", "siatkówkami", "siatkówkach",
        "macicą", "macicom", "macicami", "macicach",
        "trzustce", "trzustką", "trzustkom", "trzustkami", "trzustkach",
        "stężeniu", "stężeniem", "stężeniom", "stężeniami", "stężeniach",
        "ciśnieniu", "ciśnieniem", "ciśnieniom", "ciśnieniami", "ciśnieniach",
        "złamaniu", "złamaniem", "złamaniom", "złamaniami", "złamaniach",
        "zakażeniu", "zakażeniem", "zakażeniom", "zakażeniami", "zakażeniach",
        "zapaleniu", "zapaleniem", "zapaleniom", "zapaleniami", "zapaleniach",
        "uszkodzeniu", "uszkodzeniem", "uszkodzeniom", "uszkodzeniami", "uszkodzeniach",
        "krwawieniu", "krwawieniem", "krwawieniom", "krwawieniami", "krwawieniach",
        "znieczuleniu", "znieczuleniem", "znieczuleniom", "znieczuleniami", "znieczuleniach",
        "podaniu", "podaniem", "podaniom", "podaniami", "podaniach",
        "wkłuciu", "wkłuciem", "wkłuciom", "wkłuciami", "wkłuciach",
        "stłuczeniu", "stłuczeniem", "stłuczeniom", "stłuczeniami", "stłuczeniach",
        "przemieszczeniu", "przemieszczeniem", "przemieszczeniom", "przemieszczeniami", "przemieszczeniach",
        "powikłaniu", "powikłaniem", "powikłaniom", "powikłaniami", "powikłaniach",
        "zwężeniu", "zwężeniem", "zwężeniom", "zwężeniami", "zwężeniach",
        "wstrzyknięciu", "wstrzyknięciem", "wstrzyknięciom", "wstrzyknięciami", "wstrzyknięciach",
        "przetoczeniu", "przetoczeniem", "przetoczeniom", "przetoczeniami", "przetoczeniach",
        "przeszczepieniu", "przeszczepieniem", "przeszczepieniom", "przeszczepieniami", "przeszczepieniach"
    )
    val countNounForms = feminineSingularCountNouns +
        femininePluralCountNouns + feminineGenitivePluralCountNouns +
        neuterSingularCountNouns + neuterPluralCountNouns +
        neuterGenitivePluralCountNouns + masculinePersonalSingularCountNouns +
        masculinePersonalGenitivePluralCountNouns + feminineAccusativeSingularCountNouns +
        feminineGenitiveSingularCountNouns + neuterGenitiveSingularCountNouns +
        masculinePersonalGenitiveSingularCountNouns + dativePluralCountNouns +
        instrumentalPluralCountNouns + locativePluralCountNouns + unsupportedCaseCountNouns
}
