// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal data class AppHelpTopic(val title: String, val paragraphs: List<String>)

internal val appHelpTopics = listOf(
    AppHelpTopic("Pierwsze kroki", listOf(
        "Ekran główny pokazuje dokumenty wybrane do wyświetlania. Wyszukiwarka pozwala znaleźć dokument lub usługę po nazwie.",
        "Otwórz Więcej → Ustawienia → Edytuj dane dokumentów, wybierz kategorię i formularz, uzupełnij prawdziwe dane oraz zapisz zmiany."
    )),
    AppHelpTopic("Dokumenty i widoczność", listOf(
        "W ustawieniach widoczności określ, które dokumenty mają się pojawiać w portfelu. Podgląd dokumentu służy do odczytu; dane zmienisz w edytorze.",
        "Przytrzymanie i przeciągnięcie kafelka umożliwia zmianę kolejności lub utworzenie stosu. W menu stosu można wyjąć dokument lub rozdzielić całość. Dostępne gesty zależą od wersji aplikacji.",
        "Dołącz oryginalny dokument i zapisz jego źródło, jeżeli formularz to umożliwia."
    )),
    AppHelpTopic("Wygląd i dostępność", listOf(
        "W Ustawieniach aplikacji zmień motyw, wielkość kafelków lub wyłącz ruch kafelków, jeżeli utrudnia obsługę.",
        "Wspólny wygląd legitymacji pozwala dostosować podglądy; zmiana grafiki nie zmienia statusu prawnego dokumentu."
    )),
    AppHelpTopic("Kody QR, vCard i OWD", listOf(
        "W zakładce QR otwórz wizytówkę kontaktową lub generator vCard. Sprawdź zapisane dane kontaktowe. Każda osoba skanująca kod wizytówki może odczytać zawarte w nim dane.",
        "Generator adresu internetowego tworzy kod URL. Otwieraj wyłącznie adresy, którym ufasz.",
        "Kafelek Utwórz kod QR sesji OWD tworzy ofertę ważną 180 sekund bez wyboru pól i bez danych osobowych w kodzie. Skaner rozpoznaje ofertę. Właściwa wymiana rekordów nie jest jeszcze dostępna w tym ekranie."
    )),
    AppHelpTopic("Pliki, certyfikaty i kopie danych", listOf(
        "W Więcej → Ustawienia znajdziesz certyfikaty, projektant dokumentów i pliki. Dostępność podpisów i weryfikacji zależy od rodzaju dokumentu.",
        "Eksportuj dane do szyfrowanego archiwum .owdb i zachowaj hasło w bezpiecznym miejscu. Nie przekazuj archiwum osobom nieupoważnionym. Import uruchamiaj z zaufanego pliku."
    )),
    AppHelpTopic("Archiwum materiałów i sieć Tor", listOf(
        "Otwórz Więcej → Ustawienia → Narzędzia i dokumenty → Archiwum materiałów – pobierz moje pliki.",
        "Korzystaj wyłącznie z materiałów, do których masz prawo dostępu. Ustawienia klientów sieci Tor są dostępne w tym samym menu Ustawienia."
    )),
    AppHelpTopic("Historia, przypomnienia i prywatność", listOf(
        "Historia działań prezentuje zapisane czynności aplikacji. Powiadomienia obejmują lokalne przypomnienia i terminy; nie są zawiadomieniami organu państwowego.",
        "Nie udostępniaj danych wrażliwych, haseł ani numerów dokumentów osobom nieuprawnionym. Aktualizuj aplikację wyłącznie z zaufanego źródła."
    )),
    AppHelpTopic("Status aplikacji i informacje prawne", listOf(
        "mObywatel 2.0 jest niezależnym projektem ewidencji danych, a nie oficjalną usługą państwową. Podgląd nie stanowi dowodu wydania dokumentu przez urząd i nie nadaje uprawnień.",
        "W dziale Informacje prawne znajdziesz opracowania. Wymogi prawne i skutki czynności weryfikuj w aktualnych źródłach urzędowych."
    )),
    AppHelpTopic("Rozwiązywanie problemów", listOf(
        "Jeżeli nie widzisz dokumentu, sprawdź ustawienia jego widoczności. W przypadku problemu z animacjami wyłącz ruch kafelków w ustawieniach.",
        "Jeżeli kod QR nie jest czytelny, zwiększ jasność ekranu, nie zasłaniaj kodu i wygeneruj go ponownie. Wygasłą ofertę OWD zastąp nową.",
        "Przed aktualizacją wykonaj kopię danych. Problemy zgłaszaj w repozytorium projektu: https://github.com/bartoszruta26-droid/mObywatel-2.0/issues — bez danych osobowych, haseł i prywatnych dokumentów."
    ))
)

@Composable
internal fun AppHelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
    var expanded by rememberSaveable { mutableIntStateOf(-1) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("‹  Powrót", color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp))
        Text("Pomoc i informacje", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("mObywatel 2.0 — niezależny projekt" + (version?.let { " • wersja " + it } ?: ""),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        appHelpTopics.forEachIndexed { index, topic ->
            ProfileActionCard(topic.title, if (expanded == index) "Zwiń instrukcję" else "Otwórz instrukcję",
                Icons.Filled.Description) { expanded = if (expanded == index) -1 else index }
            if (expanded == index) {
                Card(Modifier.fillMaxWidth().testTag("help-topic-$index"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topic.paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }
}
