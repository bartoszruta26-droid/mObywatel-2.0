// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ModelCopiesTest {
    private val sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test fun streamsOnlyCompleteMatchingCopies() = runBlocking {
        val out = ByteArrayOutputStream()
        ModelCopies.copyChecked("abc".byteInputStream(), out, 3, "model.bin", sha)
        assertEquals("abc", out.toString())
        for (invalid in listOf("ab", "abd", "abcd")) {
            assertTrue(runCatching {
                ModelCopies.copyChecked(invalid.byteInputStream(), null, 3, "model.bin", sha)
            }.isFailure)
        }
        assertTrue(runCatching {
            ModelCopies.copyChecked("abc".byteInputStream(), null, 3, "reference.f32")
        }.isFailure)
    }

    @Test fun canonicalLfsPointerMatchesGitObject() {
        assertEquals("80d7d501c2b256023dc42e46d958b9ac2ec283ee", ModelCopies.pointerId(sha, 3))
    }
}
