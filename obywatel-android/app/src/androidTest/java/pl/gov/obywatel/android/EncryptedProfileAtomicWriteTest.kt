// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.ContextWrapper
import android.util.AtomicFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedProfileAtomicWriteTest {
    @Test
    fun failedReplacementDoesNotDestroyPriorEncryptedProfile() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val directory = File(app.cacheDir, "profile-atomic-${java.util.UUID.randomUUID()}")
        check(directory.mkdirs())
        val isolated = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir(): File = directory
        }
        try {
            val first = mapOf("firstNames" to "Test", "notes" to "poprzedni zapis")
            DemoIdentityStore.save(isolated, first)
            assertEquals(first, DemoIdentityStore.loadStrict(isolated))
            assertThrows(IllegalArgumentException::class.java) {
                DemoIdentityStore.save(isolated, first + ("invalid/key" to "test"))
            }
            assertEquals(first, DemoIdentityStore.loadStrict(isolated))
            val atomic = AtomicFile(File(directory, "identity_profile.enc"))
            val interrupted = atomic.startWrite()
            try {
                interrupted.write(byteArrayOf(1, 2, 3))
            } finally {
                atomic.failWrite(interrupted)
            }
            assertEquals(first, DemoIdentityStore.loadStrict(isolated))
            val second = first + ("notes" to "nowy zapis")
            DemoIdentityStore.save(isolated, second)
            assertEquals(second, DemoIdentityStore.loadStrict(isolated))
        } finally {
            directory.deleteRecursively()
        }
    }
}
