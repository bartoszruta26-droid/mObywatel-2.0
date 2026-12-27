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
import androidx.compose.runtime.mutableStateOf
import java.io.FileNotFoundException
import java.util.UUID

internal object PdfWindow {
    private val timer by lazy { Handler(Looper.getMainLooper()) }
    private var data = ByteArray(0)
    private var token = ""
    private var until = 0L
    val current = mutableStateOf<String?>(null)
    private fun authority(c: Context) = c.packageName + ".sharedpdf"
    private fun refresh(c: Context) {
        runCatching { c.contentResolver.notifyChange(DocumentsContract.buildRootsUri(authority(c)),null) }
        runCatching { c.contentResolver.notifyChange(DocumentsContract.buildChildDocumentsUri(authority(c),"root"),null) }
    }

    @Synchronized fun publish(c: Context, id: String, bytes: ByteArray) {
        revoke(c)
        data = bytes
        token = UUID.randomUUID().toString()
        val key = token
        until = SystemClock.elapsedRealtime() + 300_000
        current.value = id
        val app = c.applicationContext
        timer.postDelayed({ synchronized(this) { if (token == key) revoke(app) } },300_000)
        refresh(c)
    }

    @Synchronized fun revoke(c: Context) {
        if (token.isEmpty()) return
        val old = token
        token = ""
        current.value = null
        data.fill(0)
        data = ByteArray(0)
        runCatching { c.revokeUriPermission(DocumentsContract.buildDocumentUri(authority(c),old),
            Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        refresh(c)
    }

    @Synchronized fun active(): String? = token.takeIf { it.isNotEmpty() && SystemClock.elapsedRealtime() < until }
    @Synchronized fun size(key: String): Long {
        if (active() != key) throw FileNotFoundException()
        return data.size.toLong()
    }
    @Synchronized fun read(key: String, offset: Long, count: Int, buffer: ByteArray): Int {
        if (active() != key) throw ErrnoException("read",OsConstants.EACCES)
        if (offset >= data.size) return 0
        if (offset < 0) throw ErrnoException("read",OsConstants.EINVAL)
        val n = minOf(count,buffer.size,data.size-offset.toInt())
        data.copyInto(buffer,0,offset.toInt(),offset.toInt()+n)
        return n
    }
}

class SharedPdfProvider : DocumentsProvider() {
    private val io by lazy { Handler(HandlerThread("SharedPdf").apply { start() }.looper) }
    override fun onCreate() = true
    override fun queryRoots(projection: Array<out String>?): MatrixCursor {
        val cursor = MatrixCursor(projection ?: arrayOf(Root.COLUMN_ROOT_ID,Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE,Root.COLUMN_FLAGS,Root.COLUMN_MIME_TYPES,Root.COLUMN_ICON))
        if (PdfWindow.active() != null) cursor.newRow()
            .add(Root.COLUMN_ROOT_ID,"pdf").add(Root.COLUMN_DOCUMENT_ID,"root")
            .add(Root.COLUMN_TITLE,"mObywatel • PDF").add(Root.COLUMN_FLAGS,Root.FLAG_LOCAL_ONLY)
            .add(Root.COLUMN_MIME_TYPES,"application/pdf").add(Root.COLUMN_ICON,R.mipmap.ic_launcher)
        return cursor
    }
    private fun cursor(projection: Array<out String>?) = MatrixCursor(projection ?: arrayOf(
        Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE,
        Document.COLUMN_FLAGS,Document.COLUMN_SIZE))

    override fun queryDocument(documentId: String, projection: Array<out String>?): MatrixCursor {
        val root = documentId == "root"
        if (PdfWindow.active() == null) throw FileNotFoundException()
        val result = cursor(projection)
        result.newRow().add(Document.COLUMN_DOCUMENT_ID,documentId)
            .add(Document.COLUMN_DISPLAY_NAME,if (root) "mObywatel • PDF" else "Dokument.pdf")
            .add(Document.COLUMN_MIME_TYPE,if (root) Document.MIME_TYPE_DIR else "application/pdf")
            .add(Document.COLUMN_FLAGS,0).add(Document.COLUMN_SIZE,if (root) null else PdfWindow.size(documentId))
        return result
    }
    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): MatrixCursor {
        if (parentDocumentId != "root") throw FileNotFoundException()
        val result = PdfWindow.active()?.let { queryDocument(it,projection) } ?: cursor(projection)
        val c = requireNotNull(context)
        result.setNotificationUri(c.contentResolver,DocumentsContract.buildChildDocumentsUri(c.packageName+".sharedpdf","root"))
        return result
    }
    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException()
        signal?.throwIfCanceled()
        val length = PdfWindow.size(documentId)
        val storage = requireNotNull(requireNotNull(context).getSystemService(StorageManager::class.java))
        return storage.openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY,object : ProxyFileDescriptorCallback() {
            override fun onGetSize() = length
            override fun onRead(offset: Long,size: Int,data: ByteArray) = PdfWindow.read(documentId,offset,size,data)
            override fun onRelease() {}
        },io)
    }
}
