// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QrOfferMetadataTest {
    @Test fun offerContainsOnlySessionMetadata() {
        val (offer, _) = OwdSecurity.createOffer(1000L)
        val json = JSONObject(offer.encodedQrPayload)
        assertEquals(setOf("type", "version", "sessionId", "createdAt", "expiresAt", "curve", "publicKey", "nonce"), json.keys().asSequence().toSet())
        assertEquals(180L, json.getLong("expiresAt") - json.getLong("createdAt"))
    }
}
