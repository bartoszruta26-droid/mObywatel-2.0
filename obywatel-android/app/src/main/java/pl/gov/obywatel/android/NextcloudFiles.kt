// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject

internal data class CloudEntry(val name: String, val folder: Boolean)
internal class GuestUrl(val id: Long, val url: HttpUrl, val expires: String, val direct: Boolean)

internal fun cloudName(name: String): String {
    require(name.isNotBlank() && name != "." && name != ".." &&
        name.none { it == '/' || it == '\\' || it.isISOControl() })
    return name
}

internal fun childName(folder: HttpUrl, href: String): String? {
    val child = folder.resolve(href) ?: return null
    if (child.host != folder.host || child.port != folder.port || child.scheme != folder.scheme ||
        child.query != null || child.fragment != null || child.username != "" || child.password != "") return null
    val prefix = folder.pathSegments.dropLast(1)
    val path = child.pathSegments.dropLastWhile { it.isEmpty() }
    if (path.size != prefix.size + 1 || path.dropLast(1) != prefix) return null
    return runCatching { cloudName(path.last()) }.getOrNull()
}

internal fun cloudEntries(folder: HttpUrl, xml: String): List<CloudEntry> {
    require(!xml.contains("<!DOCTYPE", true))
    val parser = javax.xml.parsers.SAXParserFactory.newInstance().apply {
        isNamespaceAware = true
    }.newSAXParser()
    val entries = mutableListOf<CloudEntry>()
    var dav = false
    parser.parse(org.xml.sax.InputSource(xml.reader()), object : org.xml.sax.helpers.DefaultHandler() {
        var name: String? = null
        var directory = false
        var depth = 0
        var href: StringBuilder? = null
        override fun startElement(uri: String, local: String, q: String, attrs: org.xml.sax.Attributes) {
            depth++
            if (uri != "DAV:") return
            when (local) {
                "multistatus" -> dav = depth == 1
                "response" -> { name = null; directory = false }
                "href" -> if (depth == 3) href = StringBuilder()
                "collection" -> directory = true
            }
        }
        override fun characters(chars: CharArray, start: Int, length: Int) {
            href?.append(chars, start, length)
        }
        override fun endElement(uri: String, local: String, q: String) {
            if (uri == "DAV:" && local == "href" && depth == 3) {
                name = href?.let { childName(folder, it.toString()) }
                href = null
            }
            if (uri == "DAV:" && local == "response" && depth == 2) {
                name?.let { entries.add(CloudEntry(it, directory)) }
            }
            depth--
        }
    })
    check(dav)
    return entries.distinctBy { it.name }.sortedWith(compareBy({ !it.folder }, { it.name.lowercase() }))
}

internal fun guestRequest(path: List<String>, day: java.time.LocalDate, password: String): JSONObject {
    require(path.isNotEmpty())
    return JSONObject().put("path", "/" + path.map(::cloudName).joinToString("/"))
        .put("shareType", 3).put("permissions", 1).put("expireDate", day.toString())
        .apply { if (password.isNotEmpty()) put("password", password) }
}

internal class CloudBrowser(account: NextcloudAccount) {
    private val base = NextcloudUrls.base(account.server)
    private val client = NextcloudClient(account)
    private val root by lazy { NextcloudUrls.endpoint(base, "remote.php", "dav", "files", client.test().uid) }

    fun url(path: List<String>) = NextcloudUrls.endpoint(root, *path.map(::cloudName).toTypedArray())

    fun list(path: List<String>): List<CloudEntry> {
        val folder = url(path).newBuilder().addPathSegment("").build()
        return cloudEntries(folder, client.get(folder, "PROPFIND",
            """<d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/></d:prop></d:propfind>"""))
    }

    fun download(path: List<String>, target: () -> java.io.OutputStream) =
        client.transfer(url(path), null, target)

    fun upload(path: List<String>, resolver: ContentResolver, uri: Uri) {
        require(uri.scheme == "content")
        val (name, size) = requireNotNull(resolver.query(uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)).use {
            check(it.moveToFirst())
            val index = it.getColumnIndex(OpenableColumns.SIZE)
            cloudName(it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))) to
                if (index < 0 || it.isNull(index)) -1L else it.getLong(index)
        }
        client.transfer(url(path + name), object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength() = size
            override fun isOneShot() = true
            override fun writeTo(sink: BufferedSink) {
                requireNotNull(resolver.openInputStream(uri)).source().use { sink.writeAll(it) }
            }
        })
    }

    private fun api(vararg segments: String) = NextcloudUrls.endpoint(base, "ocs", "v2.php", "apps", *segments)
        .newBuilder().addQueryParameter("format", "json").build()

    fun create(path: List<String>, day: java.time.LocalDate, password: String, folder: Boolean): GuestUrl {
        val body = guestRequest(path, day, password)
        val result = JSONObject(client.get(api("files_sharing", "api", "v1", "shares"), "POST",
            ocs = true, json = body.toString())).getJSONObject("ocs")
        check(result.getJSONObject("meta").getString("status") == "ok")
        val data = result.getJSONObject("data")
        val id = data.getLong("id")
        try {
            val link = data.getString("url").toHttpUrl()
            val expiration = data.getString("expiration")
            check(expiration.substringBefore(' ') == day.toString() && data.getInt("permissions") == 1 &&
                data.getInt("share_type") == 3 && link.isHttps && link.host == base.host &&
                link.port == base.port && link.username.isEmpty() && link.password.isEmpty())
            return GuestUrl(id, link, expiration, !folder && password.isEmpty())
        } catch (error: Exception) {
            revoke(id)
            throw error
        }
    }

    fun revoke(id: Long) {
        val result = client.get(api("files_sharing", "api", "v1", "shares", id.toString()), "DELETE", ocs = true)
        check(JSONObject(result).getJSONObject("ocs").getJSONObject("meta").getString("status") == "ok")
    }
}
