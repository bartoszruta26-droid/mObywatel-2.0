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
            RestoreProgressJournal.begin(isolated)
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("profil"))
            RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.AUXILIARY_STORES)
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("magazyny dodatkowe"))
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("częściowo"))
            assertTrue(runCatching { RestoreProgressJournal.complete(isolated) }.isFailure)
            assertNotNull(RestoreProgressJournal.warning(isolated))
            RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.PRESENTATION)
            RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.VERIFICATION)
            RestoreProgressJournal.complete(isolated)
            assertNull(RestoreProgressJournal.warning(isolated))
        } finally {
            app.deleteSharedPreferences(isolatedName)
        }
    }

    @Test
    fun illegalPhaseTransitionsPreserveInterruptionMarker() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val isolatedName = "restore-journal-order-test-${java.util.UUID.randomUUID()}"
        val isolated = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
                app.getSharedPreferences(isolatedName, mode)
        }
        try {
            assertTrue(runCatching { RestoreProgressJournal.complete(isolated) }.isFailure)
            RestoreProgressJournal.begin(isolated)
            assertTrue(runCatching {
                RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.VERIFICATION)
            }.isFailure)
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("profil"))
            RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.AUXILIARY_STORES)
            assertTrue(runCatching {
                RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.PROFILE)
            }.isFailure)
            assertTrue(runCatching {
                RestoreProgressJournal.mark(isolated, RestoreProgressJournal.Phase.AUXILIARY_STORES)
            }.isFailure)
            assertTrue(RestoreProgressJournal.warning(isolated).orEmpty().contains("magazyny dodatkowe"))
        } finally {
            app.deleteSharedPreferences(isolatedName)
        }
    }

}
