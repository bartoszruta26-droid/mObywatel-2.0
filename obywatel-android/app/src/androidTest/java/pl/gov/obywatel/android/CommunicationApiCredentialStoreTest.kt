// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.security.KeyStore
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CommunicationApiCredentialStoreTest {
    @Test fun encryptedProfilesAreIndependentAndBoundToExactEndpoint() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val id = UUID.randomUUID().toString()
        val directory = File(app.cacheDir, "api-credential-test-$id")
        check(directory.mkdirs())
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir(): File = directory
        }
        val alias = "owd.test.api-credential.$id"
        val file = File(directory, "api.enc")
        fun store() = CommunicationApiCredentialStore(EncryptedFieldMapStore(alias, file.name))
        val endpoint = "https://example.invalid/api/"
        try {
            val first = store()
            for (service in CommunicationApiService.entries) {
                val secret = "synthetic-fixture-${service.name}-Aa09"
                first.save(context, CommunicationApiProfile(service, endpoint, secret))
            }
            val reopened = store()
            for (service in CommunicationApiService.entries) {
                val secret = "synthetic-fixture-${service.name}-Aa09"
                assertEquals(secret, reopened.loadForEndpoint(context, service, endpoint)?.secret)
                assertEquals(endpoint, reopened.savedEndpoint(context, service))
                assertNull(reopened.loadForEndpoint(context, service, "https://other.invalid/api/"))
                assertNull(reopened.loadForEndpoint(context, service, "https://example.invalid/other/"))
                assertFalse(file.readBytes().toString(Charsets.ISO_8859_1).contains(secret))
            }
            reopened.clear(context, CommunicationApiService.MOODLE)
            assertNull(reopened.loadForEndpoint(context, CommunicationApiService.MOODLE, endpoint))
            assertNull(reopened.savedEndpoint(context, CommunicationApiService.MOODLE))
            assertEquals(endpoint, reopened.savedEndpoint(context, CommunicationApiService.JOOMLA))
            assertNotNull(reopened.loadForEndpoint(context, CommunicationApiService.JOOMLA, endpoint))
            assertNotNull(reopened.loadForEndpoint(context, CommunicationApiService.AI, endpoint))
            assertEquals("synthetic-fixture-AI_GATEWAY-Aa09",
                reopened.loadForEndpoint(context, CommunicationApiService.AI_GATEWAY, endpoint)?.secret)
            reopened.clear(context, CommunicationApiService.AI)
            assertNull(reopened.loadForEndpoint(context, CommunicationApiService.AI, endpoint))
            assertNotNull(reopened.loadForEndpoint(context, CommunicationApiService.AI_GATEWAY, endpoint))
        } finally {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
            directory.deleteRecursively()
        }
    }
}
