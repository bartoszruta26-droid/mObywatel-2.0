// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.security.MessageDigest

internal data class LocalExpiryEntry(
    val field: String,
    val label: String,
    val date: LocalDate,
    val daysRemaining: Long
) {
    /** Catch up in the current window if a periodic run was delayed. */
    val reminderThreshold: Int?
        get() = when (daysRemaining) {
            in 0L..1L -> 1
            in 2L..7L -> 7
            in 8L..30L -> 30
            in 31L..90L -> 90
            else -> null
        }

    fun eventToken(threshold: Int): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$field|$date|$threshold".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

/** Only explicitly mapped profile fields are used; generic status/expiry fields never leak across documents. */
internal object LocalExpiryReminderPlanner {
    private val sources = linkedMapOf(
        "idExpiryDate" to "Dokument tożsamości",
        "passportExpiryDate" to "Paszport",
        "mpEnd" to "Mandat — wpis lokalny",
        "trainingValidUntil" to "Dokument szkoleniowy",
        "studentValidity" to "Dokument ucznia lub studenta",
        "disabilityValidity" to "Orzeczenie — wpis lokalny",
        "professionalValidity" to "Kwalifikacje zawodowe",
        "churchValidity" to "Dokument organizacji religijnej",
        "familyExpiryDate" to "Dokument rodzinny",
        "largeFamilyExpiry" to "Karta rodziny",
        "disabilityCardExpiry" to "Legitymacja osoby z niepełnosprawnością",
        "vehicleInspectionDue" to "Badanie techniczne pojazdu",
        "insuranceEnd" to "Ubezpieczenie",
        "missionEnd" to "Dokument podróży",
        "ehicExpiry" to "EKUZ",
        "vaccineExpiry" to "Termin wpisu zdrowotnego",
        "loyaltyExpiry" to "Karta lojalnościowa",
        "accountExpiryDate" to "Dokument rachunku",
        "childDocumentExpiry" to "Dokument dziecka",
        "civilExpiryDate" to "Dokument stanu cywilnego",
        "registryExpiryDate" to "Wpis rejestrowy",
        "entityExpiryDate" to "Dokument podmiotu"
    )

    fun entries(values: Map<String, String>, today: LocalDate): List<LocalExpiryEntry> =
        sources.mapNotNull { (key, label) ->
            val date = values[key]?.let(::parseCredentialExpiry) ?: return@mapNotNull null
            LocalExpiryEntry(key, label, date, ChronoUnit.DAYS.between(today, date))
        }.sortedWith(compareBy<LocalExpiryEntry> { it.date }.thenBy { it.field })

    fun due(entries: List<LocalExpiryEntry>, delivered: Set<String>): Set<String> =
        entries.mapNotNull { entry ->
            entry.reminderThreshold?.let(entry::eventToken)?.takeUnless { it in delivered }
        }.toSet()

    /** Bound deduplication state to current dates and four windows per source. */
    fun retainedTokens(entries: List<LocalExpiryEntry>, delivered: Set<String>): Set<String> =
        entries.flatMap { entry -> listOf(90, 30, 7, 1).map(entry::eventToken) }
            .filter { it in delivered }.toSet()
}
