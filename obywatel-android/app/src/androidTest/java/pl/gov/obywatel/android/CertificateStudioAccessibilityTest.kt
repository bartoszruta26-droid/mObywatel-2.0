// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import pl.gov.obywatel.android.ui.theme.ObywatelTheme

class CertificateStudioAccessibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lastCertificateTabRemainsReachableAtDoubleFontScale() {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                ObywatelTheme { CertificateStudioScreen(onBack = {}) }
            }
        }
        composeRule.onNodeWithTag("certificate-tab-x509").performScrollTo().performClick()
        composeRule.onNodeWithText("Certyfikaty X.509 i klucze").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("certificate-tab-generator").performScrollTo().performClick()
        composeRule.onNodeWithText("Generator certyfikatu PDF").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun selectedCertificateSectionSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            ObywatelTheme { CertificateStudioScreen(onBack = {}) }
        }
        composeRule.onNodeWithTag("certificate-tab-resources").performScrollTo().performClick()
        composeRule.onNodeWithText("Baza zasobów").performScrollTo().assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Baza zasobów").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun certificatePreviewInsideScrollableSettingsShowsFooterWithoutNestedScrollCrash() {
        composeRule.setContent {
            ObywatelTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DocumentCertificatePreview(
                        documentKey = "test-template", title = "Podgląd testowy",
                        subtitle = "Przykładowy wystawca", holderName = "Osoba testowa",
                        fields = List(12) { Triple("field-$it", "Pole $it", "Wartość $it") },
                        appearanceOverride = CertificateAppearance(footer = "Stopka testowa")
                    )
                }
            }
        }
        composeRule.onNodeWithText("Stopka testowa").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun certificatePreviewInBoundedHostCanScrollToFooter() {
        composeRule.setContent {
            ObywatelTheme {
                Box(Modifier.height(260.dp)) {
                    DocumentCertificatePreview(
                        documentKey = "test-template", title = "Podgląd testowy",
                        subtitle = "Przykładowy wystawca", holderName = "Osoba testowa",
                        fields = List(12) { Triple("field-$it", "Pole $it", "Wartość $it") },
                        appearanceOverride = CertificateAppearance(footer = "Stopka testowa")
                    )
                }
            }
        }
        composeRule.onNodeWithText("Stopka testowa").performScrollTo().assertIsDisplayed()
    }
}
