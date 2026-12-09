// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** The same complete, plain text is used by the document preview and PDF export. */
internal data class OfficialTemplateText(val text: String)

/**
 * Renderer for this bundled agreement only, without Android or storage dependencies.
 *
 * The template, including all expected field bindings, is validated before any user
 * values are inserted. Only the Markdown syntax used by the bundled template is
 * converted; user text is never interpreted as Markdown or as another placeholder.
 * This renderer neither calculates amounts nor creates signatures or attestations.
 */
internal object CivicInterventionAgreementRenderer {
    const val DOCUMENT_ID = "civic_intervention_cost_agreement"
    val FIELD_KEYS: Set<String> = (0..26).map { "f$it" }.toSet()
    const val EMPTY_FIELD = "................................................"

    private val token = Regex("\\{\\{([^{}]*)\\}\\}")
    private val heading = Regex("^#{1,6}\\s+")
    private val tableDivider = Regex(":?-{3,}:?")

    /**
     * @throws IllegalArgumentException if the bundled template or its notice is
     * incomplete or has an unknown/malformed field binding. Callers must report
     * this error instead of silently exporting only the field values.
     */
    fun render(
        templateMarkdown: String,
        values: Map<String, String>,
        note: String
    ): OfficialTemplateText {
        require(note.isNotBlank()) { "Brak noty wyjaśniającej charakter dokumentu." }
        val tokenCounts = token.findAll(templateMarkdown).groupingBy { it.groupValues[1] }.eachCount()
        val templateKeys = tokenCounts.keys
        val unboundSyntax = token.replace(templateMarkdown, "")
        require('{' !in unboundSyntax && '}' !in unboundSyntax) {
            "Nieprawidłowo zapisany znacznik pola we wzorze dokumentu."
        }
        require(templateKeys.all { it in FIELD_KEYS }) {
            "Nieznane znaczniki pól we wzorze: ${templateKeys - FIELD_KEYS}"
        }
        require(templateKeys.containsAll(FIELD_KEYS)) {
            "Brak znaczników pól we wzorze: ${FIELD_KEYS - templateKeys}"
        }
        val wrongCounts = FIELD_KEYS.filter { tokenCounts[it] != if (it == "f18") 2 else 1 }
        require(wrongCounts.isEmpty()) {
            "Nieprawidłowa liczba wystąpień znaczników we wzorze: $wrongCounts"
        }

        // Convert only the trusted template. Values containing pipes, asterisks,
        // newlines, dollar signs or even {{f1}} must stay literal.
        val plainTemplate = templateMarkdown.lineSequence().mapNotNull { sourceLine ->
            val line = sourceLine.trim()
            val plain = if (line.startsWith("|") && line.endsWith("|")) {
                val cells = line.removePrefix("|").removeSuffix("|").split('|').map { it.trim() }
                if (cells.all { tableDivider.matches(it) }) return@mapNotNull null
                cells.joinToString(": ")
            } else {
                sourceLine.replace(heading, "")
            }
            plain.replace("**", "")
        }.joinToString("\n").trim()

        val body = token.replace(plainTemplate) { match ->
            values[match.groupValues[1]]?.takeUnless { it.isBlank() } ?: EMPTY_FIELD
        }
        return OfficialTemplateText(note + "\n\n" + body)
    }
}

