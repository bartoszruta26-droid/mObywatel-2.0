// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RestoreProgressJournalTest {
    @Test
    fun interruptedRestoreRemainsVisibleUntilExplicitCompletion() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val isolatedName = "restore-journal-test-${java.util.UUID.randomUUID()}"
        val isolated = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                app.getSharedPreferences(isolatedName, mode)
        }
        try {
            assertNull(RestoreProgressJournal.warning(isolated))
            assertThrows(IllegalStateException::class.java) { RestoreProgressJournal.complete(isolated) }
            RestoreProgressJournal.begin(isolated)
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("profil"))
            RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.AUXILIARY_STORES)
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("magazyny dodatkowe"))
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("częściowo"))
            assertThrows(IllegalStateException::class.java) { RestoreProgressJournal.complete(isolated) }
            assertThrows(IllegalStateException::class.java) { RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.VERIFICATION) }
            assertThrows(IllegalStateException::class.java) { RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.PROFILE) }
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("magazyny dodatkowe"))
            RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.PRESENTATION)
            RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.VERIFICATION)
            RestoreProgressJournal.complete(isolated)
            assertNull(RestoreProgressJournal.warning(isolated))
        } finally {
            app.deleteSharedPreferences(isolatedName)
        }
    }

}
