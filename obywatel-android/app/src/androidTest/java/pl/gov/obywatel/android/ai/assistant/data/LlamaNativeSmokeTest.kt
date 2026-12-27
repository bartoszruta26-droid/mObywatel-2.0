// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.concurrent.CancellationException
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the packaged JNI library without installing or trusting a model. */
@RunWith(AndroidJUnit4::class)
class LlamaNativeSmokeTest {
    @Before
    fun requirePackagedNativeLibrary() {
        // A missing ABI or unresolved symbol must fail the smoke test, not become
        // an expected invalid-model exception in one of the negative cases.
        System.loadLibrary("obywatel_llama")
    }

    @Test(timeout = 15_000)
    fun createsAndClosesBoundedSession() {
        withSession { handle -> assertTrue("JNI must return a live session handle", handle > 0) }
    }

    @Test(timeout = 15_000)
    fun rejectsInvalidGgufWithoutCrashing() {
        withArtifact("not-a-gguf\n".toByteArray(Charsets.UTF_8)) { path ->
            withSession { handle ->
                assertThrows(IllegalStateException::class.java) { LlamaJniBridge.load(handle, path) }
            }
        }
    }

    @Test(timeout = 15_000)
    fun rejectsTruncatedGgufWithoutCrashing() {
        // Correct magic and version, but no counts, metadata or tensors.
        val truncated = byteArrayOf(0x47, 0x47, 0x55, 0x46, 3, 0, 0, 0)
        withArtifact(truncated) { path ->
            withSession { handle ->
                assertThrows(IllegalStateException::class.java) { LlamaJniBridge.load(handle, path) }
            }
        }
    }

    @Test(timeout = 15_000)
    fun unknownHandlesAreRejectedAndCleanupIsSafe() {
        for (handle in listOf(0L, Long.MAX_VALUE)) {
            LlamaJniBridge.cancel(handle)
            LlamaJniBridge.close(handle)
            assertThrows(IllegalStateException::class.java) { LlamaJniBridge.next(handle) }
        }
    }

    @Test(timeout = 15_000)
    fun closingTwiceDoesNotReviveOrFreeTheSessionTwice() {
        val handle = LlamaJniBridge.create(contextTokens = 128, threads = 1)
        try {
            LlamaJniBridge.close(handle)
            LlamaJniBridge.close(handle)
            LlamaJniBridge.cancel(handle)
            assertThrows(IllegalStateException::class.java) { LlamaJniBridge.next(handle) }
        } finally {
            LlamaJniBridge.close(handle)
        }
    }

    @Test(timeout = 15_000)
    fun cancellationBeforeLoadRemainsCancellationInsteadOfAFormatFailure() {
        withArtifact("invalid-model-after-cancel".toByteArray(Charsets.UTF_8)) { path ->
            withSession { handle ->
                LlamaJniBridge.cancel(handle)
                assertThrows(CancellationException::class.java) { LlamaJniBridge.load(handle, path) }
            }
        }
    }

    @Test(timeout = 15_000)
    fun rejectsContextAndThreadLimitsBeforeAllocatingAModel() {
        for ((context, threads) in listOf(127 to 1, 40_961 to 1, 128 to 0, 128 to 9)) {
            assertThrows(IllegalArgumentException::class.java) {
                val unexpectedHandle = LlamaJniBridge.create(context, threads)
                LlamaJniBridge.close(unexpectedHandle)
            }
        }
    }

    private inline fun withSession(block: (Long) -> Unit) {
        val handle = LlamaJniBridge.create(contextTokens = 128, threads = 1)
        try {
            block(handle)
        } finally {
            LlamaJniBridge.close(handle)
        }
    }

    private inline fun withArtifact(bytes: ByteArray, block: (ByteArray) -> Unit) {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val file = File.createTempFile("llama-smoke-", ".gguf", cache)
        try {
            file.writeBytes(bytes)
            block(file.canonicalPath.toByteArray(Charsets.UTF_8))
        } finally {
            file.delete()
        }
    }
}
