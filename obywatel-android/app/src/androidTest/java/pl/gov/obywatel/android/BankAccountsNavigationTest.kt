// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Before

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class BankAccountsNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetDocumentDisplayPreferences() {
        // Ręczny zegar pozwala deterministycznie przejść skończone animacje.
        // Nie używamy globalnego waitForIdle(), bo część ekranów ma animacje ciągłe.
        composeRule.mainClock.autoAdvance = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("document_display_preferences", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun openSettingsMenu() {
        enterDemoMode()
        // Kliknij etykietę elementu nawigacji, a nie samo dziecko Icon.
        composeRule.onNodeWithText("Więcej")
            .assertHasClickAction()
            .performClick()
        // Przy ręcznym zegarze kliknięcie zmienia stan, ale przejście widoku
        // nie kończy się bez jawnego przesunięcia czasu animacji.
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Ustawienia")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Ustawienia").performScrollTo().performClick()
        advanceAfterInteraction(1_000)
        waitForText("Widoczność dokumentów")
    }

    private fun waitForText(text: String, timeoutMillis: Long = 5_000) {
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String, timeoutMillis: Long = 5_000) {
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForContentDescription(description: String, timeoutMillis: Long = 5_000) {
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            composeRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun advanceAfterInteraction(durationMillis: Long = 1_000) {
        // Przesuwamy wyłącznie zegar testowy; nie czekamy na globalną bezczynność
        // drzewa Compose, która może nigdy nie wystąpić przy animacjach ciągłych.
        composeRule.mainClock.advanceTimeBy(durationMillis)
    }

    private fun expandVisibilityGroup(title: String) {
        composeRule.onNodeWithText(title).performScrollTo().performClick()
        advanceAfterInteraction()
    }

    private fun expandEditorGroup(title: String) {
        composeRule.onNodeWithText(title).performScrollTo().performClick()
        advanceAfterInteraction()
    }

    private fun enterDemoMode() {
        // Ekran powitalny może być poprzedzony systemową planszą startową.
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Zaloguj się", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Ręczny zegar musi przejść przez animację zmiany ekranu po każdym kliknięciu.
        // Bez przesunięcia zegara testowego przejście animacji nie zostanie zakończone.
        composeRule.onNodeWithText("Zaloguj się", useUnmergedTree = true).performClick()
        composeRule.mainClock.advanceTimeBy(2_000)

        // Drugi ekran logowania uruchamia lokalny tryb demonstracyjny.
        composeRule.onNodeWithText("Zaloguj się", useUnmergedTree = true).performClick()
        composeRule.mainClock.advanceTimeBy(2_000)

        // Nie czekamy na globalną bezczynność animowanego pulpitu.
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription("Więcej")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun documentWalletOpensBankAccountsInReadOnlyMode() {
        // Włącz widoczność rachunków przez rzeczywisty ekran ustawień.
        openSettingsMenu()
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollTo().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba finansowa")
        composeRule.onNodeWithTag("document-placement-bank_accounts-dashboard")
            .performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ustawień").performScrollTo().performClick()
        advanceAfterInteraction()
        // Wróć do pulpitu przez widoczny element nawigacji zamiast polegać
        // na globalnym BackHandler, który zależy od aktywnej podstrony.
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego")
            .performScrollTo()
            .performClick()
        waitForContentDescription("Dokumenty")

        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        // Karta nawigacyjna „Dokumenty” otwiera pulpit; portfel dokumentów
        // znajduje się pod nagłówkiem „Zarządzaj” na tym pulpicie.
        waitForText("Zarządzaj")
        composeRule.onNodeWithText("Zarządzaj").performScrollTo().performClick()
        waitForText("Konta bankowe")
        // Na pulpicie występuje kilka kart „Konta bankowe” (różne miejsca
        // prezentacji tego samego dokumentu). Wybierz pierwszą kartę w sekcji
        // „Zarządzaj”, zamiast wymagać globalnej unikalności tekstu.
        composeRule.onAllNodesWithText("Konta bankowe", substring = false)
            .get(0)
            .performScrollTo()
            .assertHasClickAction()
            .performClick()
        waitForTag("bank-accounts-screen-title")
        composeRule.onNodeWithTag("bank-accounts-screen-title").assertIsDisplayed()
        composeRule.onNodeWithText("Rejestr posiadanych rachunków bankowych (PLN i waluty obce)")
            .performScrollTo()
            .performClick()
        waitForText("Podgląd wyłącznie do odczytu. Zmiana danych jest dostępna w Więcej → Ustawienia → konkretny dokument.")
        composeRule.onNodeWithText(
            "Podgląd wyłącznie do odczytu. Zmiana danych jest dostępna w Więcej → Ustawienia → konkretny dokument."
        ).performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Dodaj rachunek").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Zapisz dane").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun settingsOpenDedicatedBankAccountEditorFromDocumentCatalog() {
        openSettingsMenu()
        composeRule.onNodeWithText("Edytuj dane dokumentów").performScrollTo().performClick()
        advanceAfterInteraction()
        expandEditorGroup("Służba finansowa")
        composeRule.onNodeWithText("Konta bankowe").performScrollTo().performClick()
        advanceAfterInteraction()
        // Potwierdź, że otwarto bezpośrednio dedykowany formularz rejestru rachunków,
        // a nie katalog dokumentów ani sam podgląd.
        composeRule.onNodeWithText("Rachunek bankowy 1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Numer rachunku / IBAN").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Waluta (np. PLN, EUR, USD, CHF)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Zapisz zmiany").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Edytuj wygląd graficzny").get(0).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun androidBackReturnsFromApplicationAppearanceToSettingsMenu() {
        openSettingsMenu()
        composeRule.onNodeWithText("Ustawienia aplikacji").performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Motyw i kolory").assertIsDisplayed()

        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        advanceAfterInteraction()

        composeRule.onNodeWithText("Wspólny wygląd legitymacji")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun documentIconsCanBeSelectedGloballyAndPerDocument() {
        openSettingsMenu()
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollTo().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba osobista")

        composeRule.onNodeWithText("Domyślna ikona dokumentów").assertIsDisplayed()
        composeRule.onNodeWithText("Automatycznie — ikona przypisana do dokumentu").performClick()
        composeRule.onNodeWithText("Karta").performClick()
        advanceAfterInteraction()

        composeRule.onNodeWithText("Dowód tożsamości").performScrollTo()
        // Każdy wiersz dokumentu ma własny selektor; drugi odpowiada „Dowód tożsamości”.
        composeRule.onNodeWithTag("document-icon-selector-identity").performScrollTo().performClick()
        composeRule.onNodeWithText("Paszport").performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Paszport").assertIsDisplayed()
    }

    @Test
    fun dashboardShowsDocumentsMarkedAsVisibleInBothPlacements() {
        openSettingsMenu()
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollTo().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba osobista")
        composeRule.onNodeWithTag("document-placement-passport-dashboard").performScrollTo().performClick()
        expandVisibilityGroup("Służba zawodowa")
        composeRule.onNodeWithTag("document-placement-training-other").performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ustawień").performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego").performScrollTo().performClick()
        waitForContentDescription("Dokumenty")
        // Menu „Więcej” pozostaje wybraną zakładką po zamknięciu ustawień.
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        waitForTag("dashboard-document-passport")

        composeRule.onNodeWithTag("dashboard-document-passport").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard-document-training").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun applicationTileSizeSettingAlsoResizesIdentityDashboardCard() {
        openSettingsMenu()
        composeRule.onNodeWithText("Ustawienia aplikacji").performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Małe kafelki").performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Powrót do ustawień").performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego").performScrollTo().performClick()
        waitForContentDescription("Dokumenty")
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        waitForTag("identity-dashboard-card-small")

        composeRule.onNodeWithTag("identity-dashboard-card-small").assertIsDisplayed()
    }

    @Test
    fun sharedCredentialAppearanceExposesIndependentlyEditableGraphicElements() {
        openSettingsMenu()
        composeRule.onNodeWithText("Wspólny wygląd legitymacji").performScrollTo().performClick()
        advanceAfterInteraction()
        waitForText("Elementy graficzne legitymacji")

        // Wspólny edytor udostępnia te same kontrolki geometrii dla każdego elementu.
        // Sprawdź, że domyślna flaga i godło są osobnymi pozycjami oraz że dostępne są
        // kontrolki skali, przesunięcia i obrotu, zamiast wiązać test ze starymi suwakami.
        composeRule.onNodeWithText("Elementy graficzne legitymacji")
            .performScrollTo().assertIsDisplayed()
        listOf("Flaga", "Godło / herb").forEach { label ->
            composeRule.onAllNodesWithText(label, substring = false).get(0)
                .performScrollTo().assertIsDisplayed()
        }
        listOf("Rozmiar grafiki:", "Przesunięcie poziome:", "Obrót:").forEach { label ->
            composeRule.onAllNodesWithText(label, substring = true).get(0)
                .performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun individualCredentialEditorExposesBackgroundSelectors() {
        openSettingsMenu()
        composeRule.onNodeWithText("Edytuj dane dokumentów").performScrollTo().performClick()
        advanceAfterInteraction()
        expandEditorGroup("Służba zawodowa")
        composeRule.onNodeWithText("Legitymacja kursanta").performScrollTo().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Przejdź do edycji graficznej").performScrollTo().performClick()
        advanceAfterInteraction()

        composeRule.onNodeWithText("Tło legitymacji").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wybierz tło z katalogu").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wczytaj własne tło").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wektorowe tło kafelka dokumentu — wybierz podgląd").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Miniikona kafelka").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Kolor gradientowego tła kafelka — paleta heraldyczna").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Lazur").performScrollTo().assertIsDisplayed()
    }
}
