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
        guide("who-cso","Współpraca organizacji z WHO",
            "Sprawdzono aktualne kryteria uczestnictwa", "Sprawdzono statut i zakres działalności",
            "Sprawdzono umocowanie przedstawiciela organizacji", "Przygotowano informacje o działalności zdrowotnej",
            "Sprawdzono wymogi platformy i załączników"),
        guide("crc","Komunikacja dotycząca praw dziecka",
            "Sprawdzono właściwy instrument i kompetencję komitetu",
            "Sprawdzono warunki dopuszczalności i środki krajowe",
            "Sprawdzono podstawę działania w imieniu dziecka",
            "Sprawdzono bezpieczeństwo danych dziecka i materiałów",
            "Sprawdzono aktualny formularz i sposób przekazania"),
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

/** Independent in-memory progress for each guide. No personal data or persistence. */
internal data class UnPreparationSession private constructor(
    val selectedId: String? = null,
    private val saved: Map<String, UnPreparationProgress> = emptyMap()
) {
    val current: UnPreparationProgress? get() = selectedId?.let { saved[it] }
    fun select(id: String): UnPreparationSession {
        val progress = saved[id] ?: UnPreparationProgress.start(id) ?: return this
        return copy(selectedId = id, saved = saved + (id to progress))
    }
    fun toggle(taskId: String): UnPreparationSession = current?.let {
        copy(saved = saved + (it.guideId to it.toggle(taskId)))
    } ?: this
    fun clearCurrent(): UnPreparationSession = current?.let {
        copy(saved = saved + (it.guideId to it.clear()))
    } ?: this
    fun count(id: String): Int = saved[id]?.checked?.size ?: 0
    fun progressFor(id: String): UnPreparationProgress? = saved[id]
    fun totalChecked(): Int = UnPreparationCatalog.guides.sumOf { count(it.id) }
    fun clearAll() = empty()
    companion object { fun empty() = UnPreparationSession() }
}

/** A local working checklist, not a completed application or institutional statement. */
internal object UnPreparationReport {
    fun all(session: UnPreparationSession): String = buildString {
        val guides = UnPreparationCatalog.guides
        appendLine("Zbiorcza lista przygotowawcza — dokument własny")
        appendLine("Sprawdzone: ${session.totalChecked()}/${guides.sumOf { it.tasks.size }}")
        appendLine("Podsumowanie lokalne; nie potwierdza przyjęcia, akredytacji ani dopuszczalności.")
        guides.forEach { guide ->
            appendLine()
            val progress = session.progressFor(guide.id) ?: UnPreparationProgress.start(guide.id)
            progress?.let { appendLine(text(it)) }
        }
    }.trimEnd()
    fun visibleTasks(progress: UnPreparationProgress, onlyRemaining: Boolean): List<UnPreparationTask> =
        UnPreparationCatalog.find(progress.guideId)?.tasks.orEmpty().filter {
            !onlyRemaining || it.id !in progress.checked
        }

    fun text(progress: UnPreparationProgress): String? {
        val guide = UnPreparationCatalog.find(progress.guideId) ?: return null
        return buildString {
            appendLine("Lista przygotowawcza — dokument własny")
            appendLine(guide.title)
            appendLine("Sprawdzone: ${guide.tasks.count { it.id in progress.checked }}/${guide.tasks.size}")
            appendLine("Lista pomocnicza; nie jest potwierdzeniem przyjęcia, akredytacji ani dopuszczalności.")
            appendLine()
            guide.tasks.forEach { task ->
                appendLine((if (task.id in progress.checked) "[x] " else "[ ] ") + task.label)
            }
        }.trimEnd()
    }
}

/** Snapshot of a local checklist at the moment the user chooses export. */
internal data class UnPreparationTextExport private constructor(val fileName: String, val text: String) {
    fun write(open: () -> java.io.OutputStream?): Boolean = try {
        val output = open()
        if (output == null) false else {
            output.use { it.write(text.toByteArray(Charsets.UTF_8)); it.flush() }
            true
        }
    } catch (_: java.io.IOException) { false }
      catch (_: SecurityException) { false }
      catch (_: IllegalArgumentException) { false }

    companion object {
        fun create(session: UnPreparationSession, combined: Boolean): UnPreparationTextExport? {
            if (combined) return UnPreparationTextExport("onz-listy-przygotowawcze.txt", UnPreparationReport.all(session))
            val progress = session.current ?: return null
            val guide = UnPreparationCatalog.find(progress.guideId) ?: return null
            return UnPreparationReport.text(progress)?.let {
                UnPreparationTextExport("onz-${guide.id}-lista.txt", it)
            }
        }
    }
}
