// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

internal data class UnPreparationTask(val id: String, val label: String)
internal data class UnPreparationGuide(val id: String, val title: String, val tasks: List<UnPreparationTask>)

internal object UnPreparationCatalog {
    private fun guide(id: String, title: String, vararg labels: String) =
        UnPreparationGuide(id, title, labels.mapIndexed { i, label -> UnPreparationTask("$id-${i+1}", label) })
    val guides = listOf(
        guide("human-rights","Zgłoszenie dotyczące praw człowieka",
            "Sprawdzono kompetencję i dopuszczalność właściwego mechanizmu",
            "Uporządkowano fakty i chronologię", "Sprawdzono źródła i dowody",
            "Sprawdzono zgodę na ujawnienie danych i ryzyko odwetu",
            "Sprawdzono aktualną instrukcję oficjalnego kanału"),
        guide("ngo","Wniosek organizacji do ONZ",
            "Sprawdzono kryteria dla organizacji i właściwej procedury",
            "Sprawdzono dokumenty rejestrowe oraz statut",
            "Sprawdzono umocowanie osoby kontaktowej",
            "Przygotowano informacje o działalności i rozliczalności",
            "Sprawdzono aktualną instrukcję i wymagane załączniki"),
        guide("event","Udział w wydarzeniu ONZ",
            "Wybrano konkretne wydarzenie", "Sprawdzono termin i grupę uprawnionych uczestników",
            "Sprawdzono wymogi organizatora dotyczące nominacji lub akredytacji",
            "Sprawdzono wymagania podróży i dostępności",
            "Sprawdzono oficjalną instrukcję rejestracji"),
        guide("memorandum","Własne memorandum do ONZ",
            "Ustalono właściwego adresata i jego kompetencje",
            "Opisano autora i podstawę reprezentacji zgodnie z faktami",
            "Oddzielono fakty, analizę i postulaty", "Sprawdzono źródła oraz poufność załączników",
            "Sprawdzono kanał przekazania pisma")
    )
    fun find(id: String) = guides.firstOrNull { it.id == id }
}

internal data class UnPreparationProgress private constructor(val guideId: String, val checked: Set<String>) {
    val total: Int get() = UnPreparationCatalog.find(guideId)?.tasks?.size ?: 0
    fun toggle(taskId: String): UnPreparationProgress {
        if (UnPreparationCatalog.find(guideId)?.tasks?.none { it.id == taskId } != false) return this
        return copy(checked = if (taskId in checked) checked - taskId else checked + taskId)
    }
    fun clear() = copy(checked = emptySet())
    companion object {
        fun start(guideId: String): UnPreparationProgress? =
            UnPreparationCatalog.find(guideId)?.let { UnPreparationProgress(it.id, emptySet()) }
    }
}
