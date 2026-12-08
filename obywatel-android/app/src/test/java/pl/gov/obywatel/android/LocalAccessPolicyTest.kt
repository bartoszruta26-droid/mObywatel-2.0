// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class LocalAccessPolicyTest {
    @Test
    fun acceptsOnlyBoundedAsciiPinAndNonBlankPassword() {
        for (length in 1..8) assertTrue(LocalAccessCredentialStore.validSecret(LocalAccessMode.PIN, "0".repeat(length).toCharArray()))
        for (invalid in listOf("", "123456789", "012345678901", "12345a", "１２３４５６", " 12345")) {
            assertFalse(LocalAccessCredentialStore.validSecret(LocalAccessMode.PIN, invalid.toCharArray()))
        }
        assertTrue(LocalAccessCredentialStore.validExistingSecret(LocalAccessMode.PIN, "012345678901".toCharArray()))
        assertFalse(LocalAccessCredentialStore.validExistingSecret(LocalAccessMode.PIN, "".toCharArray()))
        assertFalse(LocalAccessCredentialStore.validSecret(LocalAccessMode.PASSWORD, "         ".toCharArray()))
        assertFalse(LocalAccessCredentialStore.validSecret(LocalAccessMode.PASSWORD, " ".repeat(10).toCharArray()))
        assertTrue(LocalAccessCredentialStore.validSecret(LocalAccessMode.PASSWORD, "test-ąęć-123".toCharArray()))
        assertFalse(LocalAccessCredentialStore.validSecret(LocalAccessMode.PASSWORD, "a".repeat(129).toCharArray()))
    }

    @Test
    fun failedAttemptDelaysAreProgressiveAndCapped() {
        assertEquals(0L, LocalAccessCredentialStore.retryDelayMillis(4))
        assertEquals(30_000L, LocalAccessCredentialStore.retryDelayMillis(5))
        assertEquals(30_000L, LocalAccessCredentialStore.retryDelayMillis(9))
        assertEquals(60_000L, LocalAccessCredentialStore.retryDelayMillis(10))
        assertEquals(3_600_000L, LocalAccessCredentialStore.retryDelayMillis(1000))
    }
}
