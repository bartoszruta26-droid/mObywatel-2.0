// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegitimacyExpiryTest {
    @Test
    fun emptyExpiryRemainsValid() {
        assertTrue(isCredentialValidByExpiry(""))
        assertTrue(isCredentialValidByExpiry("   "))
    }

    @Test
    fun nonDateTextRemainsValid() {
        assertTrue(isCredentialValidByExpiry("bezterminowo"))
        assertTrue(isCredentialValidByExpiry("do odwołania"))
        assertTrue(isCredentialValidByExpiry("ważność określona w decyzji"))
    }

    @Test
    fun pastCalendarDateIsInvalid() {
        val yesterday = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("d.M.uuuu"))
        assertFalse(isCredentialValidByExpiry(yesterday))
    }

    @Test
    fun todayAndFutureDatesRemainValid() {
        val formatter = DateTimeFormatter.ofPattern("d.M.uuuu")
        assertTrue(isCredentialValidByExpiry(LocalDate.now().format(formatter)))
        assertTrue(isCredentialValidByExpiry(LocalDate.now().plusDays(1).format(formatter)))
    }

    @Test
    fun isoPastDateIsInvalid() {
        assertFalse(isCredentialValidByExpiry(LocalDate.now().minusDays(1).toString()))
    }

    @Test
    fun documentSpecificExpiryIsUsedForIdentityAndProfessionalCredentials() {
        val past = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("d.M.uuuu"))
        assertFalse(credentialValidityForDocument("identity", mapOf("idExpiryDate" to past))!!)
        assertFalse(credentialValidityForDocument("professional_medical", mapOf("professionalValidity" to past))!!)
    }

    @Test
    fun explicitRevocationOverridesFutureExpiry() {
        val future = LocalDate.now().plusDays(30).toString()
        assertFalse(credentialValidityForDocument("parliament", mapOf(
            "mpStatus" to "unieważniona",
            "mpEnd" to future
        ))!!)
    }

    @Test
    fun missingValidityDataIsUnknownRatherThanAssumedValid() {
        assertEquals(null, credentialValidityForDocument("identity", emptyMap()))
    }

    @Test
    fun activeStatusWithoutExpiryRemainsValid() {
        assertTrue(credentialValidityForDocument("passport", mapOf("passportStatus" to "aktywny"))!!)
    }

    @Test
    fun unrelatedProfileFieldsDoNotDetermineDocumentValidity() {
        assertEquals(null, credentialValidityForDocument("identity", mapOf(
            "passportStatus" to "aktywny", "passportExpiryDate" to "2099-01-01"
        )))
    }

    @Test
    fun malformedExpiryAndUnknownStatusRemainUnknown() {
        assertEquals(null, credentialValidityForDocument("identity", mapOf("idExpiryDate" to "31.02.2028")))
        assertEquals(null, credentialValidityForDocument("identity", mapOf("idStatus" to "w trakcie weryfikacji")))
        assertEquals(null, credentialValidityForDocument("identity", mapOf(
            "idStatus" to "aktywny", "idExpiryDate" to "nieznana"
        )))
    }

    @Test
    fun explicitInvalidityTakesPrecedenceOverConflictingActiveStatus() {
        assertFalse(credentialValidityForDocument("identity", mapOf(
            "idStatus" to "aktywny", "status" to "revoked"
        ))!!)
    }

    @Test
    fun expiryClassificationIncludesNinetiethDayAndUsesStrictCalendar() {
        val today = LocalDate.of(2028, 2, 29)
        assertEquals(CredentialExpiryState.EXPIRED, credentialExpiryState(today.minusDays(1).toString(), today))
        assertEquals(CredentialExpiryState.DUE_TODAY, credentialExpiryState("29.02.2028", today))
        assertEquals(CredentialExpiryState.DUE_WITHIN_90_DAYS, credentialExpiryState(today.plusDays(90).toString(), today))
        assertEquals(CredentialExpiryState.LATER, credentialExpiryState(today.plusDays(91).toString(), today))
        for (invalid in listOf("", "31.02.2028", "29.02.2027", "bezterminowo", "0000-01-01")) {
            assertEquals(CredentialExpiryState.UNKNOWN, credentialExpiryState(invalid, today))
        }
    }

    @Test
    fun conflictingFutureDatesDoNotProducePositiveValidity() {
        assertEquals(null, credentialValidityForDocument("identity", mapOf(
            "idExpiryDate" to LocalDate.now().plusDays(10).toString(),
            "expiryDate" to LocalDate.now().plusDays(20).toString()
        )))
    }
}
