// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.cert.X509Certificate
import java.util.Locale

internal data class MailSmimeEnvelope(val envelopeRecipients: List<String>, val certificates: List<X509Certificate>)

/** This limited S/MIME profile accepts pre-parsed ASCII mailboxes. The local part is
 * case-sensitive; only DNS domain case is normalized. International addresses need
 * a separately reviewed certificate identity profile.
 */
private fun smimeMailboxIdentity(address: String): String {
    require(address.length in 3..254 && address == address.trim() && address.all { it.code in 32..126 })
    val at = address.lastIndexOf('@')
    require(at in 1 until address.lastIndex)
    val local = address.substring(0, at)
    val domain = address.substring(at + 1)
    require(domain.split('.').all { label -> label.length in 1..63 &&
        label.first().isLetterOrDigit() && label.last().isLetterOrDigit() &&
        label.all { it.isLetterOrDigit() || it == '-' } })
    return "$local@${domain.lowercase(Locale.ROOT)}"
}

private fun hasSmimeMailbox(certificate: X509Certificate, identity: String): Boolean =
    certificate.subjectAlternativeNames.orEmpty().any { entry ->
        entry.size >= 2 && entry[0] == 1 && (entry[1] as? String)?.let { san ->
            runCatching { smimeMailboxIdentity(san) == identity }.getOrDefault(false)
        } == true
    }

/** No SMTP or key persistence. Resolve every recipient before producing an envelope plan.
 * trustedCertificate must return only certificates already checked against a trusted chain
 * (including revocation), never an unverified certificate from a message or contact.
 * SAN binding below is an additional check, not a substitute for trust validation.
 * The future transport must omit Bcc headers and prepare ALL encrypted MIME entities
 * before submitting ANY envelope. Each blind recipient has its own CMS envelope.
 */
internal fun mailSmimeRecipientPlan(to: List<String>, cc: List<String>, bcc: List<String>,
    trustedCertificate: (String) -> X509Certificate?): List<MailSmimeEnvelope> {
    require(to.size.toLong() + cc.size + bcc.size in 1L..50L)
    val visible = (to + cc).distinctBy(::smimeMailboxIdentity)
    val visibleIdentities = visible.mapTo(HashSet(), ::smimeMailboxIdentity)
    val blind = bcc.distinctBy(::smimeMailboxIdentity).filter { smimeMailboxIdentity(it) !in visibleIdentities }
    val keys = (visible + blind).associate { address ->
        val identity = smimeMailboxIdentity(address)
        val cert = requireNotNull(trustedCertificate(identity)) { "Brak zaufanego certyfikatu odbiorcy." }
        cert.checkValidity()
        require(hasSmimeMailbox(cert, identity)) { "Certyfikat nie odpowiada adresowi odbiorcy." }
        identity to cert
    }
    fun envelope(addresses: List<String>): MailSmimeEnvelope {
        val certs = addresses.map { keys.getValue(smimeMailboxIdentity(it)) }.distinct()
        require(certs.map { it.issuerX500Principal to it.serialNumber }.distinct().size == certs.size)
        return MailSmimeEnvelope(addresses, certs)
    }
    return buildList {
        if (visible.isNotEmpty()) add(envelope(visible))
        blind.forEach { add(envelope(listOf(it))) }
    }
}
