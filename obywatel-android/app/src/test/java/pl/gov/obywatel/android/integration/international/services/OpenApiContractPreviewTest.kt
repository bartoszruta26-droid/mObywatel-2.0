// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.junit.Assert.*
import org.junit.Test

class OpenApiContractPreviewTest {
    private val raw = """{"openapi":"3.0.3","info":{"title":"Synthetic directory","version":"1"},"paths":{"/sample":{"get":{},"post":{}},"/other":{"head":{}}}}"""
    @Test fun counts() { val r = requireNotNull(OpenApiContractPreview.inspect(raw).summary); assertEquals(2, r.pathCount); assertEquals(3, r.operationCount) }
    @Test fun version31() { assertEquals(OpenApiPreviewStatus.AVAILABLE, OpenApiContractPreview.inspect(raw.replace("3.0.3","3.1.0")).status) }
    @Test fun version2Rejected() { assertEquals(OpenApiPreviewStatus.UNSUPPORTED_VERSION, OpenApiContractPreview.inspect(raw.replace("3.0.3","2.0")).status) }
    @Test fun invalidJson() { assertEquals(OpenApiPreviewStatus.INVALID_STRUCTURE, OpenApiContractPreview.inspect("{").status) }
    @Test fun missingInfo() { assertEquals(OpenApiPreviewStatus.INVALID_STRUCTURE, OpenApiContractPreview.inspect("""{"openapi":"3.0.3","paths":{}}""").status) }
    @Test fun noPathUrlReturned() { assertFalse(requireNotNull(OpenApiContractPreview.inspect(raw).summary).toString().contains("/sample")) }
    @Test fun noServerReturned() { val s = raw.replace("\"paths\"", "\"servers\":[{\"url\":\"https://example.invalid\"}],\"paths\""); assertFalse(requireNotNull(OpenApiContractPreview.inspect(s).summary).toString().contains("example.invalid")) }
    @Test fun invalidOperation() { assertEquals(OpenApiPreviewStatus.INVALID_STRUCTURE, OpenApiContractPreview.inspect(raw.replace("\"get\":{}", "\"get\":7")).status) }
    @Test fun extensionsSkipped() { val r = OpenApiContractPreview.inspect("""{"openapi":"3.0.3","info":{"title":"Example","version":"1"},"paths":{"x-note":"example"}}"""); assertEquals(0, r.summary?.pathCount) }
    @Test fun tooLarge() { assertEquals(OpenApiPreviewStatus.TOO_LARGE, OpenApiContractPreview.inspect(" ".repeat(250001)).status) }
}
