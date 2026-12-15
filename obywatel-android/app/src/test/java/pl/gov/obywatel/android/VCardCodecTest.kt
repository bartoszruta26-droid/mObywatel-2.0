// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardCodecTest {
    @Test
    fun contactVCardUsesRfc6350VersionAndEscapesText() {
        val encoded = VCardCodec.encodeContact(mapOf(
            "FN" to "Jan Kowalski",
            "N" to "Kowalski;Jan;;;",
            "ORG" to "Fundacja; Aria, oddział"
        ))
        assertTrue(encoded.contains("VERSION:4.0"))
        assertTrue(encoded.contains("ORG:Fundacja\\; Aria\\, oddział"))
        val decoded = VCardCodec.decode(encoded)
        assertEquals("Jan Kowalski", decoded.first("FN"))
        assertEquals("Fundacja; Aria, oddział", decoded.first("ORG"))
    }

    @Test
    fun importsLegacyArchiveWithLiteralEscapedLineSeparators() {
        val source = mapOf("firstNames" to "Zażółć", "lastName" to "Gęślą")
        val legacy = VCardCodec.encodeArchive(source).replace("\r\n", "\\\\r\\\\n")
        assertEquals(source, VCardCodec.decodeForImport(legacy))
    }

    @Test
    fun reportsMonotonicProgressWhileDecodingApplicationArchive() {
        val source = buildMap {
            put("firstNames", "Jan")
            put("lastName", "Kowalski")
            repeat(1_000) { put("customField$it", "wartość $it") }
        }
        val progress = mutableListOf<Int>()
        val imported = VCardCodec.decodeForImport(VCardCodec.encodeArchive(source)) { progress += it }
        assertEquals(source, imported)
        assertTrue(progress.isNotEmpty())
        assertEquals(100, progress.last())
        assertTrue(progress.all { it in 0..100 })
        assertTrue(progress.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun reportsMonotonicProgressWhileEncodingApplicationArchive() {
        val source = buildMap {
            put("firstNames", "Jan")
            put("lastName", "Kowalski")
            repeat(1_000) { put("customField$it", "wartość $it") }
        }
        val progress = mutableListOf<Int>()
        val encoded = VCardCodec.encodeArchive(source) { progress += it }
        assertEquals(source, VCardCodec.decodeArchive(encoded))
        assertTrue(progress.isNotEmpty())
        assertEquals(100, progress.last())
        assertTrue(progress.all { it in 0..100 })
        assertTrue(progress.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun importsArchiveWithLfOnlyLineEndings() {
        val source = mapOf("firstNames" to "Jan", "lastName" to "Kowalski")
        val encoded = VCardCodec.encodeArchive(source).replace("\r\n", "\n")
        assertEquals(source, VCardCodec.decodeForImport(encoded))
    }

    @Test
    fun importsArchiveWithCrOnlyLineEndings() {
        val source = mapOf("firstNames" to "Jan", "lastName" to "Kowalski")
        val encoded = VCardCodec.encodeArchive(source).replace("\r\n", "\r")
        assertEquals(source, VCardCodec.decodeForImport(encoded))
    }

    @Test
    fun importsArchiveWithMixedPhysicalAndEscapedLineEndings() {
        val source = mapOf("firstNames" to "Jan", "lastName" to "Kowalski", "notes" to "Linia 1")
        val encoded = VCardCodec.encodeArchive(source)
            .replaceFirst("\r\n", "\n")
            .replace("X-OWD-ARCHIVE-VERSION:2\r\n", "X-OWD-ARCHIVE-VERSION:2\\r\\n")
        assertEquals(source, VCardCodec.decodeForImport(encoded))
    }

    @Test
    fun repairsPolishUtf8TextPreviouslyDecodedAsWindows1250() {
        val input = """BEGIN:VCARD
VERSION:3.0
FN:ZaÅ¼Ã³Å‚Ä‡ GÄ™Å›lÄ…
N:GÄ™Å›lÄ…;ZaÅ¼Ã³Å‚Ä‡;;;
END:VCARD
"""
        val imported = VCardCodec.decodeForImport(input)
        assertEquals("Zażółć", imported["firstNames"])
        assertEquals("Gęślą", imported["lastName"])
    }

    @Test
    fun importsStandardVCardThreePointZeroIntoProfileFields() {
        val input = """BEGIN:VCARD
VERSION:3.0
N:Kowalski;Jan;Adam;;
FN:Jan Adam Kowalski
TEL;TYPE=CELL:+48123456789
EMAIL;TYPE=HOME:jan@example.com
ORG:Fundacja Aria
TITLE:Dyrektor
URL:https://example.org
END:VCARD
"""
        val imported = VCardCodec.decodeForImport(input)
        assertEquals("Jan Adam", imported["firstNames"])
        assertEquals("Kowalski", imported["lastName"])
        assertEquals("+48123456789", imported["contactPhone"])
        assertEquals("jan@example.com", imported["contactEmail"])
        assertEquals("Fundacja Aria", imported["contactOrganization"])
        assertEquals("Dyrektor", imported["contactTitle"])
        assertEquals("https://example.org", imported["contactUrl"])
    }

    @Test
    fun reportsMonotonicProgressForOrdinaryContactVCard() {
        val contact = """BEGIN:VCARD
VERSION:3.0
FN:Jan Kowalski
N:Kowalski;Jan;;;
TEL:+48123456789
EMAIL:jan@example.com
END:VCARD
"""
        val progress = mutableListOf<Int>()
        val imported = VCardCodec.decodeForImport(contact) { progress += it }
        assertEquals("Jan", imported["firstNames"])
        assertEquals(100, progress.last())
        assertTrue(progress.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun importsInlineBase64PhotoFromLegacyVCard() {
        val photoBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x01, 0x02)
        val photoBase64 = java.util.Base64.getEncoder().encodeToString(photoBytes)
        val input = """BEGIN:VCARD
VERSION:3.0
FN:Jan Kowalski
N:Kowalski;Jan;;;
PHOTO;ENCODING=b;TYPE=JPEG:$photoBase64
END:VCARD
"""
        val imported = VCardCodec.decodeForImport(input)
        assertEquals(photoBase64, imported["photo"])
        assertArrayEquals(photoBytes, java.util.Base64.getDecoder().decode(imported.getValue("photo")))
    }

    @Test
    fun importsVCardDataUriPhotoAndIgnoresRemotePhotoUri() {
        val photoBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x01)
        val photoBase64 = java.util.Base64.getEncoder().encodeToString(photoBytes)
        val dataUri = "data:image/png;base64,$photoBase64"
        val input = """BEGIN:VCARD
VERSION:4.0
FN:Jan Kowalski
PHOTO:$dataUri
END:VCARD
"""
        assertEquals(photoBase64, VCardCodec.decodeForImport(input)["photo"])

        val remote = """BEGIN:VCARD
VERSION:4.0
FN:Jan Kowalski
PHOTO;VALUE=uri:https://example.org/photo.jpg
END:VCARD
"""
        assertTrue(VCardCodec.decodeForImport(remote)["photo"].isNullOrBlank())
    }

    @Test
    fun importsApplicationArchiveWithoutLosingCustomProfileFields() {
        val source = mapOf("firstNames" to "Jan", "lastName" to "Kowalski", "pesel" to "123")
        assertEquals(source, VCardCodec.decodeForImport(VCardCodec.encodeArchive(source)))
    }

    @Test
    fun archiveRoundTripsAlternativeSpouseChildrenAndFamilyPhotosWithCredentialSettings() {
        fun photo(seed: Int): String = java.util.Base64.getEncoder().encodeToString(
            byteArrayOf(0xFF.toByte(), 0xD8.toByte(), seed.toByte(), 0x01, 0x02)
        )
        val fields = linkedMapOf(
            "firstNames" to "Jan",
            "lastName" to "Kowalski",
            "photo" to photo(1),
            "photoAlternative1" to photo(2),
            "photoAlternative2" to photo(3),
            "wifePhoto" to photo(4),
            "child1Photo" to photo(5),
            "child2Photo" to photo(6),
            "familyMember1Photo" to photo(7),
            "familyMember2Photo" to photo(8),
            "passportNumber" to "PA1234567",
            "trainingCourseName" to "Kurs kwalifikacyjny",
            "cs_identity_orientation" to "s:POZIOMA",
            "cs_identity_visible_fields" to """a:["firstNames","lastName","idNumber"]""",
            "dp_identity" to "dashboard"
        )
        assertEquals(fields, VCardCodec.decodeForImport(VCardCodec.encodeArchive(fields)))
    }

    @Test
    fun owdRecordRoundTripsThroughVCardExtensions() {
        val record = ShareableRecord(
            schema = OwdSchemaRegistry.DISABILITY_STATUS,
            fields = mapOf("status" to "aktywny", "degree" to "umiarkowany"),
            provenance = DataProvenance.LOCAL_USER
        )
        val encoded = VCardCodec.encodeOwdRecord(record)
        assertTrue(encoded.contains("X-OWD-SCHEMA:"))
        assertTrue(encoded.contains("X-OWD-FIELD;X-OWD-NAME=degree:"))
        assertEquals(record, VCardCodec.decodeOwdRecord(encoded))
    }

    @Test
    fun decoderUnfoldsUtf8FoldedLines() {
        val longName = "Ł".repeat(100)
        val encoded = VCardCodec.encodeContact(mapOf("FN" to longName))
        assertTrue(encoded.contains("\r\n "))
        assertEquals(longName, VCardCodec.decode(encoded).first("FN"))
    }


    @Test
    fun archiveUsesRealCrLfAndRoundTripsEveryField() {
        val fields = mapOf(
            "firstNames" to "Jan",
            "lastName" to "Kowalski",
            "idNumber" to "ABC123",
            "passportNumber" to "P,123;45",
            "notes" to "Linia 1\nLinia 2"
        )
        val encoded = VCardCodec.encodeArchive(fields)
        assertTrue(encoded.startsWith("BEGIN:VCARD\r\nVERSION:4.0\r\n"))
        assertTrue(encoded.endsWith("END:VCARD\r\n"))
        assertTrue(!encoded.contains("\\r\\n"))
        assertEquals(fields, VCardCodec.decodeArchive(encoded))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsVCardVersionsOtherThanFour() {
        VCardCodec.decode("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Jan\r\nEND:VCARD\r\n")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOwdFieldsThatDoNotMatchTheRegisteredSchema() {
        val record = ShareableRecord(
            schema = OwdSchemaRegistry.DISABILITY_STATUS,
            fields = mapOf("status" to "aktywny", "unknownField" to "x"),
            provenance = DataProvenance.LOCAL_USER
        )
        VCardCodec.encodeOwdRecord(record)
    }

    @Test
    fun archiveRoundTripsFieldsFromAllDocumentGroupsIncludingProfilePhoto() {
        val photoBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0x00, 0x11)
        val photoBase64 = java.util.Base64.getEncoder().encodeToString(photoBytes)
        val fields = linkedMapOf(
            "firstNames" to "Jan Adam",
            "lastName" to "Kowalski",
            "birthDate" to "1980-01-02",
            "pesel" to "80010212345",
            "idNumber" to "ABC123456",
            "idIssueDate" to "2020-01-01",
            "idExpiryDate" to "2030-01-01",
            "passportNumber" to "PA1234567",
            "passportIssuer" to "Wojewoda",
            "passportLpNumber" to "LP-123",
            "disabilityNumber" to "ON-123",
            "disabilityDegree" to "umiarkowany",
            "disabilityCauseCodes" to "05-R",
            "registry_association_name" to "Fundacja Aria",
            "registry_association_krs" to "0000123456",
            "contactPhone" to "+48123456789",
            "contactEmail" to "jan@example.org",
            "photo" to photoBase64
        )
        val encoded = VCardCodec.encodeArchive(fields)
        val imported = VCardCodec.decodeForImport(encoded)
        assertEquals(fields, imported)
        assertEquals(photoBase64, imported["photo"])
        assertArrayEquals(photoBytes, java.util.Base64.getDecoder().decode(imported.getValue("photo")))
    }


    @Test
    fun vCardArchiveRoundTripsEveryNewStateServiceDocumentRecord() {
        val documentIds = listOf(
            "mayor", "village_head", "county_starosta", "citizen_record",
            "ombudsman", "children_ombudsman", "patient_ombudsman",
            "pretrial_mediator", "milicja_officer", "foreign_service_member",
            "diplomat", "consul", "ambassador", "foreign_mission_head",
            "consular_employee", "inspector",
            "org_president", "org_general_director", "org_regional_director",
            "org_county_director", "org_local_representative", "org_general_secretary",
            "org_treasurer", "org_members_rights_ombudsman", "org_patient_ombudsman",
            "org_family_ombudsman", "civil_mediator", "civil_arbitrator",
            "civil_expert", "civil_appraiser", "civil_auditor",
            "civil_internal_inspector", "civil_controller", "civil_consultant",
            "civil_social_caretaker", "civil_org_curator", "civil_rescuer",
            "org_ambassador", "org_foreign_representative", "org_proxy", "org_delegate"
        )
        val officialDocuments = documentIds.joinToString(
            prefix = "{", postfix = "}", separator = ","
        ) { id -> "\"$id\":{\"field_0\":\"Dane ${id}\"}" }
        val source = linkedMapOf(
            "firstNames" to "Jan",
            "lastName" to "Kowalski",
            "officialDocumentArchive" to officialDocuments
        )

        val exportedVCard = VCardCodec.encodeArchive(source)
        val imported = VCardCodec.decodeForImport(exportedVCard)

        assertEquals(source, imported)
        documentIds.forEach { id ->
            assertTrue(imported.getValue("officialDocumentArchive").contains("\"$id\""))
        }
    }

    @Test
    fun archiveRoundTripsChildrenVaccinationsAndOriginalDocumentAttachments() {
        val familyHealth = """{"version":1,"children":[{"id":"child-1","firstName":"Anna","lastName":"Kowalska","birthDate":"2018-04-05","pesel":"18040512345","allergies":"jaja","guardian":"Jan Kowalski","photoBase64":"YW5uYQ==","vaccines":[{"id":"dose-1","date":"2024-01-10","vaccine":"MMR","disease":"odra, świnka, różyczka","dose":"2/2","batch":"LOT-123","manufacturer":"Producent","provider":"Lekarz","facility":"Przychodnia","nextDate":"2030-01-10","notes":"reakcja miejscowa"}]}]}"""
        val originalAttachments = """{"version":1,"attachments":[{"documentId":"child_vaccination_card","name":"Książeczka szczepień.pdf","mime":"application/pdf","dataBase64":"JVBERi0xLjQ="}]}"""
        val fields = linkedMapOf(
            "familyHealthArchive" to familyHealth,
            "originalAttachmentArchive" to originalAttachments,
            "familyEntityDocumentArchive" to """{"rod_birth_extract":{"field_0":"Anna"}}""",
            "officialDocumentArchive" to """{"passport":{"number":"PA123"}}"""
        )
        assertEquals(fields, VCardCodec.decodeForImport(VCardCodec.encodeArchive(fields)))
    }


    @Test
    fun archiveRoundTripsApplicationKeysContainingSpacesAndPunctuation() {
        val fields = linkedMapOf(
            "firstNames" to "Jan",
            "service association legal person specific 0" to "Dane podmiotu",
            "service_association_legal_person_specific_0" to "Dane z klucza technicznego",
            "custom.field/name" to "Wartość"
        )
        val encoded = VCardCodec.encodeArchive(fields)
        assertTrue(encoded.contains("X-OWD-ARCHIVE-VERSION:2"))
        assertEquals(fields, VCardCodec.decodeArchive(encoded))
        assertEquals(fields, VCardCodec.decodeForImport(encoded))
    }

    @Test
    fun contactBusinessCardVCardRoundTripsExtendedFields() {
        val source = mapOf(
            "firstNames" to "Jan Adam", "lastName" to "Kowalski",
            "honorificPrefix" to "dr hab.", "honorificSuffix" to "prof.",
            "contactOrganization" to "Fundacja Aria", "contactTitle" to "Dyrektor",
            "contactPhone" to "+48111111111", "phoneMobile" to "+48222222222",
            "phoneWork" to "+48333333333", "contactEmail" to "jan@example.org",
            "roleDescription" to "Dyrektor zarządzający",
            "contactUrl" to "https://example.org", "socialLinkedin" to "https://linkedin.com/in/jan",
            "competencies" to "Rehabilitacja; edukacja", "qualifications" to "Fizjoterapeuta",
            "services" to "Konsultacje i szkolenia", "logoUrl" to "https://example.org/logo.png",
            "companyLogo" to java.util.Base64.getEncoder().encodeToString(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x01))
        )
        val encoded = ContactBusinessCardCodec.encode(source)
        val restored = ContactBusinessCardCodec.decode(encoded)
        source.forEach { (key, value) -> assertEquals(key, value, restored[key]) }
        assertTrue(encoded.contains("VERSION:4.0"))
        assertTrue(encoded.contains("KIND:individual"))
        assertTrue(encoded.contains("ROLE:Dyrektor zarządzający"))
        assertTrue(encoded.contains("TEL;VALUE=uri;TYPE=voice:tel:+48111111111"))
        assertTrue(encoded.contains("TEL;VALUE=uri;TYPE=cell,voice:tel:+48222222222"))
        assertTrue(encoded.contains("TEL;VALUE=uri;TYPE=work,voice:tel:+48333333333"))
        assertTrue(encoded.contains("X-BCARD-COMPETENCIES:"))
    }

    @Test
    fun contactBusinessCardPreservesPolishUtf8AndEscapedText() {
        val source = mapOf(
            "firstNames" to "Łukasz Żółć",
            "lastName" to "Gęślą",
            "honorificPrefix" to "dr hab.",
            "contactOrganization" to "Fundacja Wspierania Rodzin „Aria”",
            "contactTitle" to "Dyrektor ds. rehabilitacji",
            "contactAddress" to "ul. Źródlana ąęłńóśźż; lokal 2",
            "competencies" to "Rehabilitacja; terapia zajęciowa, edukacja",
            "contactNotes" to "Zażółć gęślą jaźń\nLinia druga; przecinek, średnik; ukośnik \\ i znak"
        )
        val encoded = ContactBusinessCardCodec.encode(source)
        assertTrue(encoded.toByteArray(Charsets.UTF_8).size > encoded.length)
        assertTrue(encoded.contains("Łukasz Żółć"))
        assertTrue(encoded.contains("Gęślą"))
        assertTrue(encoded.contains("VERSION:4.0"))
        val restored = ContactBusinessCardCodec.decode(encoded)
        source.forEach { (key, value) -> assertEquals("Pole $key", value, restored[key]) }
    }

    @Test
    fun contactBusinessCardFoldsLongUtf8LinesWithoutBreakingPolishCharacters() {
        val longText = "Zażółć gęślą jaźń — " .repeat(18)
        val encoded = ContactBusinessCardCodec.encode(mapOf(
            "firstNames" to "Łukasz",
            "lastName" to "Żółć",
            "contactNotes" to longText
        ))
        val physicalLines = encoded.split("\r\n")
        assertTrue(physicalLines.all { it.toByteArray(Charsets.UTF_8).size <= 75 })
        assertEquals(longText, ContactBusinessCardCodec.decode(encoded)["contactNotes"])
    }

    @Test
    fun contactBusinessCardKeepsLocalTelephoneNumbersAsExplicitTextValues() {
        val source = mapOf("firstNames" to "Jan", "lastName" to "Kowalski", "contactPhone" to "123 456 789")
        val encoded = ContactBusinessCardCodec.encode(source)
        assertTrue(encoded.contains("TEL;VALUE=text;TYPE=voice:123 456 789"))
        assertEquals("123 456 789", ContactBusinessCardCodec.decode(encoded)["contactPhone"])
    }

    @Test
    fun contactBusinessCardImportsStandardVCardTelephoneTypesAndRole() {
        val external = listOf(
            "BEGIN:VCARD",
            "VERSION:4.0",
            "KIND:org",
            "FN:Fundacja Przykład",
            "ORG:Fundacja Przykład",
            "ROLE:Dyrektor",
            "TEL;VALUE=uri;TYPE=cell,voice:tel:+48123456789",
            "TEL;VALUE=uri;TYPE=work,voice:tel:+48222333444",
            "END:VCARD"
        ).joinToString("\r\n", postfix = "\r\n")
        val imported = ContactBusinessCardCodec.decode(external)
        assertEquals("Dyrektor", imported["roleDescription"])
        assertEquals("+48123456789", imported["phoneMobile"])
        assertEquals("+48222333444", imported["phoneWork"])
    }

    @Test
    fun organizationOnlyContactUsesOrgKindWithoutEmptyStructuredPersonName() {
        val encoded = ContactBusinessCardCodec.encode(mapOf("contactOrganization" to "Fundacja Przykład"))
        assertTrue(encoded.contains("KIND:org"))
        assertTrue(!encoded.contains("\nN:"))
        assertEquals("Fundacja Przykład", ContactBusinessCardCodec.decode(encoded)["contactOrganization"])
    }


    @Test
    fun rejectsUnsupportedArchiveInsteadOfImportingContact() {
        val raw = VCardCodec.encodeArchive(mapOf("firstNames" to "Jan"))
            .replace("X-OWD-ARCHIVE-VERSION:2", "X-OWD-ARCHIVE-VERSION:999")
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            VCardCodec.decodeForImport(raw)
        }
    }

    @Test
    fun rejectsDuplicateArchiveVersionInsteadOfImportingContact() {
        val raw = VCardCodec.encodeArchive(mapOf("firstNames" to "Jan"))
            .replace("X-OWD-ARCHIVE-VERSION:2", "X-OWD-ARCHIVE-VERSION:2\r\nX-OWD-ARCHIVE-VERSION:2")
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            VCardCodec.decodeForImport(raw)
        }
    }

    @Test
    fun rejectsNonCanonicalBase64UrlArchiveFieldName() {
        val raw = VCardCodec.encodeArchive(mapOf("f" to "test"))
            .replace("X-OWD-NAME=Zg:", "X-OWD-NAME=Zh:")
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            VCardCodec.decodeForImport(raw)
        }
    }

    @Test
    fun rejectsMalformedUtf8InArchiveFieldName() {
        val raw = VCardCodec.encodeArchive(mapOf("f" to "test"))
            .replace("X-OWD-NAME=Zg:", "X-OWD-NAME=_w:")
        org.junit.Assert.assertThrows(java.nio.charset.CharacterCodingException::class.java) {
            VCardCodec.decodeForImport(raw)
        }
    }

    @Test
    fun archiveFoldingPreservesSupplementaryUnicodeAtPhysicalLineBoundaries() {
        val fields = mapOf("notes" to ("żółć 😀 ".repeat(100)))
        val encoded = VCardCodec.encodeArchive(fields)
        assertTrue(encoded.lineSequence().all { it.toByteArray(Charsets.UTF_8).size <= 75 })
        assertEquals(fields, VCardCodec.decodeArchive(encoded))
    }

    @Test
    fun archiveUnfoldingPreservesLargeFoldedField() {
        val fields = mapOf("notes" to "aą😀".repeat(150_000))
        assertEquals(fields, VCardCodec.decodeArchive(VCardCodec.encodeArchive(fields)))
    }

    private fun businessCard(body: String) =
        ContactBusinessCardCodec.decode("BEGIN:VCARD\nVERSION:4.0\n$body\nEND:VCARD")

    @Test
    fun businessCardPreservesUnicodeAcrossFolds() {
        val fields = mapOf("firstNames" to "a".repeat(71) + "😀".repeat(100))
        val encoded = ContactBusinessCardCodec.encode(fields)
        assertTrue(encoded.lineSequence().all { it.toByteArray().size <= 75 })
        assertEquals(fields, ContactBusinessCardCodec.decode(encoded))
    }

    @Test
    fun businessCardUnfoldsTabContinuations() {
        assertEquals("abc".repeat(10000), businessCard("FN:abc" + "\n\tabc".repeat(9999))["firstNames"])
    }

    @Test
    fun businessCardNormalizesLineBreaks() {
        val fields = mapOf("firstNames" to "Jan", "contactNotes" to "a\rb\r\nc")
        assertEquals("a\nb\nc", ContactBusinessCardCodec.decode(ContactBusinessCardCodec.encode(fields))["contactNotes"])
    }

    @Test(expected = IllegalArgumentException::class)
    fun businessCardRejectsMultilinePhone() {
        ContactBusinessCardCodec.encode(mapOf("firstNames" to "Jan", "contactPhone" to "tel:123\nTEL:456"))
    }

    @Test
    fun businessCardEscapesNameComponents() {
        val fields = mapOf("firstNames" to "Jan", "lastName" to "A;B")
        assertEquals(fields, ContactBusinessCardCodec.decode(ContactBusinessCardCodec.encode(fields)))
    }

    @Test
    fun businessCardImportsStandardTitles() {
        val fields = businessCard("N:Lis;Jan;;dr;Jr.")
        assertEquals("dr", fields["honorificPrefix"])
        assertEquals("Jr.", fields["honorificSuffix"])
        assertTrue(ContactBusinessCardCodec.encode(fields).contains("N:Lis;Jan;;dr;Jr."))
    }

    @Test
    fun businessCardReadsGroupedAndLegacyPhones() {
        val fields = businessCard("item1.TEL;LABEL=\"A:B\";TYPE=voice;TYPE=cell:tel:+48123\nTEL;WORK:456")
        assertEquals("+48123", fields["phoneMobile"])
        assertEquals("456", fields["phoneWork"])
    }

    @Test
    fun businessCardReadsOrganizationUnits() {
        val fields = businessCard("ORG:A\\;B;Oddział;Zespół")
        assertEquals("A;B", fields["contactOrganization"])
        assertEquals("Oddział; Zespół", fields["department"])
    }

    @Test
    fun businessCardUsesFormattedNameWhenStructuredNameIsMissing() {
        assertEquals("Jan Lis", businessCard("FN:Jan Lis")["firstNames"])
        assertEquals("ABC", businessCard("KIND:org\nFN:ABC")["contactOrganization"])
    }

    @Test
    fun businessCardRequiresOneRecordAndOneVersion() {
        listOf("FN:A\nEND:VCARD\nBEGIN:VCARD\nFN:B", "VERSION:3.0\nFN:A").forEach {
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { businessCard(it) }
        }
    }

    @Test
    fun rejectsOversizedInlinePhotoBeforeDecodingInvalidBase64() {
        val maximumPhotoBytes = 5 * 1024 * 1024
        val oversized = "A".repeat(((maximumPhotoBytes + 2) / 3) * 4 + 8) + "!"
        val card = "BEGIN:VCARD\nVERSION:4.0\nFN:Jan\nPHOTO;ENCODING=B:${oversized}\nEND:VCARD\n"
        val error = org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            VCardCodec.decodeForImport(card)
        }
        assertTrue(error.message.orEmpty().contains("5 MB"))
    }

    @Test
    fun businessCardChoosesLowestValidEmailRankAndKeepsFirstTie() {
        val fields = businessCard("EMAIL;PREF=0:a\nEMAIL;PREF=5:b\nEMAIL;PREF=2:c\nEMAIL;PREF=2:d")
        assertEquals("c", fields["contactEmail"])
    }

    @Test
    fun businessCardRecognizesLegacyPreferredWebsite() {
        val fields = businessCard("URL:https://a.example\nURL;TYPE=PREF:https://b.example")
        assertEquals("https://b.example", fields["contactUrl"])
    }

    @Test
    fun businessCardSelectsPreferredPhoneWithinEachCategory() {
        val fields = businessCard("TEL;CELL:1\nTEL;WORK:2\nTEL;TYPE=\"CELL\",\"VOICE\";PREF=3:tel:3\nTEL;WORK;PREF:4")
        assertEquals("3", fields["phoneMobile"])
        assertEquals("4", fields["phoneWork"])
    }

    @Test
    fun businessCardRetainsPreferredPostalAddressComponents() {
        val fields = businessCard("ADR:;;Old;;;;\nADR;PREF=1:Box;Suite;Nowa\\; 1;Łódź;;90-001;PL")
        assertEquals("Box, Suite, Nowa; 1, Łódź, 90-001, PL", fields["contactAddress"])
    }

    @Test
    fun businessCardIncludesAdditionalGivenNames() {
        assertEquals("Jan Adam", businessCard("N:Lis;Jan;Adam;;")["firstNames"])
    }

    @Test
    fun businessCardExportsStandardDepartment() {
        val fields = mapOf("contactOrganization" to "ABC", "department" to "A;B")
        val encoded = ContactBusinessCardCodec.encode(fields)
        assertTrue(encoded.contains("ORG:ABC;A\\;B\r\n"))
        assertEquals(fields, ContactBusinessCardCodec.decode(encoded))
    }

    @Test
    fun businessCardSupportsStandardNotesAndExplicitOverrides() {
        assertEquals("A\nB", businessCard("NOTE:A\\nB")["contactNotes"])
        assertEquals("B", businessCard("NOTE:A\nX-BCARD-NOTES:B")["contactNotes"])
        val encoded = ContactBusinessCardCodec.encode(mapOf("firstNames" to "Jan", "contactNotes" to "A\nB"))
        assertTrue(encoded.contains("\r\nNOTE:A\\nB\r\n"))
    }

    @Test
    fun businessCardUsesSuffixInFormattedName() {
        val fields = mapOf("firstNames" to "Jan", "lastName" to "Lis", "honorificSuffix" to "Jr.")
        assertTrue(ContactBusinessCardCodec.encode(fields).contains("FN:Jan Lis Jr.\r\n"))
    }

    @Test
    fun businessCardUsesOrganizationNameDespiteStalePrefix() {
        val fields = mapOf("contactOrganization" to "ABC", "honorificPrefix" to "dr")
        assertTrue(ContactBusinessCardCodec.encode(fields).contains("FN:ABC\r\n"))
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            ContactBusinessCardCodec.encode(mapOf("honorificPrefix" to "dr"))
        }
    }

    @Test
    fun businessCardIgnoresEmptyOverridesAndEmptyPhoneUris() {
        val fields = businessCard("TEL;CELL:tel:\nTEL;CELL:123\nX-BCARD-PHONE-MOBILE: \nTITLE:\nTITLE:Dyrektor")
        assertEquals("123", fields["phoneMobile"])
        assertEquals("Dyrektor", fields["contactTitle"])
    }

    @Test
    fun businessCardImportsLegacyPhoto() {
        assertEquals("AQI=", businessCard("item1.PHOTO;ENCODING=\"b\":AQI")["photo"])
    }

    @Test
    fun businessCardImportsLegacyLogo() {
        assertEquals("AQI=", businessCard("LOGO;VALUE=BINARY:A Q I=")["companyLogo"])
    }

    @Test
    fun businessCardIgnoresRemoteImagesWithoutMaskingInlineData() {
        val fields = businessCard("PHOTO;PREF=1:https://example.org/a\nPHOTO:data:image/png;base64,AQ==")
        assertEquals("AQ==", fields["photo"])
    }

    @Test
    fun businessCardRanksImagesIndependently() {
        val fields = businessCard("PHOTO;ENCODING=B:AQ==\nPHOTO;PREF=2;ENCODING=B:Ag==\nLOGO;ENCODING=B:Aw==")
        assertEquals("Ag==", fields["photo"])
        assertEquals("Aw==", fields["companyLogo"])
    }

    @Test
    fun businessCardRejectsEmptyOrInvalidImagePayloads() {
        listOf("", "??").forEach {
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
                businessCard("FN:Jan\nPHOTO:data:image/jpeg;base64,$it")
            }
        }
    }

    @Test
    fun businessCardRejectsOversizedPhotoBeforeBase64Decode() {
        val data = "A".repeat(((5 * 1024 * 1024 + 2) / 3) * 4) + "!"
        val error = org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            businessCard("PHOTO;ENCODING=BASE64:$data")
        }
        assertTrue(error.message.orEmpty().contains("5 MiB"))
    }

    @Test
    fun businessCardChecksDecodedLogoSizeAtPaddingBoundary() {
        val data = "A".repeat(((2 * 1024 * 1024 + 2) / 3) * 4)
        val error = org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            businessCard("LOGO;ENCODING=B:$data")
        }
        assertTrue(error.message.orEmpty().contains("2 MiB"))
    }

    @Test
    fun businessCardCanonicalizesPhotoOnExport() {
        val raw = ContactBusinessCardCodec.encode(mapOf("firstNames" to "Jan", "photo" to "A Q I"))
        assertTrue(raw.contains("PHOTO:data:image/jpeg;base64,AQI="))
    }

    @Test
    fun businessCardRecognizesGifHeaders() {
        listOf("GIF87a", "GIF89a").forEach {
            val data = java.util.Base64.getEncoder().encodeToString(it.toByteArray())
            val raw = ContactBusinessCardCodec.encode(mapOf("firstNames" to "Jan", "photo" to data))
            assertTrue(raw.contains("PHOTO:data:image/gif;base64,"))
        }
    }

    @Test
    fun businessCardRecognizesWebpLogo() {
        val data = java.util.Base64.getEncoder().encodeToString("RIFF1234WEBP".toByteArray())
        val raw = ContactBusinessCardCodec.encode(mapOf("firstNames" to "Jan", "companyLogo" to data))
        assertTrue(raw.contains("LOGO:data:image/webp;base64,"))
    }
}
