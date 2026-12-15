// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.util.Locale
import java.net.URI

internal enum class PublicResourceCategory { LAW, TERMINOLOGY, MIGRATION, HUMAN_RIGHTS }
internal enum class ResourceAccess { OFFICIAL_LINK, PUBLIC_DATA_DOCUMENTATION }

internal data class PublicResource(
    val id: String,
    val name: String,
    val organization: String,
    val category: PublicResourceCategory,
    val url: String,
    val access: ResourceAccess,
    val keywords: List<String>
)

internal object PublicResourceCatalog {
    private val sources = listOf(
        PublicResource("un-library", "UN Digital Library", "ONZ", PublicResourceCategory.LAW,
            "https://digitallibrary.un.org/", ResourceAccess.OFFICIAL_LINK, listOf("rezolucje", "dokumenty")),
        PublicResource("ods", "Official Document System (ODS)", "ONZ", PublicResourceCategory.LAW,
            "https://documents.un.org/", ResourceAccess.OFFICIAL_LINK, listOf("akty", "dokumenty")),
        PublicResource("unterm", "UNTERM", "ONZ", PublicResourceCategory.TERMINOLOGY,
            "https://unterm.un.org/", ResourceAccess.OFFICIAL_LINK, listOf("słownik", "terminologia", "języki")),
        PublicResource("unhcr-help", "UNHCR HELP Polska", "UNHCR", PublicResourceCategory.MIGRATION,
            "https://help.unhcr.org/poland/pl/", ResourceAccess.OFFICIAL_LINK, listOf("uchodźcy", "azyl", "bezpaństwowość")),
        PublicResource("unhcr-data", "UNHCR Refugee Data Finder", "UNHCR", PublicResourceCategory.MIGRATION,
            "https://www.unhcr.org/refugee-statistics/", ResourceAccess.PUBLIC_DATA_DOCUMENTATION, listOf("statystyki", "migracja")),
        PublicResource("ohchr-uhri", "Universal Human Rights Index", "OHCHR", PublicResourceCategory.HUMAN_RIGHTS,
            "https://uhri.ohchr.org/en/", ResourceAccess.OFFICIAL_LINK, listOf("prawa człowieka", "zalecenia"))
    )

    fun list(category: PublicResourceCategory? = null, query: String = ""): List<PublicResource> {
        val terms = query.trim().lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotBlank() }
        return sources.filter { source ->
            val searchable = (listOf(source.name, source.organization, source.id) + source.keywords)
                .joinToString(" ").lowercase(Locale.ROOT)
            (category == null || source.category == category) && terms.all(searchable::contains)
        }.map { it.copy(keywords = it.keywords.toList()) }
    }

    /** Only known catalog destinations are returned; callers should open an external browser. */
    fun officialUri(id: String): URI? = sources.firstOrNull { it.id == id }?.url?.let(::URI)

    fun lookup(id: String): PublicResource? = list().firstOrNull { it.id == id }
}
