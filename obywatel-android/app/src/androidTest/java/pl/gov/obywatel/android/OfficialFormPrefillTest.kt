// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class OfficialFormPrefillTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun changingTheTargetDiscardsAnUnapprovedProposal() {
        val records = mapOf("large_family" to mapOf("f0" to "Osoba Testowa"))
        val local = mutableStateMapOf<String, String>()
        val targetId = mutableStateOf("fixture-a")
        val labels = mutableStateOf(listOf("Imię i nazwisko"))
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OfficialFormPrefill(targetId.value, labels.value, records, local) {}
                }
            }
        }
        fun propose() {
            compose.onNodeWithText("Uzupełnij dane osobowe z dokumentu").performClick()
            compose.onNodeWithText("Karta Dużej Rodziny").performClick()
            compose.onNodeWithText("Potwierdź pole").performScrollTo().performClick()
        }
        propose()
        compose.runOnIdle { targetId.value = "fixture-b" }
        compose.onNodeWithText("Zatwierdź sprawdzony projekt").assertDoesNotExist()
        propose()
        compose.runOnIdle { labels.value = listOf("Numer sprawy", "Imię i nazwisko") }
        compose.onNodeWithText("Zatwierdź sprawdzony projekt").assertDoesNotExist()
        compose.runOnIdle { assertEquals(emptyMap<String, String>(), local.toMap()) }
    }

    @Test
    fun onlyApprovedProposalUpdatesLocalEditor() {
        val records = mapOf("large_family" to mapOf("f0" to "Osoba Testowa"))
        val local = mutableStateMapOf("other" to "Zachowaj")
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OfficialFormPrefill("fixture", listOf("Imię i nazwisko"), records, local) {}
                }
            }
        }

        fun chooseSource() {
            compose.onNodeWithText("Uzupełnij dane osobowe z dokumentu").performClick()
            compose.onNodeWithText("Karta Dużej Rodziny").performClick()
        }

        chooseSource()
        compose.onNodeWithText("Zatwierdź sprawdzony projekt").assertIsNotEnabled()
        compose.onNodeWithText("Odrzuć propozycję").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(mapOf("other" to "Zachowaj"), local.toMap()) }

        chooseSource()
        compose.onNodeWithText("Potwierdź pole").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(mapOf("other" to "Zachowaj"), local.toMap()) }
        compose.onNodeWithText("Zatwierdź sprawdzony projekt").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(mapOf("other" to "Zachowaj", "f0" to "Osoba Testowa"), local.toMap())
            assertEquals(mapOf("f0" to "Osoba Testowa"), records.getValue("large_family"))
        }
    }
}
