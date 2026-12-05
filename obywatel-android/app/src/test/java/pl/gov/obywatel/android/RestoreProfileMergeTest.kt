// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class RestoreProfileMergeTest {
    @Test
    fun mergePreservesUnrelatedFieldsAndUpdatesDerivedAliases() {
        val existing = mapOf("birthPlace" to "A", "passportBirthPlace" to "A", "notes" to "Test")
        val incoming = mapOf("birthPlace" to "B")
        assertEquals(mapOf("birthPlace" to "B", "passportBirthPlace" to "B", "notes" to "Test"),
            mergeProfileForRestore(existing, incoming))
        assertEquals("A", existing["passportBirthPlace"])
        assertEquals(mapOf("birthPlace" to "B"), incoming)
    }

    @Test
    fun rejectsExplicitAliasConflictAndInvalidKeys() {
        assertThrows(IllegalArgumentException::class.java) {
            mergeProfileForRestore(emptyMap(), mapOf("birthPlace" to "A", "passportBirthPlace" to "B"))
        }
        for (key in listOf("", "invalid/key", "a".repeat(65))) {
            assertThrows(IllegalArgumentException::class.java) {
                mergeProfileForRestore(emptyMap(), mapOf(key to "test"))
            }
        }
        assertTrue(isValidProfileFieldKey("a".repeat(64)))
        assertTrue(isValidProfileFieldKey("field_1-test"))
    }
}
