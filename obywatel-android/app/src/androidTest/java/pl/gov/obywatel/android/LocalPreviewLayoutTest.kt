// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test

class LocalPreviewLayoutTest {
    @get:Rule val composeRule = createComposeRule()

    private val context get() = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
    private val notice get() = localCredentialPreviewNotice(context,
        androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0]?.language ?: "pl")

    @Test fun bundledNoticeIncludesFullStatusInEverySupportedLanguageAndFallsBack() {
        val labels = context.assets.open("content/credential_preview_notice.json")
            .bufferedReader(Charsets.UTF_8).use { org.json.JSONObject(it.readText()) }
            .getJSONObject("translations")
        val expected = mapOf("pl" to "WZÓR • Dokument nieurzędowy — nie potwierdza autentyczności, tożsamości ani uprawnień.",
            "en" to "SPECIMEN • Unofficial document — does not verify authenticity, identity or entitlement.",
            "de" to "MUSTER • Nichtamtliches Dokument — kein Nachweis der Echtheit, Identität oder Berechtigung.",
            "uk" to "ЗРАЗОК • Неофіційний документ — не підтверджує справжність, особу чи повноваження.")
        expected.forEach { (lang, label) ->
            org.junit.Assert.assertEquals(label, localCredentialPreviewNotice(context, lang))
        }
        org.junit.Assert.assertEquals(10, labels.length())
        org.junit.Assert.assertEquals(LOCAL_CREDENTIAL_PREVIEW_NOTICE_PL, localCredentialPreviewNotice(context, "zz"))
    }

    // A deliberately fictitious sample: no real personal data, no institutional marks,
    // no actual document number, no validity assertion and no sharing actions.
    @Composable
    private fun Sample(orientation: String, key: String, width: Int = 240) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.width(width.dp)) {
                UnifiedCredentialCard(
                    documentKey = key,
                    title = "WZÓR TESTOWY",
                    subtitle = "DANE FIKCYJNE",
                    holderName = "PRÓBA",
                    fields = emptyList(),
                    settings = LegitimacyPreviewSettings(
                        orientation = orientation,
                        showBackground = false,
                        showPhoto = false,
                        showFlag = false,
                        showCrest = false,
                        showLogo = false,
                        showHologram = false,
                        hologramAssetId = "",
                        graphicElementsConfigured = true,
                        visibleFieldsConfigured = true
                    ),
                    validity = null
                )
            }
        }
    }

    private fun assertNoticeAndStaticControl() {
        composeRule.onNodeWithTag("local-credential-preview-notice").performScrollTo().assertIsDisplayed().assertTextEquals(notice)
        composeRule.onNodeWithText("Animuj").performScrollTo().assertIsDisplayed()
    }

    @Test fun portraitSampleKeepsPermanentLocalNotice() {
        composeRule.setContent { MaterialTheme { Sample("PIONOWA", "__sample_test_a") } }
        assertNoticeAndStaticControl()
    }

    @Test fun landscapeSampleKeepsPermanentLocalNotice() {
        composeRule.setContent { MaterialTheme { Sample("POZIOMA", "__sample_test_b") } }
        assertNoticeAndStaticControl()
    }

    @Test fun changingOrientationKeepsNoticeAndStaticControl() {
        val orientation = mutableStateOf("PIONOWA")
        composeRule.setContent { MaterialTheme { Sample(orientation.value, "__sample_test_c") } }
        assertNoticeAndStaticControl()
        composeRule.runOnIdle { orientation.value = "POZIOMA" }
        assertNoticeAndStaticControl()
    }

    @Test fun switchingFictitiousSamplesKeepsLocalNotice() {
        val key = mutableStateOf("__sample_test_d")
        composeRule.setContent { MaterialTheme { Sample("POZIOMA", key.value) } }
        assertNoticeAndStaticControl()
        composeRule.runOnIdle { key.value = "__sample_test_e" }
        assertNoticeAndStaticControl()
    }

    @Test fun themeAndWidthChangeKeepNoticeAndStaticControl() {
        val dark = mutableStateOf(false)
        val width = mutableStateOf(260)
        composeRule.setContent {
            MaterialTheme(colorScheme = if (dark.value) darkColorScheme() else lightColorScheme()) {
                Sample("POZIOMA", "__sample_test_f", width.value)
            }
        }
        assertNoticeAndStaticControl()
        composeRule.runOnIdle {
            dark.value = true
            width.value = 220
        }
        assertNoticeAndStaticControl()
    }
}
