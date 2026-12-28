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
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

internal data class CloudEntry(val name: String, val folder: Boolean)
internal class GuestUrl(val id: Long, val url: HttpUrl, val expires: Long, val direct: Boolean)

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
    val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
    parser.setInput(xml.reader())
    val entries = mutableListOf<CloudEntry>()
    var name: String? = null
    var directory = false
    var dav = false
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.namespace != "DAV:") continue
        if (parser.eventType == XmlPullParser.START_TAG) when (parser.name) {
            "multistatus" -> dav = parser.depth == 1
            "response" -> { name = null; directory = false }
            "href" -> if (parser.depth == 3) name = childName(folder, parser.nextText())
            "collection" -> directory = true
        }
        if (parser.eventType == XmlPullParser.END_TAG && parser.name == "response") {
            name?.let { entries.add(CloudEntry(it, directory)) }
        }
    }
    check(dav)
    return entries.distinctBy { it.name }.sortedWith(compareBy({ !it.folder }, { it.name.lowercase() }))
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

    fun create(path: List<String>, seconds: Int, password: String, folder: Boolean): GuestUrl {
        val body = JSONObject().put("path", path.joinToString("/")).put("seconds", seconds)
            .put("password", password)
        val data = JSONObject(client.get(api("guestlinks", "api", "v1", "links"), "POST",
            ocs = true, json = body.toString())).getJSONObject("ocs").getJSONObject("data")
        val link = data.getString("url").toHttpUrl()
        check(link.isHttps && link.host == base.host && link.port == base.port &&
            link.username.isEmpty() && link.password.isEmpty())
        return GuestUrl(data.getLong("id"), link, data.getLong("expiresAt"), !folder && password.isEmpty())
    }

    fun revoke(id: Long) {
        val result = client.get(api("files_sharing", "api", "v1", "shares", id.toString()), "DELETE", ocs = true)
        check(JSONObject(result).getJSONObject("ocs").getJSONObject("meta").getString("status") == "ok")
    }
}
