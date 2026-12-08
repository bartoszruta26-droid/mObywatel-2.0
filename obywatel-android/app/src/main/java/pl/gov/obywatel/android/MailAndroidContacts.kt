// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.ContactsContract.Data
import androidx.core.content.ContextCompat
import ezvcard.Ezvcard
import ezvcard.VCard
import ezvcard.VCardVersion

internal object MailAndroidContacts {
    const val SOURCE = "android-contacts"

    /** Existing system contacts are edited only in the system contact editor. */
    fun editIntent(contact: MailContact): android.content.Intent {
        require(contact.source == SOURCE && contact.href.isNotBlank())
        val uri = android.net.Uri.parse(contact.href)
        require(uri.scheme == "content" && uri.authority == ContactsContract.AUTHORITY &&
            uri.pathSegments.firstOrNull() == "contacts")
        return android.content.Intent(android.content.Intent.ACTION_EDIT, uri)
    }

    fun read(context: Context): List<MailContact> {
        require(ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
        val names = ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
        val emails = ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
        val phones = ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
        val organizations = ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
        data class Record(val id: String, val contactId: Long, val lookup: String?, var name: String, val emails: MutableSet<String> = linkedSetOf(),
            val phones: MutableSet<String> = linkedSetOf(), var company: String = "", var title: String = "")
        val records = linkedMapOf<String, Record>()
        val kinds = arrayOf(names, emails, phones, organizations)
        requireNotNull(context.contentResolver.query(Data.CONTENT_URI, arrayOf(Data.CONTACT_ID, Data.LOOKUP_KEY,
            Data.DISPLAY_NAME_PRIMARY, Data.MIMETYPE, Data.DATA1, Data.DATA4),
            Data.MIMETYPE + " IN (?,?,?,?)", kinds, null)).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(1)?.takeIf { it.isNotBlank() } ?: cursor.getString(0)
                val display = cursor.getString(2).orEmpty().take(200)
                val record = records.getOrPut(id) { Record(id, cursor.getLong(0), cursor.getString(1), display) }
                require(records.size <= 10000) { "Przekroczono limit 10000 kontaktów." }
                val value = cursor.getString(4).orEmpty().trim()
                when (cursor.getString(3)) {
                    names -> if (value.isNotBlank()) record.name = value.take(200)
                    emails -> validContactEmail(value)?.let { record.emails.add(it) }
                    phones -> if (value.isNotBlank()) record.phones.add(value.take(100))
                    organizations -> {
                        if (value.isNotBlank()) record.company = value.take(200)
                        cursor.getString(5)?.takeIf { it.isNotBlank() }?.let { record.title = it.take(200) }
                    }
                }
            }
        }
        return records.values.map { record ->
            val card = VCard()
            card.setFormattedName(record.name.ifBlank { record.emails.firstOrNull() ?: record.phones.firstOrNull() ?: "Kontakt" })
            record.emails.forEach { card.addEmail(it) }
            record.phones.forEach { card.addTelephoneNumber(it) }
            if (record.company.isNotBlank()) card.setOrganization(record.company)
            if (record.title.isNotBlank()) card.addTitle(record.title)
            val id = java.util.UUID.nameUUIDFromBytes(("android:" + record.id).toByteArray(Charsets.UTF_8)).toString()
            MailContact(id, Ezvcard.write(card).version(VCardVersion.V4_0).go(), SOURCE,
                record.lookup?.let { ContactsContract.Contacts.getLookupUri(record.contactId, it).toString() }.orEmpty())
        }
    }
}
