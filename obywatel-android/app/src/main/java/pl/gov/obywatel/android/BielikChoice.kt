// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONObject

internal data class BielikChoice(
    val title: String, val repo: String, val name: String, val mb: Int, val hash: String, val url: String
) {
    fun resolve(): JSONObject {
        val connection = URL(url).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = "HEAD"
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("Accept-Encoding", "identity")
            require(connection.responseCode in listOf(200, 302, 307))
            return descriptor(connection.getHeaderField("X-Repo-Commit").orEmpty(),
                connection.getHeaderField("X-Linked-Size")?.toLongOrNull() ?: connection.contentLengthLong,
                (connection.getHeaderField("X-Linked-Etag") ?: connection.getHeaderField("ETag")).orEmpty().trim('"'))
        } finally {
            connection.disconnect()
        }
    }

    fun descriptor(revision: String, size: Long, digest: String): JSONObject {
        require(revision.matches(Regex("[a-f0-9]{40}")) && digest == hash)
        require(url.substringAfter("/resolve/").substringBefore('/') in setOf("main", revision))
        require(size in 1L..500_000_000_000L && kotlin.math.abs(size - mb * 1000000L) <= 100000000L)
        val part = JSONObject().put("name", name).put("size", size).put("sha256", hash)
            .put("url", "https://huggingface.co/$repo/resolve/$revision/$name?download=true")
        return JSONObject().put("title", title).put("repo", repo).put("revision", revision)
            .put("compact", true).put("medical", false).put("reserveMb", if (mb > 6000) 1280 else 768)
            .put("parts", JSONArray().put(part))
    }
}
