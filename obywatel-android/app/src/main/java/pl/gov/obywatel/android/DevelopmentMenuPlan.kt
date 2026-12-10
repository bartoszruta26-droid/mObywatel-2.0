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
    private val byId = sections.flatMap { it.entries }.associateBy { it.id }

    fun find(id: String?): DevelopmentMenuEntry? = id?.let { byId[it] }

    fun filtered(query: String): List<DevelopmentMenuSection> {
        val term = query.trim()
        if (term.isEmpty()) return sections
        return sections.mapNotNull { section ->
            val entries = if (section.title.contains(term, ignoreCase = true) ||
                section.masterId.contains(term, ignoreCase = true)) section.entries
            else section.entries.filter { it.title.contains(term, ignoreCase = true) ||
                it.id.contains(term, ignoreCase = true) }
            if (entries.isEmpty()) null else section.copy(entries = entries)
        }
    }
}
