// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

internal data class LocalExpiryEntry(
    val key: String,
    val label: String,
    val date: LocalDate,
    val daysRemaining: Long
)

internal data class LocalExpirySummary(
    val upcoming: List<LocalExpiryEntry>,
    val expired: List<LocalExpiryEntry>,
    val unknownCount: Int
)

/**
 * Explicit profile fields only. Generic expiryDate and unknown dynamic fields
 * are intentionally not attributed to a document in a shared profile.
 * The summary is a local calendar aid, not an issuer or validity verification.
 */
internal object LocalExpiryCatalog {
    private val sources = linkedMapOf(
        "idExpiryDate" to "Dokument tożsamości",
        "passportExpiryDate" to "Paszport",
        "mpEnd" to "Termin wskazany w danych mandatu",
        "trainingValidUntil" to "Dokument szkoleniowy",
        "studentValidity" to "Dokument uczniowski lub studencki",
        "disabilityValidity" to "Orzeczenie o niepełnosprawności",
        "professionalValidity" to "Dokument kwalifikacji zawodowych",
        "churchValidity" to "Dokument organizacji religijnej",
        "familyExpiryDate" to "Dokument rodzinny",
        "largeFamilyExpiry" to "Karta dużej rodziny",
        "disabilityCardExpiry" to "Legitymacja osoby z niepełnosprawnością",
        "vehicleInspectionDue" to "Badanie techniczne pojazdu",
        "insuranceEnd" to "Ubezpieczenie",
        "missionEnd" to "Dokument podróży",
        "ehicExpiry" to "EKUZ",
        "vaccineExpiry" to "Termin zapisany w danych szczepień",
        "loyaltyExpiry" to "Karta lojalnościowa",
        "accountExpiryDate" to "Termin zapisany dla rachunku",
        "childDocumentExpiry" to "Dokument dziecka",
        "civilExpiryDate" to "Dokument stanu cywilnego",
        "registryExpiryDate" to "Dane rejestru",
        "entityExpiryDate" to "Dokument podmiotu"
    )
    private val openEnded = setOf("bezterminowo", "bezterminowa", "bezterminowy", "do odwołania")

    fun summarize(values: Map<String, String>, today: LocalDate): LocalExpirySummary {
        var unknown = 0
        val entries = sources.mapNotNull { (key, label) ->
            val raw = values[key]?.trim().orEmpty()
            if (raw.isEmpty() || raw == "—" || raw.lowercase(Locale.forLanguageTag("pl-PL")) in openEnded) {
                return@mapNotNull null
            }
            val date = parseCredentialExpiry(raw)
            if (date == null) {
                unknown++
                null
            } else {
                LocalExpiryEntry(key, label, date, ChronoUnit.DAYS.between(today, date))
            }
        }.sortedWith(compareBy<LocalExpiryEntry> { it.date }.thenBy { it.key })
        return LocalExpirySummary(
            upcoming = entries.filter { it.daysRemaining in 0L..90L },
            expired = entries.filter { it.daysRemaining < 0L }.asReversed(),
            unknownCount = unknown
        )
    }

    /** Exact milestone only; the OS scheduler is deliberately not implemented here. */
    fun reminderMilestone(daysRemaining: Long): Int? =
        daysRemaining.takeIf { it in setOf(90L, 30L, 7L, 1L) }?.toInt()
}
