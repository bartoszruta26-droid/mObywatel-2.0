// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.Intent
import android.database.MatrixCursor
import android.os.*
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.system.ErrnoException
import android.system.OsConstants
import androidx.compose.runtime.mutableStateListOf
import java.io.FileNotFoundException
import java.util.UUID

internal data class DriveItem(val id: String, val name: String, val mime: String, val size: Int, val created: Long)

internal object SessionDrive {
    const val LIMIT = 32 * 1024 * 1024
    private val content = mutableMapOf<String, ByteArray>()
    private val timer by lazy { Handler(Looper.getMainLooper()) }
    val entries = mutableStateListOf<DriveItem>()
    private fun notify(c: Context) {
        val authority = c.packageName + ".sessiondrive"
        c.contentResolver.notifyChange(DocumentsContract.buildRootsUri(authority), null)
        c.contentResolver.notifyChange(DocumentsContract.buildChildDocumentsUri(authority, "root"), null)
    }
    @Synchronized fun add(c: Context, name: String, mime: String, bytes: ByteArray) {
        require(bytes.isNotEmpty() && entries.size < 40 && bytes.size <= LIMIT - entries.sumOf { it.size })
        val id = UUID.randomUUID().toString()
        val app = c.applicationContext
        content[id] = bytes
        entries.add(DriveItem(id, name, mime, bytes.size, System.currentTimeMillis()))
        timer.postDelayed({ remove(app, id) }, 900000L)
        notify(app)
    }
    @Synchronized fun remove(c: Context, id: String) {
        content.remove(id)?.fill(0) ?: return
        entries.removeAll { it.id == id }
        c.revokeUriPermission(DocumentsContract.buildDocumentUri(c.packageName + ".sessiondrive", id),
            Intent.FLAG_GRANT_READ_URI_PERMISSION)
        notify(c)
    }
    @Synchronized fun read(id: String, offset: Long, length: Int, buffer: ByteArray): Int {
        val bytes = content[id] ?: throw ErrnoException("read", OsConstants.EBADF)
        if (offset >= bytes.size) return 0
        if (offset < 0) throw ErrnoException("read", OsConstants.EINVAL)
        val count = minOf(length, buffer.size, bytes.size - offset.toInt())
        bytes.copyInto(buffer, 0, offset.toInt(), offset.toInt() + count)
        return count
    }
}

class SessionDriveProvider : DocumentsProvider() {
    private val io by lazy { Handler(HandlerThread("DocumentDrive").apply { start() }.looper) }
    override fun onCreate() = true
    override fun queryRoots(projection: Array<out String>?): MatrixCursor {
        val result = MatrixCursor(projection ?: arrayOf(Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE, Root.COLUMN_FLAGS, Root.COLUMN_MIME_TYPES, Root.COLUMN_ICON))
        if (SessionDrive.entries.isNotEmpty()) result.newRow()
            .add(Root.COLUMN_ROOT_ID, "session").add(Root.COLUMN_DOCUMENT_ID, "root")
            .add(Root.COLUMN_TITLE, "mObywatelska • Dysk").add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            .add(Root.COLUMN_MIME_TYPES, "*/*").add(Root.COLUMN_FLAGS, Root.FLAG_LOCAL_ONLY or
                Root.FLAG_SUPPORTS_SEARCH or Root.FLAG_SUPPORTS_RECENTS)
        return result
    }
    private fun rows(p: Array<out String>?, items: List<DriveItem>): MatrixCursor {
        val result = MatrixCursor(p ?: arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_FLAGS, Document.COLUMN_LAST_MODIFIED))
        for (item in items) result.newRow().add(Document.COLUMN_DOCUMENT_ID, item.id)
            .add(Document.COLUMN_DISPLAY_NAME, item.name).add(Document.COLUMN_MIME_TYPE, item.mime)
            .add(Document.COLUMN_SIZE, item.size).add(Document.COLUMN_FLAGS, 0)
            .add(Document.COLUMN_LAST_MODIFIED, item.created)
        val c = requireNotNull(context)
        result.setNotificationUri(c.contentResolver, DocumentsContract.buildChildDocumentsUri(c.packageName + ".sessiondrive", "root"))
        return result
    }
    private fun item(id: String) = SessionDrive.entries.toList().firstOrNull { it.id == id } ?: throw FileNotFoundException()
    override fun queryDocument(documentId: String, projection: Array<out String>?) = rows(projection,
        listOf(if (documentId == "root") DriveItem("root", "Dysk", Document.MIME_TYPE_DIR, 0, 0) else item(documentId)))
    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): MatrixCursor {
        if (parentDocumentId != "root") throw FileNotFoundException()
        return rows(projection, SessionDrive.entries.toList())
    }
    override fun queryRecentDocuments(rootId: String, projection: Array<out String>?) =
        rows(projection, SessionDrive.entries.toList().reversed())
    override fun querySearchDocuments(rootId: String, query: String, projection: Array<out String>?) =
        rows(projection, SessionDrive.entries.toList().filter { it.name.contains(query, true) })
    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException()
        signal?.throwIfCanceled()
        val length = item(documentId).size.toLong()
        val manager = requireNotNull(requireNotNull(context).getSystemService(StorageManager::class.java))
        return manager.openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, object : ProxyFileDescriptorCallback() {
            override fun onGetSize() = length
            override fun onRead(offset: Long, size: Int, data: ByteArray) = SessionDrive.read(documentId, offset, size, data)
            override fun onRelease() {}
        }, io)
    }
}
