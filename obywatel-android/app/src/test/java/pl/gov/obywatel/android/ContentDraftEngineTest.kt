package pl.gov.obywatel.android

import org.junit.Assert.assertTrue
import org.junit.Test

class ContentDraftEngineTest {
    @Test fun targetsHaveDistinctFormats() {
        val prompts = ContentDraftTarget.values().map {
            ContentDraftRequest(it, "Anatomia").prompt()
        }
        assertTrue(prompts.distinct().size == 4)
        assertTrue(prompts.all { it.contains("Anatomia") && it.contains("Nie publikuj") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankTopic() {
        ContentDraftRequest(ContentDraftTarget.EMAIL, " ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedContext() {
        ContentDraftRequest(ContentDraftTarget.MOODLE, "Anatomia", context = "x".repeat(16001))
    }
}
