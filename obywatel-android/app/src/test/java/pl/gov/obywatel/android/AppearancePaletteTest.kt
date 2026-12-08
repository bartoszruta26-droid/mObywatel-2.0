// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import pl.gov.obywatel.android.ui.theme.obywatelColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AppearancePaletteTest {
    @Test fun coloredThemesApplyDistinctPrimaryAndContainerColors() {
        val modes = listOf("blue", "green", "violet", "amber", "graphite")
        listOf(false, true).forEach { dark ->
            val schemes = modes.map { obywatelColorScheme(it, dark) }
            assertEquals(modes.size, schemes.map { it.primary }.distinct().size)
            assertEquals(modes.size, schemes.map { it.secondaryContainer }.distinct().size)
            assertEquals(modes.size, schemes.map { it.background }.distinct().size)
            schemes.forEach {
                assertEquals(it.primaryContainer, it.secondaryContainer)
                assertEquals(it.primary, it.surfaceTint)
            }
        }
    }

    @Test fun explicitLightAndDarkOverrideSystemPreference() {
        assertEquals(obywatelColorScheme("light", false).background, obywatelColorScheme("light", true).background)
        assertEquals(obywatelColorScheme("dark", false).background, obywatelColorScheme("dark", true).background)
        assertNotEquals(obywatelColorScheme("light", true).background, obywatelColorScheme("dark", false).background)
        assertEquals(obywatelColorScheme("light", false).background, obywatelColorScheme("system", false).background)
        assertEquals(obywatelColorScheme("dark", true).background, obywatelColorScheme("system", true).background)
    }
}
