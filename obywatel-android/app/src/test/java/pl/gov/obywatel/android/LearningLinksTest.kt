// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Test

class LearningLinksTest {
    private fun checkLink(url: String, kind: String) = assertEquals(kind, LearningLinks.kind(URI(url)))

    @Test fun boundedPreview() {
        val link = "https://site.example/course/view.php?id=1"
        assertEquals(1, LearningLinks.find("Tekst $link. $link https://%").size)
        assertEquals(5, LearningLinks.find((1..10).joinToString(" ") { "$link$it" }).size)
        assertEquals(0, LearningLinks.find(" ".repeat(10000 - link.length) + link + "2").size)
    }

    @Test fun destinations() {
        checkLink("http://site.example/course/view.php?id=4", "")
        checkLink("https://a@site.example/course/view.php?id=4", "")
        checkLink("https://site.example:9443/course/view.php?id=4", "")
        checkLink("https://site.example/course/view.php?id=4#name", "")
        checkLink("https://site.example/course/view.php?id=2", "Moodle")
        checkLink("https://site.example/edu/mod/quiz/view.php?id=12", "Moodle")
        checkLink("https://site.example/course/view.php?id=2&token=x", "")
        checkLink("https://site.example/../course/view.php?id=1", "")
        checkLink("https://site.example/cms/index.php?option=com_content&view=article&id=4:abc&Itemid=23", "Joomla")
        checkLink("https://site.example/index.php?option=com_content&view=article&id=1", "Joomla")
        checkLink("https://site.example/index.php?option=com_content&view=article&id=2&redirect=x", "")
    }
}
