// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import pl.gov.obywatel.android.ai.assistant.domain.*

internal object ReplyContinuation {
    const val DEFAULT = 2
    const val MAX = 8
    private const val TEXT_LIMIT = 65_536
    private val spaces = Regex("\\s+")

    private fun normalized(s: String) = s.trim().lowercase().replace(spaces, " ")

    // Drop an echoed suffix, including a partial sentence split at a token boundary.
    fun append(previous: String, next: String): String? {
        if (previous.isEmpty()) return next.takeIf { it.isNotBlank() }
        val old = normalized(previous)
        val candidate = normalized(next)
        if (candidate.isEmpty() || old.contains(candidate)) return null
        val left = previous.trimEnd()
        val right = next.trimStart()
        var overlap = minOf(left.length, right.length, 8192)
        while (overlap >= 8 && !left.regionMatches(left.length - overlap, right, 0, overlap, true)) overlap--
        val extra = if (overlap >= 8) right.drop(overlap) else next
        val key = normalized(extra)
        if (key.isEmpty() || old.contains(key)) return null
        // Reject restarts with a changed ending and nearly identical paragraphs.
        val words = key.split(' ')
        if (words.size >= 12) {
            val windows = words.windowed(6, 3).map { it.joinToString(" ") }
            val known = old.split(' ').windowed(6) { it.joinToString(" ") }.toHashSet()
            if (windows.count { it in known } * 5 >= windows.size * 4) return null
        }
        val separator = if (overlap >= 8 || previous.last().isWhitespace() || extra.first().isWhitespace() ||
            extra.first() in ".,:;!?)]}") "" else " "
        val joined = previous + separator + extra
        if (joined.length <= TEXT_LIMIT) return joined
        return joined.take(TEXT_LIMIT).dropLastWhile { it.isHighSurrogate() }
    }

    private fun context(question: String, answer: String, profile: LocalReplyProfile): List<LlmMessage> {
        val budget = minOf(profile.historyChars, profile.contextTokens / 2, 8192)
        val prompt = question.trim().take(budget / 3).dropLastWhile { it.isHighSurrogate() }
        val tail = answer.trimEnd().takeLast(budget - prompt.length).dropWhile { it.isLowSurrogate() }
        return listOf(
            LlmMessage(LlmMessageRole.USER, listOf(LlmContentPart.PlainText(prompt))),
            LlmMessage(LlmMessageRole.ASSISTANT, listOf(LlmContentPart.PlainText(tail)))
        )
    }

    suspend fun run(
        question: String, history: List<LlmMessage>, profile: LocalReplyProfile,
        maxResumes: Int, english: Boolean, preview: (String) -> Unit, metrics: (LocalReplyMetrics) -> Unit,
        generate: suspend (String, List<LlmMessage>, (String) -> Unit, (LocalReplyMetrics) -> Unit) -> String?
    ): String? {
        var answer = ""
        var totals: LocalReplyMetrics? = null
        val instruction = if (english)
            "Continue exactly where the previous answer stopped. Only write the missing part, without repeating or summarizing."
        else "Dokończ poprzednią odpowiedź od miejsca przerwania. Dopisz tylko brakującą część, bez powtórzeń i streszczenia."
        for (index in 0..maxResumes.coerceIn(0, MAX)) {
            currentCoroutineContext().ensureActive()
            var observed: LocalReplyMetrics? = null
            val first = index == 0
            val fragment = generate(if (first) question else instruction,
                if (first) history else context(question, answer, profile),
                if (first) preview else { _ -> Unit }, { observed = it })
            currentCoroutineContext().ensureActive()
            if (fragment.isNullOrBlank()) break
            val sample = observed ?: break
            val prior = totals
            totals = if (prior == null) sample else prior.copy(
                inputTokens = prior.inputTokens + sample.inputTokens,
                outputTokens = prior.outputTokens + sample.outputTokens,
                elapsedMillis = prior.elapsedMillis + sample.elapsedMillis,
                memoryAfterRelease = sample.memoryAfterRelease, endedByLimit = sample.endedByLimit)
            val combined = if (first) fragment else (append(answer, fragment) ?: break)
            answer = combined
            if (!first) preview(answer)
            if (!sample.endedByLimit || answer.length >= TEXT_LIMIT) break
        }
        currentCoroutineContext().ensureActive()
        totals?.let(metrics)
        return answer.takeIf { it.isNotBlank() }
    }
}
