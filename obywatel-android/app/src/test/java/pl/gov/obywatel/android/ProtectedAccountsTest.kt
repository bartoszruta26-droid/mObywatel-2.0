// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class ProtectedAccountsTest {
    private val sample = """{
        "version":1,
        "mail":{"address":"test@example.org","login":"test","password":"  Łąka,;  ","imapHost":"imap.example.org","imapPort":"993","pop3Host":"","pop3Port":"995","smtpHost":"smtp.example.org","smtpPort":"465","smtpStartTls":false,"imapMode":"AUTO","smtpMode":"AUTO"},
        "nextcloud":{"server":"https://cloud.example.org","login":"user","appPassword":"sample-only"},
        "api":{"JOOMLA":{"endpoint":"https://joomla.example.org","kind":"API_TOKEN","secret":"token-example"}},
        "studia":{"username":"student","password":"pączek"},
        "tor":{"clients":[{"name":"Tor","id":"abc","host":"127.0.0.1","port":9050,"enabled":true}],"mode":"ORBOT","region":"POLAND","active":"abc","agent":"MOBYWATEL","custom":""}
    }""".trimIndent()

    @Test fun encryptedRoundTripPreservesAllFields() {
        val fields = mapOf(ProtectedAccounts.FIELD to sample, "firstNames" to "Test")
        val key = "test-password-123".toCharArray()
        val envelope = PortableArchiveIO.encodeProtected(fields, key)
        val restored = PortableArchiveIO.decodeProtected(envelope, key)
        assertEquals(fields, restored)
        ProtectedAccounts.plan(restored.getValue(ProtectedAccounts.FIELD))
    }

    @Test fun plainCardCannotInjectAccounts() {
        val card = VCardCodec.encodeArchive(mapOf("firstNames" to "Test", ProtectedAccounts.FIELD to sample))
        assertFalse(ProtectedAccounts.FIELD in PortableArchiveIO.decodeLegacy(card.toByteArray()))
    }

    @Test fun remoteProxyIsRejectedBeforeWriting() {
        assertTrue(runCatching { ProtectedAccounts.plan(sample.replace("127.0.0.1", "proxy.example.org")) }.isFailure)
    }
}
