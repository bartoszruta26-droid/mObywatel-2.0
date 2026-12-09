// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

class ApplicationNameTest {
    @Test fun allLauncherAliasesUseShortNameAndApplicationUsesFullName() {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val manifest = factory.newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val ns = "http://schemas.android.com/apk/res/android"
        val app = manifest.getElementsByTagName("application").item(0) as Element
        assertEquals("@string/app_name", app.getAttributeNS(ns, "label"))
        val aliases = app.getElementsByTagName("activity-alias")
        assertTrue(aliases.length > 0)
        var launchers = 0
        for (i in 0 until aliases.length) {
            val alias = aliases.item(i) as Element
            val categories = alias.getElementsByTagName("category")
            if ((0 until categories.length).any {
                    (categories.item(it) as Element).getAttributeNS(ns, "name") == "android.intent.category.LAUNCHER"
                }) {
                launchers++
                assertEquals(alias.getAttributeNS(ns, "name"), "@string/launcher_app_name", alias.getAttributeNS(ns, "label"))
            }
        }
        assertTrue(launchers > 0)
        val resources = factory.newDocumentBuilder().parse(File("src/main/res/values/strings.xml"))
        val nodes = resources.getElementsByTagName("string")
        val labels = (0 until nodes.length).associate {
            val node = nodes.item(it) as Element
            node.getAttribute("name") to node.textContent
        }
        assertEquals("mObywatelska 2.0", labels["app_name"])
        assertEquals("mObywatelska", labels["launcher_app_name"])
    }
}
