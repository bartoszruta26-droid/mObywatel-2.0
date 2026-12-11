// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import ezvcard.Ezvcard
import ezvcard.VCard
import ezvcard.VCardVersion
import jakarta.mail.internet.InternetAddress
import java.util.Locale
import java.util.UUID

internal data class MailContact(val id: String, val vcard: String, val source: String = "local", val href: String = "", val etag: String = "") {
    private val card by lazy { requireNotNull(Ezvcard.parse(vcard).first()) }
    val name: String get() = card.formattedName?.value.orEmpty().ifBlank { emails.firstOrNull().orEmpty() }
    val emails: List<String> get() = card.emails.mapNotNull { validContactEmail(it.value) }.distinctBy { it.lowercase(Locale.ROOT) }
    val groups: List<String> get() = card.categoriesList.flatMap { it.values }.distinct()
    // The vCard string is immutable; copy/edit creates a new contact and a fresh cache.
    private val foldedSearchText by lazy {
        foldContactSearch((listOf(name) + emails + groups).joinToString(" "))
    }
    fun matches(query: String): Boolean = matches(MailContactSearchTerm(query))
    fun matches(term: MailContactSearchTerm): Boolean = term.matchesFoldedText(foldedSearchText)
}

internal fun validContactEmail(raw: String): String? = runCatching {
    val parsed = InternetAddress(raw.trim(), true)
    parsed.validate()
    require(!parsed.isGroup && parsed.address.contains('@') && parsed.address.none { it.isISOControl() })
    parsed.address
}.getOrNull()

internal object MailContactCodec {
    const val MAX_IMPORT_BYTES = 8 * 1024 * 1024
    fun parse(raw: String, source: String = "local"): List<MailContact> {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_IMPORT_BYTES)
        val cards = Ezvcard.parse(raw).all()
        require(cards.isNotEmpty() && cards.size <= 10000) { "Brak wizytówek lub przekroczono limit importu." }
        return cards.map { card ->
            // The address book never imports OWD archive or identity-record extensions.
            require(card.extendedProperties.none { it.propertyName.startsWith("X-OWD-", true) }) { "To nie jest zwykła wizytówka kontaktowa." }
            if (card.formattedName?.value.isNullOrBlank()) {
                card.setFormattedName(card.emails.firstOrNull()?.value ?: "Kontakt")
            }
            val canonical = Ezvcard.write(card).version(VCardVersion.V4_0).go()
            require(canonical.toByteArray(Charsets.UTF_8).size <= 256 * 1024) { "Wizytówka przekracza limit 256 KiB." }
            MailContact(UUID.randomUUID().toString(), canonical, source)
        }
    }

    fun export(contacts: List<MailContact>, version: VCardVersion): String =
        Ezvcard.write(contacts.map { requireNotNull(Ezvcard.parse(it.vcard).first()) }).version(version).go()

    fun create(name: String, email: String, groups: List<String> = emptyList()): MailContact {
        val address = requireNotNull(validContactEmail(email))
        val card = VCard()
        card.setFormattedName(name.trim().ifBlank { address }.take(200))
        card.addEmail(address)
        if (groups.isNotEmpty()) card.addCategories(ezvcard.property.Categories().apply {
            values.addAll(groups.map { it.trim().take(100) }.filter { it.isNotBlank() }.distinct())
        })
        return MailContact(UUID.randomUUID().toString(), Ezvcard.write(card).version(VCardVersion.V4_0).go())
    }

    fun edit(contact: MailContact, name: String, emails: String, groups: String): MailContact {
        val card = requireNotNull(Ezvcard.parse(contact.vcard).first())
        val addresses = if (emails.isBlank()) emptyList() else emails.split(',').map {
            requireNotNull(validContactEmail(it)) { "Nieprawidłowy adres e-mail." }
        }.distinctBy { it.lowercase(Locale.ROOT) }
        require(name.isNotBlank())
        card.setFormattedName(name.trim().take(200))
        // Preserve unchanged address properties, including their types/parameters.
        if (addresses != contact.emails) {
            val existing = card.removeProperties(ezvcard.property.Email::class.java)
            addresses.forEach { address ->
                val property = existing.firstOrNull { it.value.equals(address, true) }
                if (property == null) card.addEmail(address) else card.addEmail(property)
            }
        }
        val tags = groups.split(',').map { it.trim().take(100) }.filter { it.isNotBlank() }.distinct()
        if (tags != contact.groups) {
            card.removeProperties(ezvcard.property.Categories::class.java)
            if (tags.isNotEmpty()) card.setCategories(*tags.toTypedArray())
        }
        val canonical = Ezvcard.write(card).version(VCardVersion.V4_0).go()
        require(canonical.toByteArray(Charsets.UTF_8).size <= 256 * 1024)
        return contact.copy(vcard = canonical)
    }

    fun fromSender(raw: String): MailContact {
        val sender = InternetAddress.parse(raw, true).single()
        val email = requireNotNull(validContactEmail(sender.address))
        return create(sender.personal.orEmpty(), email)
    }

    fun duplicatePairs(contacts: List<MailContact>): List<Pair<MailContact, MailContact>> {
        val seen = mutableMapOf<String, MailContact>()
        return buildList {
            contacts.forEach { contact ->
                contact.emails.forEach { email ->
                    val old = seen.putIfAbsent(email.lowercase(Locale.ROOT), contact)
                    if (old != null && old.id != contact.id) add(old to contact)
                }
            }
        }.distinctBy { it.first.id to it.second.id }
    }
}

internal object MailContactStore {
    private fun namespace(account: MailAccountConfig) = "contacts:" + account.cacheIdentity()

    @Synchronized
    fun load(context: Context, account: MailAccountConfig): List<MailContact> =
        MailIndexStore.load(context, namespace(account)).values.filter { it["type"] == "contact" }.map {
            MailContact(it.getValue("id"), it.getValue("vcard"), it.getValue("source"), it["href"].orEmpty(), it["etag"].orEmpty())
        }.sortedBy { it.name.lowercase(Locale.ROOT) }

    @Synchronized
    fun add(context: Context, account: MailAccountConfig, contacts: List<MailContact>) {
        val namespace = namespace(account)
        val all = (load(context, account) + contacts).associateBy { it.id }.values.toList()
        save(context, namespace, all)
    }

    @Synchronized
    fun cardDavToken(context: Context, account: MailAccountConfig, source: String): String? =
        MailIndexStore.readRecord(context, namespace(account), "meta")?.get("syncToken:$source")

    @Synchronized
    fun replaceCardDav(context: Context, account: MailAccountConfig, source: String, snapshot: MailCardDavSnapshot) {
        require(source.startsWith("carddav:") && snapshot.contacts.all { it.source == source })
        save(context, namespace(account), load(context, account).filterNot { it.source == source } + snapshot.contacts,
            source, snapshot.token)
    }

    @Synchronized
    fun replaceSource(context: Context, account: MailAccountConfig, source: String, contacts: List<MailContact>) {
        require(source != "local" && contacts.all { it.source == source })
        save(context, namespace(account), load(context, account).filterNot { it.source == source } + contacts, source, null)
    }

    @Synchronized
    fun mergeLocal(context: Context, account: MailAccountConfig, firstId: String, secondId: String) {
        require(firstId != secondId)
        val all = load(context, account)
        val first = all.single { it.id == firstId }
        val second = all.single { it.id == secondId }
        require(first.source == "local" && second.source == "local")
        require(first.emails.any { email -> second.emails.any { it.equals(email, true) } })
        val primary = requireNotNull(Ezvcard.parse(first.vcard).first())
        val secondary = requireNotNull(Ezvcard.parse(second.vcard).first())
        secondary.properties.forEach { property ->
            if (property !in primary.properties) primary.addProperty(property)
        }
        val canonical = Ezvcard.write(primary).version(VCardVersion.V4_0).go()
        require(canonical.toByteArray(Charsets.UTF_8).size <= 256 * 1024)
        save(context, namespace(account), all.filterNot { it.id == firstId || it.id == secondId } + first.copy(vcard = canonical))
    }

    private fun save(context: Context, namespace: String, contacts: List<MailContact>,
        changedSource: String? = null, token: String? = null) {
        val meta = MailIndexStore.readRecord(context, namespace, "meta").orEmpty().toMutableMap()
        meta["account"] = namespace
        if (changedSource != null) {
            val key = "syncToken:$changedSource"
            if (token == null) meta.remove(key) else meta[key] = token
        }
        // Persist contact snapshot and its token in the same encrypted database transaction.
        MailIndexStore.save(context, namespace, buildMap {
            put("meta", meta)
            contacts.forEach { contact ->
                put(contact.id, mapOf("type" to "contact", "id" to contact.id, "vcard" to contact.vcard, "source" to contact.source, "href" to contact.href, "etag" to contact.etag))
            }
        })
    }
}

internal fun mailAddresses(raw: String): List<String> = runCatching {
    InternetAddress.parse(raw, true).mapNotNull { validContactEmail(it.address) }
}.getOrDefault(emptyList())

internal fun mailHeaderHasAddress(header: MailHeader, address: String): Boolean =
    (mailAddresses(header.sender) + mailAddresses(header.recipient) + mailAddresses(header.cc))
        .any { it.equals(address, true) }

/** Finds the current recipient boundary without splitting quoted names or comments. */
private fun lastMailRecipientSeparator(input: String): Int {
    var last = -1
    var quoted = false
    var escaped = false
    var commentDepth = 0
    var angleDepth = 0
    var domainLiteral = false
    for (index in input.indices) {
        val ch = input[index]
        if (escaped) { escaped = false; continue }
        if (ch == '\\' && (quoted || commentDepth > 0 || domainLiteral)) {
            escaped = true
            continue
        }
        if (commentDepth > 0) {
            if (ch == '(') commentDepth++
            if (ch == ')') commentDepth--
            continue
        }
        if (quoted) {
            if (ch == '"') quoted = false
            continue
        }
        if (domainLiteral) {
            if (ch == ']') domainLiteral = false
            continue
        }
        when (ch) {
            '"' -> quoted = true
            '(' -> commentDepth = 1
            '[' -> domainLiteral = true
            '<' -> angleDepth++
            '>' -> if (angleDepth > 0) angleDepth--
            ',' -> if (angleDepth == 0) last = index
        }
    }
    return last
}

/** Decode an incomplete or complete quoted display name, not a quoted mailbox. */
private fun mailRecipientSearchTerm(raw: String): String {
    val term = raw.trim()
    if (!term.startsWith('"')) return term
    val name = StringBuilder(term.length)
    var escaped = false
    for (index in 1 until term.length) {
        val ch = term[index]
        if (escaped) {
            name.append(ch)
            escaped = false
        } else if (ch == '\\') {
            escaped = true
        } else if (ch == '"') {
            return if (index == term.lastIndex) name.toString().trim() else term
        } else {
            name.append(ch)
        }
    }
    if (escaped) name.append('\\')
    return name.toString().trim()
}

internal fun mailRecipientSuggestions(contacts: List<MailContact>, input: String): List<String> {
    val separator = lastMailRecipientSeparator(input)
    val term = mailRecipientSearchTerm(input.substring(separator + 1))
    if (term.isBlank()) return emptyList()
    val already = mailAddresses(if (separator >= 0) input.substring(0, separator) else "")
        .map { it.lowercase(Locale.ROOT) }.toSet()
    val search = MailContactSearchTerm(term)
    return contacts.asSequence().filter { it.matches(search) }.flatMap { it.emails }
        .distinctBy { it.lowercase(Locale.ROOT) }.filter { it.lowercase(Locale.ROOT) !in already }.take(8).toList()
}

internal fun mailApplySuggestion(input: String, suggestion: String): String {
    val separator = lastMailRecipientSeparator(input)
    return if (separator >= 0) input.substring(0, separator + 1) + " " + suggestion else suggestion
}
