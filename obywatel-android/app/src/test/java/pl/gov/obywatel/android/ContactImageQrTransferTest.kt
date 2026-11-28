// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.Base64

class ContactImageQrTransferTest {
    private fun frame(id: String, index: Int, total: Int, chunk: String) =
        "BCARDIMG1|$id|$index|$total|$chunk"

    @Test
    fun assemblesLogoAndPhotoFromFramesScannedOutOfOrder() {
        val logo = byteArrayOf(1, 2, 3, 4)
        val photo = byteArrayOf(5, 6, 7, 8, 9)
        val payload = "BCARDIMG1\nlogo=${Base64.getEncoder().encodeToString(logo)}\nphoto=${Base64.getEncoder().encodeToString(photo)}"
        val splitAt = payload.length / 2
        val frames = listOf(
            frame("a1b2c3d4", 1, 2, payload.substring(0, splitAt)),
            frame("a1b2c3d4", 2, 2, payload.substring(splitAt))
        )
        val restored = ContactImageQrTransfer.assemble(frames.reversed())
        assertArrayEquals(logo, restored.getValue("logo"))
        assertArrayEquals(photo, restored.getValue("photo"))
    }

    @Test
    fun rejectsIncompleteTransfer() {
        val payload = "BCARDIMG1\nlogo=${Base64.getEncoder().encodeToString(byteArrayOf(1))}"
        assertThrows(IllegalArgumentException::class.java) {
            ContactImageQrTransfer.assemble(listOf(frame("a1b2c3d4", 1, 2, payload)))
        }
    }

    @Test
    fun rejectsFramesFromDifferentTransfers() {
        assertThrows(IllegalArgumentException::class.java) {
            ContactImageQrTransfer.assemble(listOf(
                frame("a1b2c3d4", 1, 2, "BCARDIMG1"),
                frame("e5f6g7h8", 2, 2, "logo=AA==")
            ))
        }
    }

    @Test
    fun rejectsDuplicateFrameInsteadOfSilentlyCompletingTransfer() {
        val payload = "BCARDIMG1\nlogo=${Base64.getEncoder().encodeToString(byteArrayOf(1))}"
        val half = payload.length / 2
        val first = frame("a1b2c3d4", 1, 2, payload.substring(0, half))
        assertThrows(IllegalArgumentException::class.java) {
            ContactImageQrTransfer.assemble(listOf(first, first))
        }
    }
}
