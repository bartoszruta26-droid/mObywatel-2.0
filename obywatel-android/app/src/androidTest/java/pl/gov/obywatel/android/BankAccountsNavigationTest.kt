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
import androidx.compose.ui.test.onAllNodesWithText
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
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Continuous dashboard tilt sensor updates can prevent Compose/Espresso from becoming idle.
        // Disable this optional visual effect for deterministic navigation tests, then recreate
        // the activity so the preference is applied before the test interacts with the UI.
        check(context.getSharedPreferences("application_appearance", Context.MODE_PRIVATE)
            .edit().putBoolean("document_tile_motion_enabled", false).commit())
        context.getSharedPreferences("document_display_preferences", Context.MODE_PRIVATE)
            .edit().clear().commit()
        check(context.getSharedPreferences("dashboard_document_preferences", Context.MODE_PRIVATE)
            .edit().clear().commit())
        composeRule.activityRule.scenario.recreate()
    }

    private fun openSettingsMenu() {
        enterDemoMode()
        composeRule.onNodeWithContentDescription("Więcej").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ustawienia").performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    private fun expandVisibilityGroup(title: String) {
        composeRule.onNodeWithText(title).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    private fun expandEditorGroup(title: String) {
        composeRule.onNodeWithText(title).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    private fun enterDemoMode() {
        // Plansza z godłem jest wyświetlana przez 1,5 s przed ekranem powitalnym.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Zaloguj się", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        // Przejście do lokalnego trybu demonstracyjnego prowadzi przez dwa ekrany logowania.
        composeRule.onNodeWithText("Zaloguj się", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Zaloguj się", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun documentWalletOpensBankAccountsInReadOnlyMode() {
        // Włącz widoczność rachunków przez rzeczywisty ekran ustawień.
        openSettingsMenu()
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollTo().performClick()
        composeRule.waitForIdle()
        expandVisibilityGroup("Służba finansowa")
        composeRule.onNodeWithTag("document-placement-bank_accounts-dashboard")
            .performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("‹  Powrót do ustawień").performScrollTo().performClick()
        composeRule.waitForIdle()
        // Wróć do pulpitu przez widoczny element nawigacji zamiast polegać
        // na globalnym BackHandler, który zależy od aktywnej podstrony.
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        composeRule.waitForIdle()
        // Karta nawigacyjna „Dokumenty” otwiera pulpit; portfel dokumentów
        // znajduje się pod nagłówkiem „Zarządzaj” na tym pulpicie.
        composeRule.onNodeWithText("Zarządzaj").performScrollTo().performClick()
        composeRule.waitForIdle()
        // Na pulpicie występuje kilka kart „Konta bankowe” (różne miejsca
        // prezentacji tego samego dokumentu). Wybierz pierwszą kartę w sekcji
        // „Zarządzaj”, zamiast wymagać globalnej unikalności tekstu.
        composeRule.onAllNodesWithText("Konta bankowe", substring = false)
            .get(0)
            .performScrollTo()
            .assertHasClickAction()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bank-accounts-screen-title").assertIsDisplayed()
        composeRule.onNodeWithText("Rejestr posiadanych rachunków bankowych (PLN i waluty obce)")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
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
        composeRule.waitForIdle()
        expandEditorGroup("Służba finansowa")
        composeRule.onNodeWithText("Konta bankowe").performScrollTo().performClick()
        composeRule.waitForIdle()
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
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Motyw i kolory").assertIsDisplayed()

        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Wspólny wygląd legitymacji")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun documentIconsCanBeSelectedGloballyAndPerDocument() {
        openSettingsMenu()
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollTo().performClick()
        composeRule.waitForIdle()
        expandVisibilityGroup("Służba osobista")

        composeRule.onNodeWithText("Domyślna ikona dokumentów").assertIsDisplayed()
        composeRule.onNodeWithText("Automatycznie — ikona przypisana do dokumentu").performClick()
        composeRule.onNodeWithText("Karta").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Dowód tożsamości").performScrollTo()
        // Każdy wiersz dokumentu ma własny selektor; drugi odpowiada „Dowód tożsamości”.
        composeRule.onNodeWithTag("document-icon-selector-identity").performScrollTo().performClick()
        composeRule.onNodeWithText("Paszport").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Paszport").assertIsDisplayed()
    }

    @Test
    fun dashboardShowsDocumentsMarkedAsVisibleInBothPlacements() {
        openSettingsMenu()
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollTo().performClick()
        composeRule.waitForIdle()
        expandVisibilityGroup("Służba osobista")
        composeRule.onNodeWithTag("document-placement-passport-dashboard").performScrollTo().performClick()
        expandVisibilityGroup("Służba zawodowa")
        composeRule.onNodeWithTag("document-placement-training-other").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("‹  Powrót do ustawień").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego").performScrollTo().performClick()
        composeRule.waitForIdle()
        // Menu „Więcej” pozostaje wybraną zakładką po zamknięciu ustawień.
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dashboard-document-passport").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard-document-training").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun applicationTileSizeSettingAlsoResizesIdentityDashboardCard() {
        openSettingsMenu()
        composeRule.onNodeWithText("Ustawienia aplikacji").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Małe kafelki").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Powrót do ustawień").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("identity-dashboard-card-small").assertIsDisplayed()
    }

    @Test
    fun sharedCredentialAppearanceExposesIndependentlyEditableGraphicElements() {
        openSettingsMenu()
        composeRule.onNodeWithText("Wspólny wygląd legitymacji").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Wspólny edytor udostępnia te same kontrolki geometrii dla każdego elementu.
        // Sprawdź, że domyślna flaga i godło są osobnymi pozycjami oraz że dostępne są
        // kontrolki skali, przesunięcia i obrotu, zamiast wiązać test ze starymi suwakami.
        composeRule.onNodeWithText("Elementy graficzne legitymacji")
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Elementy graficzne legitymacji").performClick()
        composeRule.waitForIdle()
        listOf("Flaga", "Godło / herb").forEach { label ->
            // Wspólne nazwy występują także w edytorach map reliefu wyżej;
            // testujemy istnienie pozycji, a nie widoczność pierwszego dopasowania,
            // które może należeć do innej sekcji przewijanego panelu.
            composeRule.onAllNodesWithText(label, substring = false).get(0).assertExists()
        }
        // Elementy są domyślnie zwinięte; rozwiń pierwszy, aby sprawdzić
        // rzeczywiste kontrolki geometrii zamiast oczekiwać ich poza edytorem.
        composeRule.onAllNodesWithText("Edytuj", substring = false).get(0)
            .performScrollTo().performClick()
        composeRule.waitForIdle()
        listOf("Rozmiar grafiki:", "Przesunięcie poziome:", "Obrót:").forEach { label ->
            composeRule.onAllNodesWithText(label, substring = true).get(0)
                .performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun individualCredentialEditorExposesBackgroundSelectors() {
        openSettingsMenu()
        composeRule.onNodeWithText("Edytuj dane dokumentów").performScrollTo().performClick()
        composeRule.waitForIdle()
        expandEditorGroup("Służba zawodowa")
        composeRule.onNodeWithText("Legitymacja kursanta").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Przejdź do edycji graficznej").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Tło legitymacji").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wybierz tło z katalogu").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wczytaj własne tło").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Wektorowe tło kafelka dokumentu — wybierz podgląd").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Miniikona kafelka").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Kolor gradientowego tła kafelka — paleta heraldyczna").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Lazur").performScrollTo().assertIsDisplayed()
    }

    private fun openCertificateStudio() {
        openSettingsMenu()
        composeRule.onNodeWithText("Certyfikaty").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Generator certyfikatu PDF").assertIsDisplayed()
    }

    @Test
    fun certificateAppearanceOpensAndReturnsThroughBothSettingsLevels() {
        openCertificateStudio()
        composeRule.onNodeWithTag("certificate-tab-appearance").performScrollTo().performClick()
        composeRule.onNodeWithText("Domyślny wygląd dokumentów").assertIsDisplayed()
        composeRule.onNodeWithText("Wygląd zaświadczenia").performScrollTo().performClick()
        composeRule.onNodeWithText("Wspólny wygląd zaświadczenia").assertIsDisplayed()
        composeRule.onNodeWithText("‹  Powrót do domyślnego wyglądu").performClick()
        composeRule.onNodeWithText("Domyślny wygląd dokumentów").assertIsDisplayed()
        composeRule.onNodeWithText("‹  Powrót do ustawień").performClick()
        composeRule.onNodeWithText("Generator certyfikatu PDF").assertIsDisplayed()
    }

    @Test
    fun certificateTabsRemainReachableThroughHorizontalScrolling() {
        openCertificateStudio()
        val tabs = listOf(
            "resources" to "Baza zasobów",
            "signatures" to "Podpisy do zaświadczeń",
            "signature" to "Generator tekstu do wektorowego SVG",
            "stamp" to "Generator własnej pieczęci graficznej",
            "x509" to "Certyfikaty X.509 i klucze",
            "generator" to "Generator certyfikatu PDF"
        )
        tabs.forEach { (id, heading) ->
            composeRule.onNodeWithTag("certificate-tab-$id").performScrollTo().performClick()
            composeRule.onNodeWithText(heading).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun savedStackCanBeSeparatedUsingAccessibleManagementAction() {
        openSettingsMenu()
        composeRule.onNodeWithText("Widoczność dokumentów").performScrollTo().performClick()
        expandVisibilityGroup("Służba osobista")
        composeRule.onNodeWithTag("document-placement-passport-dashboard").performScrollTo().performClick()
        expandVisibilityGroup("Służba zawodowa")
        composeRule.onNodeWithTag("document-placement-training-dashboard").performScrollTo().performClick()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("dashboard_document_preferences", Context.MODE_PRIVATE)
        check(prefs.edit().putString("document_stacks", "passport,training").commit())

        composeRule.onNodeWithText("‹  Powrót do ustawień").performScrollTo().performClick()
        composeRule.onNodeWithText("‹  Powrót do ekranu głównego").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("Dokumenty").performClick()
        composeRule.onNodeWithTag("stack-card-passport", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stack-card-training", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("dashboard-document-training").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Zarządzaj stosem dokumentów")
            .performScrollTo().performClick()
        composeRule.onNodeWithTag("expanded-document-stack").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rozdziel stos").performScrollTo().performClick()
        composeRule.onNodeWithTag("dashboard-document-passport").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard-document-training").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("expanded-document-stack").assertDoesNotExist()
        composeRule.runOnIdle {
            assertTrue(prefs.getString("document_stacks", "").orEmpty().isEmpty())
        }
    }

    @Test
    fun systemBackReturnsThroughCertificateAppearanceHierarchy() {
        openCertificateStudio()
        composeRule.onNodeWithTag("certificate-tab-appearance").performScrollTo().performClick()
        composeRule.onNodeWithText("Wygląd zaświadczenia").performScrollTo().performClick()
        composeRule.onNodeWithText("Wspólny wygląd zaświadczenia").assertIsDisplayed()

        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Domyślny wygląd dokumentów").assertIsDisplayed()
        composeRule.onNodeWithText("Wygląd legitymacji").performScrollTo().performClick()
        composeRule.onNodeWithText("‹  Powrót do wyglądu dokumentów").performScrollTo().assertIsDisplayed()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Domyślny wygląd dokumentów").assertIsDisplayed()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Generator certyfikatu PDF").assertIsDisplayed()
    }
}
