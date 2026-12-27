// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** A read-only development index, not a feature registry or an execution dispatcher. */
internal data class DevelopmentMenuEntry(val id: String, val title: String, val masterId: String)
internal data class DevelopmentMenuSection(
    val masterId: String, val title: String, val priority: String, val entries: List<DevelopmentMenuEntry>
)

internal object DevelopmentMenuPlan {
    const val status = "Plan / do weryfikacji"
    val sections: List<DevelopmentMenuSection> =
        developmentFoundationSections() +
        developmentAssistantSections() +
        developmentPresentationSections() +
        developmentMedicalSections() +
        developmentDocumentsSections() +
        developmentConnectivitySections() +
        developmentPlatformSections()
    // Preserve historical IDs for lookups. Mixed milestones stay visible until fully delivered.
    private val implemented = setOf(
        "MENU-00-06", "MENU-00-07",
        "MENU-01-01", "MENU-01-02", "MENU-01-04", "MENU-01-05", "MENU-01-06",
        "MENU-01-08", "MENU-01-09", "MENU-01-10", "MENU-01-12", "MENU-01-16",
        "MENU-02-07", "MENU-02-08",
        "MENU-03-01", "MENU-03-02", "MENU-03-03", "MENU-03-05", "MENU-03-06",
        "MENU-03-08", "MENU-03-09", "MENU-03-14", "MENU-03-15", "MENU-03-17",
        "MENU-04-01", "MENU-04-07", "MENU-04-08", "MENU-04-09", "MENU-04-11",
        "MENU-04-12",
        "MENU-07-01", "MENU-07-03", "MENU-07-04", "MENU-07-05", "MENU-07-06",
        "MENU-07-08", "MENU-07-11", "MENU-07-12", "MENU-07-13", "MENU-07-14", "MENU-07-15",
        "MENU-07-16", "MENU-07-19", "MENU-07-20", "MENU-07-22", "MENU-07-24",
        "MENU-07-26", "MENU-07-27", "MENU-07-28", "MENU-07-29",
        "MENU-08-02", "MENU-08-06", "MENU-08-07",
        "MENU-09-01", "MENU-09-02", "MENU-09-03", "MENU-09-07", "MENU-09-08",
        "MENU-09-09", "MENU-09-10", "MENU-09-11", "MENU-09-13", "MENU-09-14",
        "MENU-09-19", "MENU-09-21", "MENU-09-24", "MENU-09-28", "MENU-09-29",
        "MENU-09-30", "MENU-09-31", "MENU-09-32",
        "MENU-10-03", "MENU-10-04", "MENU-10-05", "MENU-10-06", "MENU-10-07", "MENU-10-08", "MENU-10-10", "MENU-10-11", "MENU-10-13",
        "MENU-11-06", "MENU-11-07", "MENU-11-08", "MENU-11-14", "MENU-11-15",
    )
    val pending = sections.mapNotNull { section ->
        val remaining = section.entries.filterNot { it.id in implemented }
        if (remaining.isEmpty()) null else section.copy(entries = remaining)
    }

    private val byId = sections.flatMap { it.entries }.associateBy { it.id }

    fun find(id: String?): DevelopmentMenuEntry? = id?.let { byId[it] }

    fun filtered(query: String): List<DevelopmentMenuSection> {
        val term = query.trim()
        if (term.isEmpty()) return pending
        return pending.mapNotNull { section ->
            val entries = if (section.title.contains(term, ignoreCase = true) ||
                section.masterId.contains(term, ignoreCase = true)) section.entries
            else section.entries.filter { it.title.contains(term, ignoreCase = true) ||
                it.id.contains(term, ignoreCase = true) }
            if (entries.isEmpty()) null else section.copy(entries = entries)
        }
    }
}
