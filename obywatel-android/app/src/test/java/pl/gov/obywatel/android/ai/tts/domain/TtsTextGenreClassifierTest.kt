// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsTextGenreClassifierTest {
    @Test
    fun recognizesTheologicalAndLiturgicalTextAsMultipleGenres() {
        val result = TtsTextGenreClassifier.classify(
            "Modlitwa i liturgia odwołują się do teologii, sakramentu i Pisma Świętego."
        )
        assertTrue(result.genres.any { it.genre == TtsTextGenre.LITURGICAL })
        assertTrue(result.genres.any { it.genre == TtsTextGenre.THEOLOGICAL })
        assertEquals(TtsDeliveryMode.REVERENT, result.deliveryMode)
        assertEquals(TtsTextRegister.SACRED, result.register)
    }

    @Test
    fun recognizesTheatricalDialogueAndStageAnnouncements() {
        val theatre = TtsTextGenreClassifier.classify(
            "Akt pierwszy. SCENA PIERWSZA. Kurtyna. ANNA: Witaj!"
        )
        val stage = TtsTextGenreClassifier.classify(
            "Szanowni państwo, prosimy o zajęcie miejsc. Za chwilę wystąpi artysta."
        )
        assertEquals(TtsTextGenre.THEATRICAL, theatre.primaryGenre)
        assertEquals(TtsDeliveryMode.DECLAMATORY, theatre.deliveryMode)
        assertEquals(TtsTextGenre.STAGE_ANNOUNCEMENT, stage.primaryGenre)
        assertEquals(TtsDeliveryMode.ANNOUNCER, stage.deliveryMode)
    }

    @Test
    fun distinguishesStateAndNormativeLegalRegisters() {
        val result = TtsTextGenreClassifier.classify(
            "Prezydent przedstawia orędzie. Art. 5 ust. 2 określa podstawę prawną."
        )
        assertTrue(result.genres.any { it.genre == TtsTextGenre.STATE_OFFICIAL })
        assertTrue(result.genres.any { it.genre == TtsTextGenre.LEGAL_NORMATIVE })
        assertEquals(TtsProsodyProfile.LEGAL, result.prosodyProfile)
    }

    @Test
    fun choosesMedicalAndEducationalProfiles() {
        val medical = TtsTextGenreClassifier.classify("Pacjent, diagnoza i dawkowanie leku.")
        val educational = TtsTextGenreClassifier.classify("Lekcja: definicja, przykład i ćwiczenie.")
        assertEquals(TtsProsodyProfile.MEDICAL, medical.prosodyProfile)
        assertEquals(TtsDeliveryMode.CLINICAL_CLEAR, medical.deliveryMode)
        assertEquals(TtsProsodyProfile.EDUCATIONAL, educational.prosodyProfile)
        assertEquals(TtsDeliveryMode.INSTRUCTIONAL, educational.deliveryMode)
    }

    @Test
    fun emptyOrUnclassifiedTextRequestsConservativeFallback() {
        val result = TtsTextGenreClassifier.classify("Losowy ciąg bez charakterystycznych słów.")
        assertEquals(null, result.primaryGenre)
        assertEquals(TtsDeliveryMode.NEUTRAL, result.deliveryMode)
        assertTrue(result.requiresHumanConfirmation)
    }

    @Test
    fun genreScoresAreOrderedAndConfidenceIsBounded() {
        val result = TtsTextGenreClassifier.classify(
            "Liturgia i modlitwa. Teologia, sakrament i Pismo Święte."
        )
        assertFalse(result.genres.zipWithNext().any { (a, b) -> a.score < b.score })
        assertTrue(result.confidence in 0f..1f)
    }
}
