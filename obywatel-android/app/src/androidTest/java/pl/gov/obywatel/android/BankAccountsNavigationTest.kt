// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Before

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.SemanticsNodeInteraction
import org.junit.Rule
import org.junit.Test

class BankAccountsNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetDocumentDisplayPreferences() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Dashboard tilt listens to the emulator rotation sensor. Sensor callbacks
        // continuously update Compose state and are unrelated to these navigation
        // tests, so disable that optional effect before recreating the activity.
        ApplicationAppearanceStore.save(context, ApplicationAppearanceStore.load(context).copy(documentTileMotionEnabled = false))
        check(!ApplicationAppearanceStore.load(context).documentTileMotionEnabled)
        context.getSharedPreferences("document_display_preferences", Context.MODE_PRIVATE)
            .edit().clear().commit()
        android.util.AtomicFile(java.io.File(context.filesDir, "document_visibility.json")).delete()
        composeRule.activityRule.scenario.recreate()
        composeRule.mainClock.autoAdvance = false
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
        composeRule.onNodeWithText("Ustawienia").performScrollToWithClock().performClick()
        advanceAfterInteraction(1_000)
        waitForText("Narzędzia")
    }

    private fun openSettingsGroup(title: String) {
        composeRule.onNodeWithText(title).performScrollToWithClock().performClick()
        advanceAfterInteraction()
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

    private fun waitForTagNotDisplayed(tag: String, timeoutMillis: Long = 5_000) {
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            runCatching {
                composeRule.onNodeWithTag(tag).assertIsDisplayed()
                false
            }.getOrDefault(true)
        }
    }

    private fun waitForContentDescription(description: String, timeoutMillis: Long = 5_000) {
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitUntil(timeoutMillis = timeoutMillis) {
            composeRule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Scroll actions may animate; let the Compose clock advance only for the finite scroll. */
    private fun SemanticsNodeInteraction.performScrollToWithClock(): SemanticsNodeInteraction {
        val previousAutoAdvance = composeRule.mainClock.autoAdvance
        composeRule.mainClock.autoAdvance = true
        return try {
            performScrollTo()
        } finally {
            composeRule.mainClock.autoAdvance = previousAutoAdvance
        }
    }

    private fun advanceAfterInteraction(durationMillis: Long = 1_000) {
        // Przesuwamy wyłącznie zegar testowy; nie czekamy na globalną bezczynność
        // drzewa Compose, która może nigdy nie wystąpić przy animacjach ciągłych.
        composeRule.mainClock.advanceTimeBy(durationMillis)
    }

    private fun expandVisibilityGroup(title: String) {
        composeRule.onNodeWithText(title).performScrollToWithClock().performClick()
        advanceAfterInteraction()
    }

    private fun expandEditorGroup(title: String) {
        composeRule.onNodeWithText(title).performScrollToWithClock().performClick()
        advanceAfterInteraction()
    }

    private fun enterDemoMode() {
        // Ekran powitalny może być poprzedzony systemową planszą startową.
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Kontynuuj", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Ręczny zegar musi przejść przez animację zmiany ekranu po każdym kliknięciu.
        // Bez przesunięcia zegara testowego przejście animacji nie zostanie zakończone.
        composeRule.onNodeWithText("Kontynuuj", useUnmergedTree = true).performClick()
        composeRule.mainClock.advanceTimeBy(2_000)

        // Drugi ekran wyświetla pole PIN także bez skonfigurowanego PIN-u.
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
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba finansowa")
        composeRule.onNodeWithTag("document-placement-bank_accounts-dashboard")
            .performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ustawień").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        // Wróć do pulpitu przez widoczny element nawigacji zamiast polegać
        // na globalnym BackHandler, który zależy od aktywnej podstrony.
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego")
            .performScrollToWithClock()
            .performClick()
        waitForContentDescription("Dokumenty")

        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        // Karta nawigacyjna „Dokumenty” otwiera pulpit; portfel dokumentów
        // znajduje się pod nagłówkiem „Zarządzaj” na tym pulpicie.
        waitForText("Zarządzaj")
        composeRule.onNodeWithText("Zarządzaj").performScrollToWithClock().performClick()
        waitForText("Konta bankowe")
        // Na pulpicie występuje kilka kart „Konta bankowe” (różne miejsca
        // prezentacji tego samego dokumentu). Wybierz pierwszą kartę w sekcji
        // „Zarządzaj”, zamiast wymagać globalnej unikalności tekstu.
        composeRule.onAllNodesWithText("Konta bankowe", substring = false)
            .get(0)
            .performScrollToWithClock()
            .assertHasClickAction()
            .performClick()
        waitForTag("bank-accounts-screen-title")
        composeRule.onNodeWithTag("bank-accounts-screen-title").assertIsDisplayed()
        expandVisibilityGroup("Majątek i gospodarka Rodu")
        composeRule.onNodeWithText("Rejestr posiadanych rachunków bankowych (PLN i waluty obce)")
            .performScrollToWithClock()
            .performClick()
        waitForText("Podgląd wyłącznie do odczytu. Zmiana danych jest dostępna w Więcej → Ustawienia → konkretny dokument.")
        composeRule.onNodeWithText(
            "Podgląd wyłącznie do odczytu. Zmiana danych jest dostępna w Więcej → Ustawienia → konkretny dokument."
        ).performScrollToWithClock().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Dodaj rachunek").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Zapisz dane").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun settingsExposeRequestedFunctionalGroups() {
        openSettingsMenu()
        composeRule.onNodeWithTag("settings-edit-all-documents").assertDoesNotExist()
        openSettingsGroup("Komunikacja i integracje")
        composeRule.onNodeWithText("Klienci sieci Tor").performScrollToWithClock().assertIsDisplayed()
        openSettingsGroup("Komunikacja i integracje")
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Rachunki", substring = false).performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithTag("settings-edit-all-documents").assertDoesNotExist()
        openSettingsGroup("Wygląd aplikacji")
        openSettingsGroup("Narzędzia")
        composeRule.onNodeWithTag("settings-edit-all-documents").performScrollToWithClock().assertIsDisplayed()
    }

    @Test
    fun settingsOpenDedicatedBankAccountEditorFromDocumentCatalog() {
        openSettingsMenu()
        openSettingsGroup("Narzędzia")
        composeRule.onNodeWithText("Edytuj dane dokumentów").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandEditorGroup("Służba finansowa")
        composeRule.onNodeWithText("Konta bankowe").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        // Potwierdź, że otwarto bezpośrednio dedykowany formularz rejestru rachunków,
        // a nie katalog dokumentów ani sam podgląd.
        composeRule.onNodeWithText("Rachunek bankowy 1").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Numer rachunku / IBAN").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Waluta (np. PLN, EUR, USD, CHF)").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Zapisz zmiany").performScrollToWithClock().assertIsDisplayed()
        composeRule.onAllNodesWithText("Edytuj wygląd graficzny").get(0).performScrollToWithClock().assertIsDisplayed()
    }

    @Test
    fun androidBackReturnsFromApplicationAppearanceToSettingsMenu() {
        openSettingsMenu()
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Ustawienia aplikacji").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Motyw i kolory").performScrollToWithClock().assertIsDisplayed()

        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        advanceAfterInteraction()

        // Back collapses the embedded form; the parent settings group stays open.
        composeRule.onNodeWithText("Motyw i kolory").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-inline-appearance").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Wspólny wygląd legitymacji")
            .performScrollToWithClock()
            .assertIsDisplayed()
    }

    @Test
    fun documentIconsCanBeSelectedGloballyAndPerDocument() {
        openSettingsMenu()
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba osobista")

        expandVisibilityGroup("Wygląd kafelków w oknie Dokumenty")
        composeRule.onNodeWithText("Domyślna ikona dokumentów").performScrollToWithClock().assertIsDisplayed()
        val defaultIconOption = "Automatycznie — ikona przypisana do dokumentu"
        // Stable tags distinguish the global selector from its popup item.
        // Text matching is ambiguous while a DropdownMenu is expanded.
        composeRule.onNodeWithTag("document-default-icon-selector").performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithTag("document-default-icon-option-lib_ic_credit_card")
            .assertIsDisplayed()
            .performClick()
        advanceAfterInteraction()
        waitForTagNotDisplayed("document-default-icon-option-lib_ic_credit_card")
        composeRule.onNodeWithTag("document-default-icon-selector").assertTextEquals("Karta")

        // Restore the automatic default and wait until the popup is no longer displayed.
        composeRule.onNodeWithTag("document-default-icon-selector").performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithTag("document-default-icon-option-automatic")
            .assertIsDisplayed()
            .performClick()
        advanceAfterInteraction()
        waitForTagNotDisplayed("document-default-icon-option-automatic")
        composeRule.onNodeWithTag("document-default-icon-selector").assertTextEquals(defaultIconOption)

        // Use a document-specific option tag; the same visible label can occur elsewhere.
        composeRule.onNodeWithTag("document-icon-selector-identity")
            .performScrollToWithClock()
            .assertIsDisplayed()
            .performClick()
        advanceAfterInteraction()
        val passportOption = "document-icon-option-identity-documents_passport"
        waitForTag(passportOption)
        composeRule.onNodeWithTag(passportOption).assertIsDisplayed().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithTag("document-icon-selector-identity").assertTextEquals("Paszport")
    }

    @Test
    fun dashboardShowsDocumentsMarkedAsVisibleInBothPlacements() {
        openSettingsMenu()
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba osobista")
        composeRule.onNodeWithTag("document-placement-passport-dashboard").performScrollToWithClock().performClick()
        expandVisibilityGroup("Służba zawodowa")
        composeRule.onNodeWithTag("document-placement-training-other").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ustawień").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego").performScrollToWithClock().performClick()
        waitForContentDescription("Dokumenty")
        // Menu „Więcej” pozostaje wybraną zakładką po zamknięciu ustawień.
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        waitForTag("dashboard-document-passport")

        composeRule.onNodeWithTag("dashboard-document-passport").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard-document-training").performScrollToWithClock().assertIsDisplayed()
    }

    @Test
    fun identityTileIsInsideSelectedDocumentSectionAndCanBeHidden() {
        openSettingsMenu()
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba osobista")
        composeRule.onNodeWithTag("document-placement-identity-other").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        waitForTag("dashboard-other-documents-heading")
        composeRule.onNodeWithTag("dashboard-other-documents-heading").assertExists()
        val cards = composeRule.onAllNodesWithTag("identity-dashboard-card-large").fetchSemanticsNodes() +
            composeRule.onAllNodesWithTag("identity-dashboard-card-small").fetchSemanticsNodes() +
            composeRule.onAllNodesWithTag("identity-dashboard-card-list").fetchSemanticsNodes()
        org.junit.Assert.assertEquals(1, cards.size)
        val heading = composeRule.onNodeWithTag("dashboard-other-documents-heading").fetchSemanticsNode()
        org.junit.Assert.assertTrue(cards.single().positionInRoot.y >= heading.positionInRoot.y)
        composeRule.onNodeWithText("Więcej").performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Ustawienia").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Służba osobista")
        composeRule.onNodeWithTag("document-placement-identity-hidden").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        advanceAfterInteraction()
        listOf("large", "small", "list").forEach { style ->
            composeRule.onNodeWithTag("identity-dashboard-card-$style").assertDoesNotExist()
        }
    }

    @Test
    fun applicationTileSizeSettingAlsoResizesIdentityDashboardCard() {
        openSettingsMenu()
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Ustawienia aplikacji").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Rozmiar kafelków dokumentów i usług")
        composeRule.onNodeWithText("Małe kafelki").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Powrót do ustawień").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego").performScrollToWithClock().performClick()
        waitForContentDescription("Dokumenty")
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        waitForTag("identity-dashboard-card-small")

        composeRule.onNodeWithTag("identity-dashboard-card-small").assertIsDisplayed()
    }

    @Test
    fun sharedCredentialAppearanceExposesIndependentlyEditableGraphicElements() {
        openSettingsMenu()
        openSettingsGroup("Wygląd aplikacji")
        composeRule.onNodeWithText("Wspólny wygląd legitymacji").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandVisibilityGroup("Warstwy i rozmieszczenie grafik")
        waitForText("Elementy graficzne legitymacji")

        // Wspólny edytor udostępnia te same kontrolki geometrii dla każdego elementu.
        // Sprawdź, że domyślna flaga i godło są osobnymi pozycjami oraz że dostępne są
        // kontrolki skali, przesunięcia i obrotu, zamiast wiązać test ze starymi suwakami.
        composeRule.onNodeWithText("Elementy graficzne legitymacji")
            .performScrollToWithClock().assertIsDisplayed()
        listOf("Flaga", "Godło / herb").forEach { label ->
            // Wspólne nazwy występują także w edytorach map reliefu wyżej;
            // testujemy istnienie pozycji, a nie widoczność pierwszego dopasowania,
            // które może należeć do innej sekcji przewijanego panelu.
            composeRule.onAllNodesWithText(label, substring = false).get(0).assertExists()
        }
        // Elementy są domyślnie zwinięte; rozwiń pierwszy, aby sprawdzić
        // rzeczywiste kontrolki geometrii zamiast oczekiwać ich poza edytorem.
        composeRule.onAllNodesWithText("Rozwiń", substring = false).get(0)
            .performScrollToWithClock().performClick()
        advanceAfterInteraction()
        listOf("Rozmiar grafiki:", "Przesunięcie poziome:", "Obrót:").forEach { label ->
            composeRule.onAllNodesWithText(label, substring = true).get(0)
                .performScrollToWithClock().assertIsDisplayed()
        }
    }

    @Test
    fun individualCredentialEditorExposesBackgroundSelectors() {
        openSettingsMenu()
        openSettingsGroup("Narzędzia")
        composeRule.onNodeWithText("Edytuj dane dokumentów").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        expandEditorGroup("Służba zawodowa")
        composeRule.onNodeWithText("Legitymacja kursanta").performScrollToWithClock().performClick()
        advanceAfterInteraction()
        composeRule.onNodeWithText("Przejdź do edycji graficznej").performScrollToWithClock().performClick()
        advanceAfterInteraction()

        expandVisibilityGroup("Tła legitymacji i kafelków")
        composeRule.onNodeWithText("Tło legitymacji").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Wybierz tło z katalogu").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Wczytaj własne tło").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Wektorowe tło kafelka dokumentu — wybierz podgląd").performScrollToWithClock().assertIsDisplayed()
        expandVisibilityGroup("Miniikony kafelków")
        composeRule.onNodeWithText("Miniikona kafelka").performScrollToWithClock().assertIsDisplayed()
        expandVisibilityGroup("Paleta kolorów kafelków")
        composeRule.onNodeWithText("Kolor gradientowego tła kafelka — paleta heraldyczna").performScrollToWithClock().assertIsDisplayed()
        composeRule.onNodeWithText("Lazur").performScrollToWithClock().assertIsDisplayed()
    }
}
