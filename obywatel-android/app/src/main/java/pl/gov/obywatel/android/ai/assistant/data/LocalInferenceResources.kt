// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

/** Conservative local CPU budget. This does not claim measured thermal or RAM safety. */
internal object LocalInferenceResources {
    const val DEFAULT_THREADS = 2
    const val MAX_THREADS = 4

    fun maximum(processors: Int): Int = processors.coerceIn(1, MAX_THREADS)

    fun threads(preferred: Int, processors: Int = Runtime.getRuntime().availableProcessors()): Int =
        preferred.coerceIn(1, maximum(processors))

    /** Preserve the stored preference; reduce only the budget of a new request. */
    fun effectiveThreads(preferred: Int, processors: Int, powerSaving: Boolean): Int =
        threads(preferred, processors).let { if (powerSaving) minOf(it, 2) else it }
}

/** Fixed local budgets. Persist stable names, not enum ordinals. */
internal enum class LocalReplyProfile(val contextTokens: Int, val outputTokens: Int, val label: String) {
    SHORT(1024, 64, "Krótki"),
    STANDARD(2048, 128, "Standardowy"),
    EXTENDED(2048, 256, "Rozszerzony"),
    CHAT(3072, 384, "Rozmowa"),
    MAIL(4096, 512, "Poczta"),
    NOTES(6144, 768, "Notatki"),
    ARTICLE(8192, 1024, "Artykuł"),
    SOURCE(10240, 512, "Długie źródła"),
    LESSON(12288, 1536, "Lekcja"),
    STUDY(16384, 2048, "Opracowanie"),
    ARCHIVE(20480, 1024, "Archiwum"),
    REPORT(24576, 3072, "Raport"),
    CHAPTER(28672, 3584, "Rozdział"),
    BOOK(32768, 4096, "Książka"),
    LARGE(36864, 4608, "Duży kontekst"),
    MAXIMUM(40960, 5120, "Maksymalny");

    val scale get() = (contextTokens / 2048).coerceIn(1, 20)
    val historyTurns get() = minOf(30, 2 * scale)
    val historyChars get() = 1000 * scale
    val questionChars get() = 2000 * scale
    companion object {
        fun fromStored(value: String?): LocalReplyProfile =
            entries.firstOrNull { it.name == value } ?: STANDARD
    }
}
