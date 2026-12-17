// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

/**
 * RFC 6350 vCard 4.0 codec used as the canonical OWD data payload.
 * OWD-specific metadata is carried only in registered-style X- properties;
 * the QR session offer and cryptographic envelope remain outside the vCard.
 */
internal object VCardCodec {
    private val fieldName = Regex("[A-Za-z0-9_-]{1,1024}")

    data class Card(
        val properties: Map<String, List<String>>,
        val extensions: Map<String, List<String>> = emptyMap()
    ) {
        fun first(name: String): String? = properties[name.uppercase()]?.firstOrNull()
    }

    fun encodeContact(fields: Map<String, String>): String {
        val normalized = fields.mapKeys { it.key.uppercase() }
        val displayName = normalized["FN"].orEmpty().trim()
        val structuredName = normalized["N"].orEmpty().trim()
        require(displayName.isNotBlank()) {
            "vCard 4.0 wymaga właściwości FN."
        }
        val lines = mutableListOf("BEGIN:VCARD", "VERSION:4.0")
        if (displayName.isNotBlank()) lines += "FN:${escape(displayName)}"
        lines += "N:${escapeStructured(structuredName.ifBlank { displayName })}"
        listOf("ORG", "TITLE", "TEL", "EMAIL", "URL", "ADR").forEach { key ->
            normalized[key].orEmpty().trim().takeIf { it.isNotBlank() }?.let {
                lines += "$key:${if (key == "ADR") escapeStructured(it) else escape(it)}"
            }
        }
        lines += "END:VCARD"
        return fold(lines).joinToString("\r\n") + "\r\n"
    }

    fun encodeOwdRecord(record: ShareableRecord): String {
        OwdSchemaRegistry.requireValid(record)
        val displayName = record.fields["displayName"]
            ?: record.fields["status"]
            ?: record.fields["office"]
            ?: record.schema
        val lines = mutableListOf(
            "BEGIN:VCARD",
            "VERSION:4.0",
            "FN:${escape(displayName)}",
            "N:${escape(displayName)}",
            "X-OWD-SCHEMA:${escape(record.schema)}",
            "X-OWD-SCHEMA-VERSION:${OwdSchemaRegistry.SCHEMA_VERSION}",
            "X-OWD-PROVENANCE:${record.provenance.name}"
        )
        record.issuerId?.let { lines += "X-OWD-ISSUER:${escape(it)}" }
        record.evidenceReference?.let { lines += "X-OWD-EVIDENCE:${escape(it)}" }
        record.issuedAtEpochSeconds?.let { lines += "X-OWD-ISSUED-AT:$it" }
        record.validUntilEpochSeconds?.let { lines += "X-OWD-VALID-UNTIL:$it" }
        record.fields.toSortedMap().forEach { (name, value) ->
            require(fieldName.matches(name)) { "Nieprawidłowa nazwa pola OWD." }
            lines += "X-OWD-FIELD;X-OWD-NAME=$name:${escape(value)}"
        }
        lines += "END:VCARD"
        return fold(lines).joinToString("\r\n") + "\r\n"
    }

    fun decode(raw: String, onProgress: (Int) -> Unit = {}): Card {
        require(raw.toByteArray(Charsets.UTF_8).size <= 256 * 1024 * 1024) { "Plik vCard przekracza limit 256 MB." }
        val lines = unfold(raw)
        require(lines.size >= 3 && lines.first().equals("BEGIN:VCARD", true) &&
            lines.last().equals("END:VCARD", true)) { "Nieprawidłowa struktura vCard." }
        val parsed = linkedMapOf<String, MutableList<String>>()
        val extensions = linkedMapOf<String, MutableList<String>>()
        var version: String? = null
        val bodyLines = lines.drop(1).dropLast(1)
        bodyLines.forEachIndexed { index, line ->
            if (index % 256 == 0 || index == bodyLines.lastIndex) {
                onProgress(if (bodyLines.isEmpty()) 100 else ((index + 1) * 100 / bodyLines.size))
            }
            val colon = findValueSeparator(line)
            require(colon > 0) { "Nieprawidłowy wiersz vCard." }
            val left = line.substring(0, colon)
            val rawValue = line.substring(colon + 1)
            val tokens = left.split(';')
            val property = tokens.first().substringAfterLast('.').uppercase()
            val value = unescape(rawValue)
            if (property == "VERSION") version = value
            if (property == "X-OWD-FIELD") {
                val name = tokens.drop(1).firstOrNull { it.startsWith("X-OWD-NAME=", true) }
                    ?.substringAfter('=') ?: error("Pole OWD bez nazwy.")
                require(fieldName.matches(name)) { "Nieprawidłowa nazwa pola OWD." }
                extensions.getOrPut("FIELD:$name") { mutableListOf() }.add(value)
            } else if (property.startsWith("X-")) {
                extensions.getOrPut(property) { mutableListOf() }.add(value)
            } else {
                parsed.getOrPut(property) { mutableListOf() }.add(value)
            }
        }
        require(version == "4.0") { "OWD obsługuje vCard 4.0 (RFC 6350)." }
        require(parsed["FN"]?.isNotEmpty() == true) { "Brak wymaganej właściwości FN." }
        return Card(parsed.mapValues { it.value.toList() }, extensions.mapValues { it.value.toList() })
    }


    /**
     * Application archive: one standards-compliant vCard 4.0 object with all
     * locally stored key/value entries carried as X-OWD-FIELD properties.
     * This is an application extension profile, not a universal vCard backup.
     */
    fun encodeArchive(fields: Map<String, String>, onProgress: (Int) -> Unit = {}): String {
        require(fields.isNotEmpty()) { "Brak danych do eksportu." }
        onProgress(0)
        val sortedFields = fields.toSortedMap()
        val lines = mutableListOf(
            "BEGIN:VCARD",
            "VERSION:4.0",
            "FN:${escape(fields["firstNames"]?.takeIf { it.isNotBlank() }?.let { "$it ${fields["lastName"].orEmpty()}".trim() } ?: "Archiwum danych obywatelskich")}",
            "N:${escapeStructured(fields["lastName"].orEmpty() + ";" + fields["firstNames"].orEmpty())}",
            "X-OWD-ARCHIVE-VERSION:2"
        )
        sortedFields.entries.forEachIndexed { index, entry ->
            val (name, value) = entry
            require(name.isNotBlank() && name.length <= 512) { "Nieprawidłowa nazwa pola archiwum." }
            val encodedName = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(name.toByteArray(Charsets.UTF_8))
            lines += "X-OWD-FIELD;X-OWD-NAME=$encodedName:${escape(value)}"
            if (index % 32 == 0 || index == sortedFields.size - 1) {
                onProgress((index + 1) * 100 / sortedFields.size)
            }
        }
        lines += "END:VCARD"
        val result = fold(lines).joinToString("\r\n") + "\r\n"
        require(result.toByteArray(Charsets.UTF_8).size <= 256 * 1024 * 1024) { "Archiwum przekracza limit 256 MB." }
        return result
    }

    /**
     * Imports either this application's full profile archive or an ordinary
     * contact vCard (2.1, 3.0 or 4.0). Standard contact properties are mapped
     * to the profile keys used by the local identity editor.
     */
    fun decodeForImport(raw: String, onProgress: (Int) -> Unit = {}): Map<String, String> {
        onProgress(0)
        val normalized = normalizeLegacyExport(raw)
        val declaresArchive = normalized.lineSequence().any { line ->
            line.substringBefore(':').substringBefore(';').substringAfterLast('.')
                .equals("X-OWD-ARCHIVE-VERSION", ignoreCase = true)
        }
        if (declaresArchive) {
            // A damaged or unsupported application archive must not silently
            // become a partial ordinary contact import.
            val archive = decodeArchive(normalized, onProgress)
            onProgress(100)
            return repairMojibake(archive)
        }
        require(normalized.toByteArray(Charsets.UTF_8).size <= 256 * 1024 * 1024) {
            "Plik vCard przekracza limit 256 MB."
        }
        val lines = unfold(normalized)
        require(lines.size >= 3 && lines.first().equals("BEGIN:VCARD", true) &&
            lines.last().equals("END:VCARD", true)) { "Nieprawidłowa struktura vCard." }

        val properties = linkedMapOf<String, MutableList<String>>()
        var version: String? = null
        val importLines = lines.drop(1).dropLast(1)
        importLines.forEachIndexed { index, line ->
            if (index % 256 == 0 || index == importLines.lastIndex) {
                onProgress(if (importLines.isEmpty()) 100 else ((index + 1) * 100 / importLines.size))
            }
            val colon = findValueSeparator(line)
            require(colon > 0) { "Nieprawidłowy wiersz vCard." }
            val left = line.substring(0, colon)
            val property = left.substringBefore(';').substringAfterLast('.').uppercase()
            val parameters = left.substringAfter(';', "").split(';').filter { it.isNotBlank() }
            val rawValue = line.substring(colon + 1)
            val value = unescape(rawValue)
            if (property == "VERSION") version = value
            else if (property == "PHOTO") {
                normalizePhotoProperty(rawValue, parameters)?.let { photo ->
                    properties.getOrPut("PHOTO") { mutableListOf() }.add(photo)
                }
            } else properties.getOrPut(property) { mutableListOf() }.add(value)
        }
        require(version in setOf("2.1", "3.0", "4.0")) {
            "Obsługiwane wersje vCard: 2.1, 3.0 i 4.0."
        }
        fun first(name: String): String = properties[name]?.firstOrNull().orEmpty().trim()
        val structuredName = properties["N"]?.firstOrNull().orEmpty()
        val nameParts = splitStructured(structuredName)
        val family = nameParts.getOrNull(0).orEmpty().trim()
        val given = nameParts.getOrNull(1).orEmpty().trim()
        val formatted = first("FN")
        val fallbackParts = formatted.split(Regex("\\s+"), limit = 2)
        val additional = nameParts.getOrNull(2).orEmpty().trim()
        val structuredGiven = listOf(given, additional).filter { it.isNotBlank() }.joinToString(" ")
        val firstNames = structuredGiven.ifBlank { fallbackParts.getOrNull(0).orEmpty() }
        val lastName = family.ifBlank { fallbackParts.getOrNull(1).orEmpty() }

        val result = linkedMapOf<String, String>()
        if (firstNames.isNotBlank()) result["firstNames"] = firstNames
        if (lastName.isNotBlank()) result["lastName"] = lastName
        if (first("BDAY").isNotBlank()) result["birthDate"] = first("BDAY")
        if (first("TEL").isNotBlank()) result["contactPhone"] = first("TEL")
        if (first("EMAIL").isNotBlank()) result["contactEmail"] = first("EMAIL")
        if (first("ORG").isNotBlank()) result["contactOrganization"] = first("ORG")
        if (first("TITLE").isNotBlank()) result["contactTitle"] = first("TITLE")
        if (first("URL").isNotBlank()) result["contactUrl"] = first("URL")
        if (first("ADR").isNotBlank()) result["contactAddress"] = first("ADR")
        properties["PHOTO"]?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { result["photo"] = it }
        require(result.isNotEmpty()) { "Wizytówka nie zawiera rozpoznawalnych danych kontaktowych." }
        return repairMojibake(result)
    }

    /**
     * Converts inline vCard PHOTO payloads to the profile's canonical Base64
     * representation. Remote PHOTO URIs are intentionally not fetched.
     */


    private fun normalizePhotoProperty(rawValue: String, parameters: List<String>): String? {
        val value = rawValue.trim()
        val dataUri = Regex(
            """^data:image/[A-Za-z0-9.+-]+;base64,(.*)$""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(value)?.groupValues?.getOrNull(1)
        val isInlineBinary = parameters.any { parameter ->
            parameter.equals("ENCODING=B", true) ||
                parameter.equals("ENCODING=BASE64", true) ||
                parameter.equals("VALUE=BINARY", true)
        }
        val encoded = dataUri ?: value.takeIf { isInlineBinary }
            ?: return null
        // Reject oversized payloads before decoding: malformed Base64 must not
        // force allocation of an oversized image buffer.
        val maximumPhotoBytes = 5 * 1024 * 1024
        val maximumBase64Chars = ((maximumPhotoBytes + 2) / 3) * 4
        require(encoded.count { !it.isWhitespace() } <= maximumBase64Chars) {
            "Zdjęcie vCard przekracza limit 5 MB."
        }
        val compact = encoded.filterNot(Char::isWhitespace)
        val decoded = java.util.Base64.getDecoder().decode(compact)
        require(decoded.isNotEmpty()) { "Zdjęcie vCard jest puste." }
        require(decoded.size <= maximumPhotoBytes) { "Zdjęcie vCard przekracza limit 5 MB." }
        return java.util.Base64.getEncoder().encodeToString(decoded)
    }

    /**
     * Older app builds wrote literal backslash-r/backslash-n separators into
     * some archives. Accept those files without changing normal vCard text.
     */
    private fun normalizeLegacyExport(raw: String): String {
        var text = raw.removePrefix("\uFEFF")
        val hasPhysicalSeparators = text.contains('\n') || text.contains('\r')

        // Some previous exports mixed real line endings with the two-character
        // escape sequences "\\r\\n", "\\n" or "\\r". Repair escaped
        // separators only when they occur immediately before a vCard line,
        // so literal backslash sequences inside property values are preserved.
        if (hasPhysicalSeparators) {
            val nextProperty = """(?=(?:BEGIN:VCARD|END:VCARD|[A-Za-z0-9.-]+(?:;[^:\r\n]*)?:))"""
            text = text.replace(Regex("""\\r\\n$nextProperty""", RegexOption.IGNORE_CASE), "\r\n")
            text = text.replace(Regex("""\\n$nextProperty""", RegexOption.IGNORE_CASE), "\n")
            text = text.replace(Regex("""\\r$nextProperty""", RegexOption.IGNORE_CASE), "\r")
        } else {
            text = text.replace("\\\\r\\\\n", "\r\n")
                .replace("\\\\n", "\n")
                .replace("\\\\r", "\r")
        }

        // RFC 6350 files may use CRLF; legacy writers also emitted LF, CR,
        // or mixtures. The parser receives one canonical separator.
        return text.replace("\r\n", "\n").replace('\r', '\n')
    }

    /**
     * Repairs common UTF-8-as-Windows-1252/Latin-1 mojibake only when clear
     * corruption markers are present and the conversion reduces them.
     */
    private fun repairMojibake(values: Map<String, String>): Map<String, String> =
        values.mapValues { (_, value) -> repairMojibake(value) }

    private fun repairMojibake(value: String): String {
        val markers = listOf("Ã", "Å", "Ä", "Â", "â€", "ðŸ", "Ĺ", "Ä…", "Ä™")
        fun score(text: String): Int = markers.sumOf { marker -> marker.toRegex().findAll(text).count() }
        if (score(value) == 0) return value
        val candidates = listOf("windows-1250", "windows-1252", "ISO-8859-1").mapNotNull { charsetName ->
            runCatching {
                val encoder = java.nio.charset.Charset.forName(charsetName).newEncoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                val encoded = encoder.encode(java.nio.CharBuffer.wrap(value))
                val bytes = ByteArray(encoded.remaining())
                encoded.get(bytes)
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
            }.getOrNull()
        }
        return candidates.minByOrNull(::score)?.takeIf { score(it) < score(value) } ?: value
    }

    private fun splitStructured(value: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        value.forEach { char ->
            when {
                escaped -> { current.append('\u005c').append(char); escaped = false }
                char == '\u005c' -> escaped = true
                char == ';' -> { parts += unescape(current.toString()); current.setLength(0) }
                else -> current.append(char)
            }
        }
        if (escaped) current.append('\u005c')
        parts += unescape(current.toString())
        return parts
    }

    fun decodeArchive(raw: String, onProgress: (Int) -> Unit = {}): Map<String, String> {
        val card = decode(raw, onProgress)
        val archiveVersion = card.extensions["X-OWD-ARCHIVE-VERSION"]?.singleOrNull()
        require(archiveVersion in setOf("1", "2")) {
            "Plik nie jest obsługiwanym archiwum danych tej aplikacji."
        }
        val values = card.extensions.filterKeys { it.startsWith("FIELD:") }
            .mapKeys { entry ->
                val storedName = entry.key.removePrefix("FIELD:")
                val originalName = if (archiveVersion == "2") {
                    val bytes = java.util.Base64.getUrlDecoder().decode(storedName)
                    require(java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) == storedName) {
                        "Niekanoniczna nazwa pola archiwum."
                    }
                    Charsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                        .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                } else storedName
                require(originalName.isNotBlank() && originalName.length <= 512) { "Nieprawidłowa nazwa pola archiwum." }
                originalName
            }
            .mapValues { (_, entries) -> entries.singleOrNull() ?: error("Pole archiwum ma wiele wartości.") }
        require(values.size == card.extensions.keys.count { it.startsWith("FIELD:") }) {
            "Archiwum zawiera powtórzone nazwy pól."
        }
        require(values.isNotEmpty()) { "Archiwum nie zawiera danych." }
        return values
    }

    fun decodeOwdRecord(raw: String): ShareableRecord {
        val card = decode(raw)
        val schema = card.extensions["X-OWD-SCHEMA"]?.singleOrNull()
            ?: error("vCard nie zawiera schematu OWD.")
        require(card.extensions["X-OWD-SCHEMA-VERSION"]?.singleOrNull()?.toIntOrNull() == OwdSchemaRegistry.SCHEMA_VERSION) {
            "Nieobsługiwana wersja schematu OWD."
        }
        val provenance = DataProvenance.valueOf(
            card.extensions["X-OWD-PROVENANCE"]?.singleOrNull() ?: error("Brak pochodzenia danych OWD.")
        )
        val fields = card.extensions.filterKeys { it.startsWith("FIELD:") }
            .mapKeys { it.key.removePrefix("FIELD:") }
            .mapValues { (_, values) -> values.singleOrNull() ?: error("Pole OWD ma wielokrotne wartości.") }
        val record = ShareableRecord(
            schema = schema,
            fields = fields,
            provenance = provenance,
            issuerId = card.extensions["X-OWD-ISSUER"]?.singleOrNull(),
            evidenceReference = card.extensions["X-OWD-EVIDENCE"]?.singleOrNull(),
            issuedAtEpochSeconds = card.extensions["X-OWD-ISSUED-AT"]?.singleOrNull()?.toLongOrNull(),
            validUntilEpochSeconds = card.extensions["X-OWD-VALID-UNTIL"]?.singleOrNull()?.toLongOrNull()
        )
        OwdSchemaRegistry.requireValid(record)
        return record
    }

    private fun escapeStructured(value: String): String = value.split(";").joinToString(";") { escape(it) }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace(",", "\\,")
        .replace(";", "\\;")

    private fun unescape(value: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < value.length) {
            if (value[i] == '\\' && i + 1 < value.length) {
                i++
                out.append(when (value[i]) {
                    'n', 'N' -> '\n'
                    else -> value[i]
                })
            } else out.append(value[i])
            i++
        }
        return out.toString()
    }

    internal fun unfold(raw: String): List<String> {
        val result = mutableListOf<String>()
        var current: StringBuilder? = null
        for (line in raw.lineSequence()) {
            if (line.isEmpty()) continue
            val previous = current
            if (previous != null && (line.startsWith(" ") || line.startsWith("\t"))) {
                previous.append(line, 1, line.length)
            } else {
                if (previous != null) result.add(previous.toString())
                current = StringBuilder(line)
            }
        }
        current?.let { result.add(it.toString()) }
        return result
    }

    internal fun fold(lines: List<String>): List<String> {
        val result = mutableListOf<String>()
        lines.forEach { line ->
            var current = StringBuilder()
            var octets = 0
            var index = 0
            while (index < line.length) {
                val point = Character.codePointAt(line, index)
                require(point !in 0xD800..0xDFFF) { "Nieprawidłowy znak Unicode w danych vCard." }
                val count = when {
                    point <= 0x7F -> 1
                    point <= 0x7FF -> 2
                    point <= 0xFFFF -> 3
                    else -> 4
                }
                if (octets + count > 75) {
                    result += current.toString()
                    current = StringBuilder(" ")
                    octets = 1
                }
                current.appendCodePoint(point)
                octets += count
                index += Character.charCount(point)
            }
            result += current.toString()
        }
        return result
    }

    internal fun findValueSeparator(line: String): Int {
        var quoted = false
        line.forEachIndexed { index, char ->
            if (char == '"') quoted = !quoted
            if (char == ':' && !quoted) return index
        }
        return -1
    }
}

/**
 * Rozszerzony profil wizytówki w formacie vCard 4.0: RFC 6350 z aktualizacjami
 * RFC 9554 i RFC 9555. Pola standardowe pozostają interoperacyjne, a dane
 * specyficzne dla aplikacji są jawnie przenoszone w rozszerzeniach X-BCARD-*.
 */
internal object ContactBusinessCardCodec {
    private val fieldProperties = linkedMapOf(
        "honorificPrefix" to "X-BCARD-HONORIFIC-PREFIX",
        "honorificSuffix" to "X-BCARD-HONORIFIC-SUFFIX",
        "department" to "X-BCARD-DEPARTMENT",
        "roleDescription" to "X-BCARD-ROLE",
        "phoneMobile" to "X-BCARD-PHONE-MOBILE",
        "phoneWork" to "X-BCARD-PHONE-WORK",
        "socialFacebook" to "X-BCARD-FACEBOOK",
        "socialInstagram" to "X-BCARD-INSTAGRAM",
        "socialLinkedin" to "X-BCARD-LINKEDIN",
        "socialYoutube" to "X-BCARD-YOUTUBE",
        "socialX" to "X-BCARD-SOCIAL-X",
        "socialOther" to "X-BCARD-SOCIAL-OTHER",
        "competencies" to "X-BCARD-COMPETENCIES",
        "qualifications" to "X-BCARD-QUALIFICATIONS",
        "services" to "X-BCARD-SERVICES",
        "languages" to "X-BCARD-LANGUAGES",
        "availability" to "X-BCARD-AVAILABILITY",
        "contactNotes" to "X-BCARD-NOTES",
        "logoUrl" to "X-BCARD-LOGO-URL"
    )
    private val propertyFields = fieldProperties.entries.associate { it.value to it.key }

    private fun escapeValue(value: String): String = value
        .replace("\r\n", "\n").replace('\r', '\n')
        .replace("\\", "\\\\")
        .replace("\n", "\\n")
        .replace(",", "\\,")
        .replace(";", "\\;")

    private fun unescapeValue(value: String): String {
        val result = StringBuilder()
        var index = 0
        while (index < value.length) {
            if (value[index] == '\\' && index + 1 < value.length) {
                index++
                result.append(when (value[index]) {
                    'n', 'N' -> '\n'
                    else -> value[index]
                })
            } else result.append(value[index])
            index++
        }
        return result.toString()
    }

    private fun splitStructuredValue(value: String): List<String> {
        val result = mutableListOf<String>()
        val part = StringBuilder()
        var escaped = false
        value.forEach { character ->
            when {
                escaped -> { part.append('\\').append(character); escaped = false }
                character == '\\' -> escaped = true
                character == ';' -> { result += unescapeValue(part.toString()); part.setLength(0) }
                else -> part.append(character)
            }
        }
        if (escaped) part.append('\\')
        result += unescapeValue(part.toString())
        return result
    }

    private fun telephoneLine(value: String, type: String): String {
        val trimmed = value.trim()
        require('\r' !in trimmed && '\n' !in trimmed) { "Numer telefonu musi zajmować jeden wiersz." }
        val suppliedUri = trimmed.takeIf { it.startsWith("tel:", ignoreCase = true) }
        val compactNumber = trimmed.replace(Regex("[\\s().-]"), "")
        val e164Uri = compactNumber.takeIf {
            Regex("""^\+[1-9][0-9]{1,14}(?:;ext=[0-9]+)?$""").matches(it)
        }?.let { "tel:$it" }
        val uri = suppliedUri ?: e164Uri
        return if (uri != null) {
            "TEL;VALUE=uri;TYPE=$type:$uri"
        } else {
            // RFC 6350 dopuszcza jawne VALUE=text; zachowujemy numery lokalne
            // bez dopisywania nieznanego kodu kraju lub phone-context.
            "TEL;VALUE=text;TYPE=$type:${escapeValue(trimmed)}"
        }
    }

    fun encode(fields: Map<String, String>): String {
        val given = fields["firstNames"].orEmpty().trim()
        val family = fields["lastName"].orEmpty().trim()
        val organization = fields["contactOrganization"].orEmpty().trim()
        val displayName = if (given.isBlank() && family.isBlank()) organization else {
            listOf(fields["honorificPrefix"].orEmpty(), given, family, fields["honorificSuffix"].orEmpty())
                .map { it.trim() }.filter { it.isNotBlank() }.joinToString(" ")
        }
        require(displayName.isNotBlank()) { "Wizytówka wymaga imienia i nazwiska albo nazwy organizacji." }
        val lines = mutableListOf("BEGIN:VCARD", "VERSION:4.0", "FN:${escapeValue(displayName)}")
        val organizationCard = given.isBlank() && family.isBlank() && organization.isNotBlank()
        if (given.isNotBlank() || family.isNotBlank()) {
            val components = listOf(family, given, "", fields["honorificPrefix"].orEmpty(), fields["honorificSuffix"].orEmpty())
            lines += "N:" + components.joinToString(";") { escapeValue(it) }
        }
        lines += if (organizationCard) "KIND:org" else "KIND:individual"
        if (organization.isNotBlank()) {
            val department = fields["department"].orEmpty().takeIf { it.isNotBlank() }
            lines += "ORG:" + listOfNotNull(organization, department).joinToString(";") { escapeValue(it) }
        }
        fields["contactNotes"]?.takeIf { it.isNotBlank() }?.let { lines += "NOTE:${escapeValue(it)}" }
        fields["contactTitle"].orEmpty().takeIf { it.isNotBlank() }?.let { lines += "TITLE:${escapeValue(it)}" }
        fields["roleDescription"].orEmpty().takeIf { it.isNotBlank() }?.let { lines += "ROLE:${escapeValue(it)}" }
        fields["contactPhone"].orEmpty().takeIf { it.isNotBlank() }?.let { lines += telephoneLine(it, "voice") }
        fields["phoneMobile"].orEmpty().takeIf { it.isNotBlank() }?.let { lines += telephoneLine(it, "cell,voice") }
        fields["phoneWork"].orEmpty().takeIf { it.isNotBlank() }?.let { lines += telephoneLine(it, "work,voice") }
        fields["contactEmail"].orEmpty().takeIf { it.isNotBlank() }?.let { lines += "EMAIL;TYPE=work:${escapeValue(it)}" }
        fields["contactUrl"].orEmpty().takeIf { it.isNotBlank() }?.let { lines += "URL:${escapeValue(it)}" }
        fields["contactAddress"].orEmpty().takeIf { it.isNotBlank() }?.let {
            lines += "ADR;TYPE=work:${listOf("", "", it, "", "", "", "").joinToString(";") { escapeValue(it) }}"
        }
        fieldProperties.forEach { (key, property) ->
            fields[key]?.takeIf { it.isNotBlank() }?.let { lines += "$property:${escapeValue(it)}" }
        }
        images.forEach { (property, spec) ->
            fields[spec.field]?.takeIf { it.isNotBlank() }?.let { encoded ->
                val bytes = spec.decodeBytes(encoded)
                val data = java.util.Base64.getEncoder().encodeToString(bytes)
                lines += "$property:data:${imageMime(bytes)};base64,$data"
            }
        }
        lines += "END:VCARD"
        return VCardCodec.fold(lines).joinToString("\r\n", postfix = "\r\n")
    }

    private data class ImageSpec(val field: String, val label: String, val limitMiB: Int) {
        fun decodeBytes(encoded: String): ByteArray {
            val limit = limitMiB * 1024 * 1024
            val message = "$label przekracza limit $limitMiB MiB."
            require(encoded.count { !it.isWhitespace() } <= ((limit + 2) / 3) * 4) { message }
            val bytes = java.util.Base64.getDecoder().decode(encoded.filterNot(Char::isWhitespace))
            require(bytes.isNotEmpty()) { "Brak danych obrazu ($field)." }
            require(bytes.size <= limit) { message }
            return bytes
        }
    }

    private val images = mapOf(
        "PHOTO" to ImageSpec("photo", "Zdjęcie", 5),
        "LOGO" to ImageSpec("companyLogo", "Logo", 2)
    )

    private fun imageMime(bytes: ByteArray): String {
        val header = String(bytes, 0, minOf(12, bytes.size), Charsets.ISO_8859_1)
        return when {
            header.startsWith("\u0089PNG\r\n\u001a\n") -> "image/png"
            header.startsWith("GIF87a") || header.startsWith("GIF89a") -> "image/gif"
            header.startsWith("RIFF") && header.endsWith("WEBP") && header.length == 12 -> "image/webp"
            else -> "image/jpeg"
        }
    }

    private val imageHeader = Regex("""^data:image/[A-Za-z0-9.+-]+;base64,""", RegexOption.IGNORE_CASE)

    private fun inlineImage(left: String, value: String): String? {
        val header = imageHeader.find(value)
        if (header != null) return value.substring(header.range.last + 1)
        val binary = parameters(left).any {
            val name = it.substringBefore('=').uppercase()
            val mode = it.substringAfter('=', "").trim('"').uppercase()
            (name == "ENCODING" && mode in setOf("B", "BASE64")) || (name == "VALUE" && mode == "BINARY")
        }
        return value.takeIf { binary && ':' !in it }
    }

    private val parameterPattern = Regex("""(?:[^;"]++|"[^"]*")++""")

    private fun parameters(left: String) = parameterPattern.findAll(left).drop(1).map { it.value }

    private fun types(left: String) = parameters(left)
        .filter { '=' !in it || it.startsWith("TYPE=", ignoreCase = true) }
        .flatMap { it.substringAfter('=').split(',') }
        .map { it.trim().trim('"').lowercase() }.toSet()

    private fun preference(left: String): Int {
        val rank = parameters(left).firstOrNull { it.startsWith("PREF=", ignoreCase = true) }
            ?.substringAfter('=')?.trim('"')?.toIntOrNull()
        return rank?.takeIf { it in 1..100 } ?: if ("pref" in types(left)) 1 else 101
    }

    private fun phoneEntry(left: String, value: String): Pair<String, String>? {
        val phone = if (value.startsWith("tel:", ignoreCase = true)) {
            value.substringAfter(':')
        } else {
            unescapeValue(value)
        }
        if (phone.isBlank()) return null
        val types = types(left)
        val field = when {
            "cell" in types || "mobile" in types -> "phoneMobile"
            "work" in types -> "phoneWork"
            else -> "contactPhone"
        }
        return field to phone
    }

    fun decode(raw: String): Map<String, String> {
        val unfolded = VCardCodec.unfold(raw.removePrefix("\uFEFF"))
        require(unfolded.firstOrNull()?.equals("BEGIN:VCARD", true) == true &&
            unfolded.lastOrNull()?.equals("END:VCARD", true) == true) { "Nieprawidłowa wizytówka vCard." }
        val rawValues = linkedMapOf<String, MutableList<String>>()
        val values = linkedMapOf<String, MutableList<String>>()
        val phones = mutableMapOf<String, Pair<Int, String>>()
        val preferred = mutableMapOf<String, Pair<Int, String>>()
        val rankedKeys = setOf("EMAIL", "URL", "ADR")
        var version: String? = null
        unfolded.drop(1).dropLast(1).forEach { line ->
            val colon = VCardCodec.findValueSeparator(line)
            require(colon > 0) { "Nieprawidłowa właściwość vCard." }
            val left = line.substring(0, colon)
            val key = left.substringBefore(';').substringAfterLast('.').uppercase()
            val value = line.substring(colon + 1)
            require(key != "BEGIN" && key != "END") { "Wybierz pojedynczą wizytówkę." }
            if (key == "VERSION") {
                require(version == null) { "Powtórzona wersja wizytówki." }
                version = value
            }
            if (value.isBlank()) return@forEach
            val image = images[key]
            if (image != null) {
                val rank = preference(left)
                if (rank >= (preferred[key]?.first ?: Int.MAX_VALUE)) return@forEach
                val payload = inlineImage(left, value) ?: return@forEach
                val bytes = image.decodeBytes(payload)
                preferred[key] = rank to java.util.Base64.getEncoder().encodeToString(bytes)
                return@forEach
            }
            if (key == "TEL") {
                val (field, number) = phoneEntry(left, value) ?: return@forEach
                val rank = preference(left)
                if (rank < (phones[field]?.first ?: Int.MAX_VALUE)) phones[field] = rank to number
                return@forEach
            }
            if (key in rankedKeys) {
                val rank = preference(left)
                if (rank < (preferred[key]?.first ?: Int.MAX_VALUE)) preferred[key] = rank to value
                return@forEach
            }
            rawValues.getOrPut(key) { mutableListOf() }.add(value)
            values.getOrPut(key) { mutableListOf() }.add(unescapeValue(value))
        }
        require(version in setOf("2.1", "3.0", "4.0")) { "Obsługiwane wersje wizytówek: 2.1, 3.0 i 4.0." }
        val result = linkedMapOf<String, String>()
        val name = rawValues["N"]?.firstOrNull()?.let(::splitStructuredValue).orEmpty()
        listOfNotNull(name.getOrNull(1), name.getOrNull(2)).filter { it.isNotBlank() }
            .joinToString(" ").takeIf { it.isNotBlank() }?.let { result["firstNames"] = it }
        name.firstOrNull()?.takeIf { it.isNotBlank() }?.let { result["lastName"] = it }
        name.getOrNull(3)?.takeIf { it.isNotBlank() }?.let { result["honorificPrefix"] = it }
        name.getOrNull(4)?.takeIf { it.isNotBlank() }?.let { result["honorificSuffix"] = it }
        val org = rawValues["ORG"]?.firstOrNull()?.let(::splitStructuredValue).orEmpty()
        org.firstOrNull()?.takeIf { it.isNotBlank() }?.let { result["contactOrganization"] = it }
        org.drop(1).filter { it.isNotBlank() }.joinToString("; ").takeIf { it.isNotBlank() }?.let {
            result["department"] = it
        }
        if (result.keys.none { it in setOf("firstNames", "lastName", "contactOrganization") }) {
            val field = if (values["KIND"]?.firstOrNull().equals("org", true)) "contactOrganization" else "firstNames"
            values["FN"]?.firstOrNull { it.isNotBlank() }?.let { result[field] = it }
        }
        values["TITLE"]?.firstOrNull()?.let { result["contactTitle"] = it }
        values["ROLE"]?.firstOrNull()?.let { result["roleDescription"] = it }
        values["NOTE"]?.firstOrNull()?.let { result["contactNotes"] = it }
        preferred["URL"]?.second?.let { result["contactUrl"] = unescapeValue(it) }
        preferred["EMAIL"]?.second?.let { result["contactEmail"] = unescapeValue(it) }
        preferred["ADR"]?.second?.let(::splitStructuredValue)?.take(7)?.filter { it.isNotBlank() }
            ?.joinToString(", ")?.takeIf { it.isNotBlank() }?.let { result["contactAddress"] = it }
        images.forEach { (property, spec) ->
            preferred[property]?.second?.let { result[spec.field] = it }
        }
        propertyFields.forEach { (property, field) -> values[property]?.firstOrNull()?.let { result[field] = it } }
        phones.forEach { (field, entry) -> result.putIfAbsent(field, entry.second) }
        require(result.isNotEmpty()) { "Plik nie zawiera danych wizytówki." }
        return result
    }
}
