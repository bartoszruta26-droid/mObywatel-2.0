// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DocumentAppearancePersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val appearancePrefs get() = context.getSharedPreferences("certificate_appearance_preferences", Context.MODE_PRIVATE)
    private val modePrefs get() = context.getSharedPreferences("document_presentation_preferences", Context.MODE_PRIVATE)

    @Before
    @After
    fun resetAppearanceFixtures() {
        check(appearancePrefs.edit().clear().commit())
        check(modePrefs.edit().clear().commit())
    }

    @Test
    fun missingAppearancePreferencesUseDefaultTemplate() {
        assertEquals(CertificateAppearance(), CertificateAppearanceStore.load(context))
        assertEquals(DocumentPresentationMode.LEGITIMACY, loadDefaultDocumentPresentationMode(context))
    }

    @Test
    fun savedAppearanceRoundTripsEveryUserFacingOption() {
        val appearance = CertificateAppearance(
            heading = "PRZYKŁAD",
            issuerCaption = "Organizacja testowa",
            accentColor = "#173B63",
            showIssueDate = false,
            showSignature = false,
            showSeal = false,
            footer = "Tekst testowy"
        )
        CertificateAppearanceStore.save(context, appearance)
        assertEquals(appearance, CertificateAppearanceStore.load(context))
    }

    @Test
    fun malformedStoredColorAndBlankLabelsFallBackToDefaults() {
        check(appearancePrefs.edit().putString("accentColor", "invalid")
            .putString("heading", " ").putString("issuerCaption", "").commit())
        val actual = CertificateAppearanceStore.load(context)
        val defaults = CertificateAppearance()
        assertEquals(defaults.accentColor, actual.accentColor)
        assertEquals(defaults.heading, actual.heading)
        assertEquals(defaults.issuerCaption, actual.issuerCaption)
    }

    @Test
    fun textLimitsSurviveSavingAndReloading() {
        CertificateAppearanceStore.save(context, CertificateAppearance(
            heading = "A".repeat(90), issuerCaption = "B".repeat(80), footer = "C".repeat(250)
        ))
        val actual = CertificateAppearanceStore.load(context)
        assertEquals("A".repeat(64), actual.heading)
        assertEquals("B".repeat(48), actual.issuerCaption)
        assertEquals("C".repeat(180), actual.footer)
    }

    @Test
    fun invalidColorIsRejectedWithoutReplacingPreviousAppearance() {
        val saved = CertificateAppearance(accentColor = "#173B63", showSeal = false)
        CertificateAppearanceStore.save(context, saved)
        assertTrue(runCatching {
            CertificateAppearanceStore.save(context, saved.copy(accentColor = "invalid"))
        }.isFailure)
        assertEquals(saved, CertificateAppearanceStore.load(context))
        assertFalse(CertificateAppearanceStore.load(context).showSeal)
    }

    @Test
    fun presentationModePersistsAcrossReloadAndRecoversUnknownValues() {
        for (mode in DocumentPresentationMode.entries) {
            saveDefaultDocumentPresentationMode(context, mode)
            assertEquals(mode, loadDefaultDocumentPresentationMode(context))
        }
        check(modePrefs.edit().putString("default_mode", "unknown-mode").commit())
        assertEquals(DocumentPresentationMode.LEGITIMACY, loadDefaultDocumentPresentationMode(context))
    }
}
