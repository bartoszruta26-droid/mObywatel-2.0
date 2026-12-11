// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.Locale

internal fun mailContactGroups(contacts: List<MailContact>): List<String> = contacts
    .flatMap { it.groups }.filter { it.isNotBlank() }.distinct()
    .sortedWith(compareBy<String> { it.lowercase(Locale.ROOT) }.thenBy { it })

internal fun filterMailContacts(contacts: List<MailContact>, query: String, group: String?): List<MailContact> {
    val term = query.trim()
    if (term.isEmpty() && group == null) return contacts
    val search = term.takeIf { it.isNotEmpty() }?.let(::MailContactSearchTerm)
    return contacts.filter { contact ->
        (group == null || group in contact.groups) && (search == null || contact.matches(search))
    }
}
