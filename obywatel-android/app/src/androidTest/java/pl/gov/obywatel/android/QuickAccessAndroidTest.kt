// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test

class QuickAccessAndroidTest {
    @Test fun widgetActionsAreDistinctAndPrivate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val routes = QuickDestination.entries
        assertEquals(6, routes.map { it.button }.distinct().size)
        assertEquals(6, routes.map { it.pending(context) }.distinct().size)
        for (route in routes) {
            val destination = route.launch(context)
            assertFalse(context.packageManager.getActivityInfo(requireNotNull(destination.component),0).exported)
            assertNull(destination.data)
            assertNull(destination.extras)
            assertEquals(route.action, destination.action)
        }
    }
}
