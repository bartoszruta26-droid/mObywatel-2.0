// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MailInboxViewPreferencesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun nonPersonalViewPreferencesSurviveStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val view = rememberMailInboxViewPreferences()
            Column {
                Text("Unread: " + view.unreadOnly)
                Text("Order: " + view.order.name)
                Button(onClick = {
                    view.unreadOnly = true
                    view.order = MailInboxOrder.OLDEST
                }) { Text("Change") }
                Button(onClick = { view.reset() }) { Text("Reset") }
            }
        }
        compose.onNodeWithText("Unread: false").assertIsDisplayed()
        compose.onNodeWithText("Order: NEWEST").assertIsDisplayed()
        compose.onNodeWithText("Change").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Unread: true").assertIsDisplayed()
        compose.onNodeWithText("Order: OLDEST").assertIsDisplayed()
        compose.onNodeWithText("Reset").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Unread: false").assertIsDisplayed()
        compose.onNodeWithText("Order: NEWEST").assertIsDisplayed()
    }
}
