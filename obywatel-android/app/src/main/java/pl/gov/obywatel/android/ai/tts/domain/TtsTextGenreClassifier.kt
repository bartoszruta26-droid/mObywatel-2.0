// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

/**
 * Semantic character of a text. Genres are multi-label: a liturgical text can
 * also be theological and poetic; a state address can also be ceremonial.
 */
enum class TtsTextGenre {
    THEOLOGICAL,
    LITURGICAL,
    THEATRICAL,
    STAGE_ANNOUNCEMENT,
    STATE_OFFICIAL,
    LEGAL_NORMATIVE,
    EDUCATIONAL,
    MEDICAL,
    JOURNALISTIC,
    ENTERTAINMENT,
    CONVERSATIONAL,
    POETIC
}

enum class TtsTextRegister {
    SACRED,
    FORMAL,
    CEREMONIAL,
    DIDACTIC,
    TECHNICAL,
    NARRATIVE,
    INFORMAL,
    NEUTRAL
}

enum class TtsDeliveryMode {
    REVERENT,
    SOLEMN,
    DECLAMATORY,
    ANNOUNCER,
    AUTHORITATIVE,
    INSTRUCTIONAL,
    CLINICAL_CLEAR,
    NEWS_READING,
    STORYTELLING,
    LIVELY,
    CONVERSATIONAL,
    NEUTRAL
}

data class TtsGenreScore(val genre: TtsTextGenre, val score: Int) {
    init { require(score >= 0) }
}

data class TtsTextClassification(
    val genres: List<TtsGenreScore>,
    val primaryGenre: TtsTextGenre?,
    val register: TtsTextRegister,
    val deliveryMode: TtsDeliveryMode,
    val prosodyProfile: TtsProsodyProfile,
    val confidence: Float,
    val requiresHumanConfirmation: Boolean
) {
    init {
        require(confidence.isFinite() && confidence in 0f..1f)
        require(genres.map { it.genre }.distinct().size == genres.size)
        require(genres == genres.sortedByDescending { it.score })
        require(primaryGenre == genres.firstOrNull()?.genre)
    }
}

/**
 * Offline, explainable first-pass classifier. It intentionally returns several
 * genre labels and a confidence estimate rather than forcing every document
 * into one category. A local language model may later enrich the result, but
 * the deterministic result remains the safe fallback.
 */
object TtsTextGenreClassifier {
    private data class Rule(val genre: TtsTextGenre, val weight: Int, val pattern: Regex)

    private val rules = listOf(
        Rule(TtsTextGenre.THEOLOGICAL, 3, Regex("(?iu)\\b(?:teolog\\p{L}*|dogmat\\p{L}*|sakrament\\p{L}*|objawien\\p{L}*|zbawien\\p{L}*|wiar\\p{L}*|wierze|ojciec|ojca|ojcu|ojcem|syn boży|syna bożego|synem bożym|duch święty|ducha świętego|duchem świętym|pismo święte|pisma świętego|pismem świętym|ewangel\\p{L}*)\\b")),
        Rule(TtsTextGenre.LITURGICAL, 4, Regex("(?iu)\\b(liturgia|msza święta|nabożeństwo|modlitwa|psalm|czytanie|kolekta|antyfona|błogosławieństwo|amen)\\b")),
        Rule(TtsTextGenre.THEATRICAL, 4, Regex("(?iu)(\\b(akt pierwszy|akt drugi|scena pierwsza|scena druga|kurtyna|didaskalia|reżyseria|dramaturg)\\b|^[ \\t]*[A-ZĄĆĘŁŃÓŚŹŻ][A-ZĄĆĘŁŃÓŚŹŻ ]{1,24}:)")),
        Rule(TtsTextGenre.STAGE_ANNOUNCEMENT, 4, Regex("(?iu)\\b(szanowni państwo|prosimy o zajęcie miejsc|witamy na scenie|przed państwem|za chwilę wystąpi|zapraszamy na scenę|prowadzący|konferansjer)\\b")),
        Rule(TtsTextGenre.STATE_OFFICIAL, 4, Regex("(?iu)\\b(rzeczpospolita|prezydent|sejm|senat|rada ministrów|ministerstwo|urząd państwowy|obywatele|orędzie|ustawa budżetowa|rozporządzenie)\\b")),
        Rule(TtsTextGenre.LEGAL_NORMATIVE, 4, Regex("(?iu)\\b(art\\. ?\\d+|ust\\. ?\\d+|par\\. ?\\d+|kodeks|ustawa|rozporządzenie|przepis|strona umowy|pełnomocnik|podstawa prawna)\\b")),
        Rule(TtsTextGenre.EDUCATIONAL, 3, Regex("(?iu)\\b(lekcja|rozdział|cel kształcenia|efekty uczenia|definicja|ćwiczenie|zadanie|wykład|podręcznik|przykład)\\b")),
        Rule(TtsTextGenre.MEDICAL, 4, Regex("(?iu)\\b(pacjent|rozpoznanie|diagnoza|dawkowanie|przeciwwskazania|objawy|badanie|terapia|ciśnienie|tętno|recepta|rokowanie)\\b")),
        Rule(TtsTextGenre.JOURNALISTIC, 3, Regex("(?iu)\\b(według doniesień|korespondent|redakcja|serwis informacyjny|relacja na żywo|komunikat prasowy|świadkowie zdarzenia)\\b")),
        Rule(TtsTextGenre.ENTERTAINMENT, 3, Regex("(?iu)\\b(kabaret|żart|dowcip|quiz|konkurs|zabawa|skecz|komedia|show|występ artystyczny)\\b")),
        Rule(TtsTextGenre.CONVERSATIONAL, 2, Regex("(?iu)\\b(cześć|hej|co słychać|jak się masz|pogadajmy|moim zdaniem|wiesz co)\\b")),
        Rule(TtsTextGenre.POETIC, 3, Regex("(?iu)\\b(wiersz|strofa|zwrotka|refren|rym|wierszowany)\\b"))
    )

    fun classify(text: String): TtsTextClassification {
        if (text.isBlank()) return result(emptyList())
        val scores = rules.mapNotNull { rule ->
            val hits = rule.pattern.findAll(text).count()
            if (hits == 0) null else TtsGenreScore(rule.genre, (hits * rule.weight).coerceAtMost(20))
        }.sortedByDescending { it.score }
        return result(scores)
    }

    private fun result(scores: List<TtsGenreScore>): TtsTextClassification {
        val primary = scores.firstOrNull()?.genre
        val total = scores.sumOf { it.score }
        val confidence = when {
            primary == null -> 0.25f
            scores.size == 1 -> (0.45f + scores.first().score / 20f).coerceAtMost(0.9f)
            else -> (0.4f + scores.first().score.toFloat() / (total.coerceAtLeast(1)) * 0.5f).coerceAtMost(0.9f)
        }
        val register = when (primary) {
            TtsTextGenre.THEOLOGICAL, TtsTextGenre.LITURGICAL -> TtsTextRegister.SACRED
            TtsTextGenre.STATE_OFFICIAL, TtsTextGenre.LEGAL_NORMATIVE -> TtsTextRegister.FORMAL
            TtsTextGenre.STAGE_ANNOUNCEMENT -> TtsTextRegister.CEREMONIAL
            TtsTextGenre.EDUCATIONAL -> TtsTextRegister.DIDACTIC
            TtsTextGenre.MEDICAL -> TtsTextRegister.TECHNICAL
            TtsTextGenre.THEATRICAL, TtsTextGenre.POETIC -> TtsTextRegister.NARRATIVE
            TtsTextGenre.ENTERTAINMENT, TtsTextGenre.CONVERSATIONAL -> TtsTextRegister.INFORMAL
            else -> TtsTextRegister.NEUTRAL
        }
        val delivery = when (primary) {
            TtsTextGenre.THEOLOGICAL, TtsTextGenre.LITURGICAL -> TtsDeliveryMode.REVERENT
            TtsTextGenre.THEATRICAL, TtsTextGenre.POETIC -> TtsDeliveryMode.DECLAMATORY
            TtsTextGenre.STAGE_ANNOUNCEMENT -> TtsDeliveryMode.ANNOUNCER
            TtsTextGenre.STATE_OFFICIAL, TtsTextGenre.LEGAL_NORMATIVE -> TtsDeliveryMode.AUTHORITATIVE
            TtsTextGenre.EDUCATIONAL -> TtsDeliveryMode.INSTRUCTIONAL
            TtsTextGenre.MEDICAL -> TtsDeliveryMode.CLINICAL_CLEAR
            TtsTextGenre.JOURNALISTIC -> TtsDeliveryMode.NEWS_READING
            TtsTextGenre.ENTERTAINMENT -> TtsDeliveryMode.LIVELY
            TtsTextGenre.CONVERSATIONAL -> TtsDeliveryMode.CONVERSATIONAL
            null -> TtsDeliveryMode.NEUTRAL
        }
        val profile = when (primary) {
            TtsTextGenre.MEDICAL -> TtsProsodyProfile.MEDICAL
            TtsTextGenre.LEGAL_NORMATIVE, TtsTextGenre.STATE_OFFICIAL -> TtsProsodyProfile.LEGAL
            TtsTextGenre.EDUCATIONAL -> TtsProsodyProfile.EDUCATIONAL
            TtsTextGenre.CONVERSATIONAL, TtsTextGenre.ENTERTAINMENT -> TtsProsodyProfile.CONVERSATIONAL
            else -> TtsProsodyProfile.GENERAL
        }
        return TtsTextClassification(
            genres = scores,
            primaryGenre = primary,
            register = register,
            deliveryMode = delivery,
            prosodyProfile = profile,
            confidence = confidence,
            requiresHumanConfirmation = primary == null || confidence < 0.6f
        )
    }
}
