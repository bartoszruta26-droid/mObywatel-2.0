// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.nio.charset.StandardCharsets

class StrictJsonObjectDecoderTest {
    @Test
    fun rejectsDuplicateTopLevelMembers() {
        val bytes = """{"schemaVersion":1,"schemaVersion":2}"""
            .toByteArray(StandardCharsets.UTF_8)

        assertThrows(ModelManifestException::class.java) {
            StrictJsonObjectDecoder.decodeObject(bytes, 1024, "test")
        }
    }

    @Test
    fun rejectsDuplicateNestedMembers() {
        val bytes = """{"keys":[{"keyId":"first","keyId":"second"}]}"""
            .toByteArray(StandardCharsets.UTF_8)

        assertThrows(ModelManifestException::class.java) {
            StrictJsonObjectDecoder.decodeObject(bytes, 1024, "test")
        }
    }

    @Test
    fun rejectsMemberNamesThatBecomeEqualAfterUnicodeEscapeDecoding() {
        val bytes = """{"keyId":"first","\u006beyId":"second"}"""
            .toByteArray(StandardCharsets.UTF_8)

        assertThrows(ModelManifestException::class.java) {
            StrictJsonObjectDecoder.decodeObject(bytes, 1024, "test")
        }
    }

    @Test
    fun permitsSameMemberNameInDifferentObjects() {
        val bytes = """{"first":{"status":"ACTIVE"},"second":{"status":"REVOKED"}}"""
            .toByteArray(StandardCharsets.UTF_8)

        val decoded = StrictJsonObjectDecoder.decodeObject(bytes, 1024, "test")

        assertEquals("ACTIVE", decoded.getJSONObject("first").getString("status"))
        assertEquals("REVOKED", decoded.getJSONObject("second").getString("status"))
    }

    @Test
    fun rejectsMalformedUtf8() {
        val bytes = byteArrayOf(
            0x7b, 0x22, 0x6b, 0x22, 0x3a, 0x22, 0xc3.toByte(), 0x28, 0x22, 0x7d
        )

        assertThrows(ModelManifestException::class.java) {
            StrictJsonObjectDecoder.decodeObject(bytes, 1024, "test")
        }
    }

    @Test
    fun rejectsTrailingJsonValue() {
        val bytes = """{"schemaVersion":1} {"schemaVersion":2}"""
            .toByteArray(StandardCharsets.UTF_8)

        assertThrows(ModelManifestException::class.java) {
            StrictJsonObjectDecoder.decodeObject(bytes, 1024, "test")
        }
    }

    @Test
    fun rejectsExcessiveJsonNestingBeforePlatformParserRuns() {
        val nestedArrays = "[".repeat(40) + "0" + "]".repeat(40)
        val bytes = """{"nested":$nestedArrays}""".toByteArray(StandardCharsets.UTF_8)

        assertThrows(ModelManifestException::class.java) {
            StrictJsonObjectDecoder.decodeObject(bytes, 4096, "test")
        }
    }

    @Test
    fun enforcesByteLimitBeforeDecoding() {
        val bytes = """{"schemaVersion":1}"""
            .toByteArray(StandardCharsets.UTF_8)

        assertThrows(ModelManifestException::class.java) {
            StrictJsonObjectDecoder.decodeObject(bytes, bytes.size - 1, "test")
        }
    }
}
