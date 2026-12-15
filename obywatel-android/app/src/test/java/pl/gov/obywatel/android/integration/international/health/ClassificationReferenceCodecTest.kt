// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.health

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ClassificationReferenceCodecTest {
    private val reference = HealthClassificationReference(HealthReferenceSystem.ICF, "synthetic-1", "TEST", "Przykładowa etykieta", "pl")
    @Test fun roundTrip() { assertEquals(reference, ClassificationReferenceCodec.decode(ClassificationReferenceCodec.encode(reference))) }
    @Test fun unknownVersion() { assertNull(ClassificationReferenceCodec.decode(JSONObject(ClassificationReferenceCodec.encode(reference)).put("schemaVersion", 2).toString())) }
    @Test fun rejectsWrongType() { assertNull(ClassificationReferenceCodec.decode(JSONObject(ClassificationReferenceCodec.encode(reference)).put("code", 7).toString())) }
    @Test fun rejectsMissingLabel() { val json = JSONObject(ClassificationReferenceCodec.encode(reference)); json.remove("originalLabel"); assertNull(ClassificationReferenceCodec.decode(json.toString())) }
    @Test fun rejectsUnsupportedSystem() { assertNull(ClassificationReferenceCodec.decode(JSONObject(ClassificationReferenceCodec.encode(reference)).put("system", "GDHCN").toString())) }
    @Test fun rejectsHugeInput() { assertNull(ClassificationReferenceCodec.decode(" ".repeat(4097))) }
    @Test fun rejectsMalformed() { assertNull(ClassificationReferenceCodec.decode("{")) }
}
