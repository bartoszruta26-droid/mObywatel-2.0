// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class ResumableModelDownloaderTest {
    @get:Rule val folder = TemporaryFolder()

    private val bytes = "abcdef".toByteArray()
    private val strongTag = "\"v1\""

    private fun model(payload: ByteArray = bytes, id: String = "demo", version: String = "1.0") =
        AiModelDescriptor(
            id = id, version = version, task = AiModelTask.LLM, displayName = "Test",
            languages = setOf("pl"), runtimeId = "test-runtime", artifactFormat = "GGUF",
            artifactSizeBytes = payload.size.toLong(),
            sha256 = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) },
            minimumRamBytes = null, requiredAbis = emptySet(), licenseId = "Apache-2.0",
            sourceUri = "https://models.example.org/model.gguf", capabilities = emptySet()
        )

    private data class Response(val status: Int, val headers: Map<String, String>, val body: ByteArray)

    private class FakeConnection(url: URL, private val reply: Response) : HttpURLConnection(url) {
        var disconnected = false
            private set
        override fun connect() = Unit
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getResponseCode() = reply.status
        override fun getHeaderField(name: String?): String? =
            reply.headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        override fun getInputStream() = ByteArrayInputStream(reply.body)
    }

    private class Fixture(directory: java.io.File, vararg responses: Response) {
        private val remaining = java.util.ArrayDeque(responses.toList())
        val calls = mutableListOf<FakeConnection>()
        val downloader = ResumableModelDownloader(directory, 1024L, 1000, 1000) { url ->
            FakeConnection(url, remaining.removeFirst()).also { calls += it }
        }
    }

    private fun full(body: ByteArray = bytes, tag: String = strongTag, length: Int = bytes.size) =
        Response(200, mapOf("ETag" to tag, "Content-Length" to length.toString()), body)

    private fun remainder() =
        Response(206, mapOf("ETag" to strongTag, "Content-Range" to "bytes 2-5/6",
            "Content-Length" to "4"), bytes.copyOfRange(2, 6))

    @Test
    fun interruptedTransferResumesAtExactOffsetWithStrongValidator() {
        val f = Fixture(folder.root, full(bytes.copyOf(2)), remainder())
        assertThrows(IOException::class.java) { f.downloader.download(model()) }
        assertArrayEquals(bytes, f.downloader.download(model()).readBytes())
        assertNull(f.calls[0].getRequestProperty("Range"))
        assertEquals("bytes=2-", f.calls[1].getRequestProperty("Range"))
        assertEquals(strongTag, f.calls[1].getRequestProperty("If-Range"))
        assertTrue(f.calls.all { it.disconnected })
    }

    @Test
    fun transientHttpFailurePreservesPartialForNextResume() {
        for (status in listOf(408, 429, 500, 502, 503, 504)) {
            val directory = folder.newFolder("transient-$status")
            val f = Fixture(directory, full(bytes.copyOf(2)),
                Response(status, emptyMap(), "temporary failure".toByteArray()), remainder())
            assertThrows(IOException::class.java) { f.downloader.download(model()) }
            val partial = directory.listFiles()!!.single { it.name.endsWith(".part") }
            val metadata = directory.listFiles()!!.single { it.name.endsWith(".resume.json") }
            val savedMetadata = metadata.readText()

            // IOException is the coordinator's contract for keeping resumable data.
            assertThrows(IOException::class.java) { f.downloader.download(model()) }
            assertEquals(2, f.calls.size)
            assertArrayEquals(bytes.copyOf(2), partial.readBytes())
            assertEquals(savedMetadata, metadata.readText())

            assertArrayEquals(bytes, f.downloader.download(model()).readBytes())
            for (call in f.calls.drop(1)) {
                assertEquals("bytes=2-", call.getRequestProperty("Range"))
                assertEquals(strongTag, call.getRequestProperty("If-Range"))
            }
            assertTrue(f.calls.all { it.disconnected })
        }
    }

    @Test
    fun permanentHttpFailuresRemainNonResumableErrors() {
        for (status in listOf(401, 403, 404, 410, 501, 505)) {
            val directory = folder.newFolder("permanent-$status")
            val f = Fixture(directory, full(bytes.copyOf(2)),
                Response(status, emptyMap(), "permanent failure".toByteArray()))
            assertThrows(IOException::class.java) { f.downloader.download(model()) }

            assertThrows(IllegalArgumentException::class.java) { f.downloader.download(model()) }
            assertEquals(2, f.calls.size)
            assertTrue(f.calls.all { it.disconnected })
        }
    }

    @Test
    fun ambiguousOldFilenamesCannotMixOrDiscardAnotherModelsPartial() {
        val f = Fixture(folder.root, full(bytes.copyOf(2)), full(), remainder())
        val first = model(id = "a-b", version = "c")
        val second = model(id = "a", version = "b-c")
        assertThrows(IOException::class.java) { f.downloader.download(first) }
        assertArrayEquals(bytes, f.downloader.download(second).readBytes())
        assertNull(f.calls[1].getRequestProperty("Range"))
        f.downloader.discard(second)
        assertArrayEquals(bytes, f.downloader.download(first).readBytes())
        assertEquals("bytes=2-", f.calls[2].getRequestProperty("Range"))
    }

    @Test
    fun newManifestDigestDiscardsOldPartialEvenAtSameUrlAndVersion() {
        val replacement = "ABCDEF".toByteArray()
        val f = Fixture(folder.root, full(bytes.copyOf(2)), full(replacement))
        assertThrows(IOException::class.java) { f.downloader.download(model()) }
        assertArrayEquals(replacement, f.downloader.download(model(replacement)).readBytes())
        assertNull(f.calls[1].getRequestProperty("Range"))
    }

    @Test
    fun unsolicitedPartialResponseIsRejectedAndConnectionClosed() {
        val f = Fixture(folder.root, remainder())
        assertThrows(IllegalArgumentException::class.java) { f.downloader.download(model()) }
        assertTrue(f.calls.single().disconnected)
        assertTrue(folder.root.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun bodyCannotExceedDeclaredContentRangeEvenWithoutContentLength() {
        val excess = Response(206, mapOf("ETag" to strongTag, "Content-Range" to "bytes 2-3/6"),
            bytes.copyOfRange(2, 6))
        val f = Fixture(folder.root, full(bytes.copyOf(2)), excess)
        assertThrows(IOException::class.java) { f.downloader.download(model()) }
        assertThrows(IllegalArgumentException::class.java) { f.downloader.download(model()) }
        assertTrue(f.calls.all { it.disconnected })
        assertArrayEquals(bytes.copyOf(2), folder.root.listFiles().orEmpty()
            .single { it.name.endsWith(".part") }.readBytes())
    }

    @Test
    fun weakEtagAloneDoesNotAuthorizeResume() {
        val f = Fixture(folder.root, full(bytes.copyOf(2), tag = "W/\"v1\""), full())
        assertThrows(IOException::class.java) { f.downloader.download(model()) }
        assertArrayEquals(bytes, f.downloader.download(model()).readBytes())
        assertNull(f.calls[1].getRequestProperty("Range"))
        assertNull(f.calls[1].getRequestProperty("If-Range"))
    }

    @Test
    fun completePartialIsReusedOnlyWhenDigestMatchesManifest() {
        val f = Fixture(folder.root, full(), full())
        val complete = f.downloader.download(model())
        assertArrayEquals(bytes, f.downloader.download(model()).readBytes())
        assertEquals(1, f.calls.size)
        complete.writeBytes("ABCDEF".toByteArray())
        assertArrayEquals(bytes, f.downloader.download(model()).readBytes())
        assertEquals(2, f.calls.size)
        assertNull(f.calls[1].getRequestProperty("Range"))
    }

    @Test
    fun unsafeRedirectClosesConnectionBeforeRejection() {
        val f = Fixture(folder.root, Response(302,
            mapOf("Location" to "https://user@models.example.org/model.gguf"), byteArrayOf()))
        assertThrows(IllegalArgumentException::class.java) { f.downloader.download(model()) }
        assertTrue(f.calls.single().disconnected)
    }

    @Test
    fun fullResponseToRangeReplacesInsteadOfAppending() {
        val f = Fixture(folder.root, full(bytes.copyOf(2)), full())
        assertThrows(IOException::class.java) { f.downloader.download(model()) }
        assertArrayEquals(bytes, f.downloader.download(model()).readBytes())
        assertEquals("bytes=2-", f.calls[1].getRequestProperty("Range"))
    }

    @Test
    fun changedRedirectTargetCannotReuseSameValidatorAcrossResources() {
        val f = Fixture(folder.root,
            Response(302, mapOf("Location" to "/first.gguf"), byteArrayOf()),
            full(bytes.copyOf(2)),
            Response(302, mapOf("Location" to "/second.gguf"), byteArrayOf()),
            remainder())
        assertThrows(IOException::class.java) { f.downloader.download(model()) }
        assertThrows(IllegalArgumentException::class.java) { f.downloader.download(model()) }
        assertTrue(f.calls.all { it.disconnected })
    }
}
