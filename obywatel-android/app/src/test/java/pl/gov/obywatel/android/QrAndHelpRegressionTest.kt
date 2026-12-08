// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class QrAndHelpRegressionTest {
    @Test fun offerContainsOnlySessionMetadata() {
        val (offer, _) = OwdSecurity.createOffer(1000L)
        val json = JSONObject(offer.encodedQrPayload)
        assertEquals(setOf("type", "version", "sessionId", "createdAt", "expiresAt", "curve", "publicKey", "nonce"), json.keys().asSequence().toSet())
        assertEquals(180L, json.getLong("expiresAt") - json.getLong("createdAt"))
    }
    @Test fun helpHasUniqueTopicsAndActualInstructions() {
        assertEquals(9, appHelpTopics.size)
        assertEquals(9, appHelpTopics.map { it.title }.toSet().size)
        assertTrue(appHelpTopics.all { it.paragraphs.size >= 2 && it.paragraphs.all { p -> p.isNotBlank() } })
        assertTrue(appHelpTopics.any { it.paragraphs.any { p -> p.contains("Archiwum materiałów") && p.contains("Ustawienia") } })
    }
}
