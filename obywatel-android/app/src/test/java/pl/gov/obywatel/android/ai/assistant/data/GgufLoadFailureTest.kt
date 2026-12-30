// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.*
import org.junit.Test

class GgufLoadFailureTest {
    @Test fun onlyRecoverableLoadFailuresRetry() {
        for (stage in listOf("WEIGHTS","CONTEXT","VULKAN"))
            assertTrue(retryGgufLoad(ggufLoadCode("GGUF_$stage")))
        for (cause in listOf(null,"unknown","GGUF_WINDOW","GGUF_ARCH"))
            assertFalse(retryGgufLoad(ggufLoadCode(cause)))
        assertFalse(retryGgufLoad(2))
        assertFalse(retryGgufLoad(3))
        assertNotEquals(ggufLoadCode("GGUF_WEIGHTS"),ggufLoadCode("GGUF_CONTEXT"))
    }
}
