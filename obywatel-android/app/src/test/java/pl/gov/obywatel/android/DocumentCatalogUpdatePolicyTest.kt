// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DocumentCatalogUpdatePolicyTest {
    private val policy = DocumentCatalogUpdatePolicy
    private fun base() = JSONObject("""{"title":"Dokument","fields":["Nazwa","Treść"],"defaults":{"f0":"A"},"suggestions":{"f1":["B"]}}""")

    @Test fun gitBlobHashUsesCanonicalGitEncoding() {
        assertEquals("e69de29bb2d1d6434b8b29ae775ad8c2e48c5391", policy.gitBlobSha(byteArrayOf()))
        assertEquals("ce013625030ba8dba906f756967f9e9ca394464a", policy.gitBlobSha("hello\n".toByteArray()))
    }

    @Test fun manifestRejectsDuplicateIdsUnsafePathsAndUnknownSchema() {
        fun manifest(ids: String, version: Int = 5) = JSONObject("""{"schemaVersion":$version,"locale":"pl-PL","documents":$ids}""")
        assertEquals(setOf("a", "b"), policy.manifest(manifest("""["a","b"]""")))
        assertTrue(runCatching { policy.manifest(manifest("""["a","a"]""")) }.isFailure)
        assertTrue(runCatching { policy.manifest(manifest("""["../a"]""")) }.isFailure)
        assertTrue(runCatching { policy.manifest(manifest("""["a"]""", 6)) }.isFailure)
    }

    @Test fun compatibleMetadataCanChangeButPersistentFieldsCannotMove() {
        val candidate = base().put("defaults", JSONObject().put("f0", "Zaktualizowana treść"))
        assertEquals("Zaktualizowana treść", policy.compatible(candidate, base()).getJSONObject("defaults").getString("f0"))
        assertTrue(runCatching { policy.compatible(base().put("title", "Inny dokument"), base()) }.isFailure)
        assertTrue(runCatching { policy.compatible(base().put("fields", org.json.JSONArray(listOf("Treść", "Nazwa"))), base()) }.isFailure)
        assertTrue(runCatching { policy.compatible(base().put("defaults", JSONObject().put("f99", "X")), base()) }.isFailure)
        assertTrue(runCatching { policy.compatible(base().put("defaults", JSONObject().put("f0", 1)), base()) }.isFailure)
        assertTrue(runCatching { policy.compatible(base().put("note", ""), base()) }.isFailure)
    }
}
