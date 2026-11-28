// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class RemoteGraphicRepositoryInstrumentedTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun allManifestThumbnailsDecodeWithoutNetworkAccess() {
        val root = JSONObject(
            context.assets.open("graphic-thumbnails/manifest.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
        )
        val items = root.getJSONArray("items")
        assertEquals(85, items.length())

        for (index in 0 until items.length()) {
            val item = items.getJSONObject(index)
            val name = item.getString("resource_name")
            val bitmap = RemoteGraphicRepository.thumbnailBitmap(context, name)
            assertNotNull("Brak miniatury dla $name", bitmap)
            bitmap!!.let {
                assertTrue("Miniatura $name jest szersza niż 360 px", it.width <= 360)
                assertTrue("Miniatura $name jest wyższa niż 360 px", it.height <= 360)
                it.recycle()
            }
        }
    }

    @Test
    fun validCachedFullGraphicIsReusedWithoutNetworkAccess() = runBlocking {
        val root = JSONObject(
            context.assets.open("graphic-thumbnails/manifest.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
        )
        val items = root.getJSONArray("items")
        val item = (0 until items.length())
            .map { items.getJSONObject(it) }
            .first { it.getString("resource_name") == "tlo_poziome_oryginal" }

        val resourceId = context.resources.getIdentifier(
            "tlo_poziome_oryginal", "drawable", context.packageName
        )
        assertTrue("Brak pełnowymiarowego domyślnego tła z orłem", resourceId != 0)
        val bytes = context.resources.openRawResource(resourceId).use { it.readBytes() }
        assertEquals(item.getLong("full_bytes"), bytes.size.toLong())

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
        assertEquals(item.getString("full_sha256"), digest)

        val cacheDirectory = File(context.noBackupFilesDir, "remote-graphics").apply { mkdirs() }
        val cacheFile = File(cacheDirectory, "$digest.webp")
        try {
            cacheFile.writeBytes(bytes)
            val resolved = RemoteGraphicRepository.fullGraphicFile(
                context, "tlo_poziome_oryginal"
            )
            assertEquals(cacheFile.canonicalFile, resolved.canonicalFile)
            assertNotNull(
                RemoteGraphicRepository.cachedGraphicBitmap(
                    context, "tlo_poziome_oryginal"
                )
            )
        } finally {
            cacheFile.delete()
        }
    }
}
