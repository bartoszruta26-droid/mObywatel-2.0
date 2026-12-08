// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.*
import org.junit.Test

class BrandedQrGenerationTest {
    @Test fun selectedLibraryGraphicUsesRequestedSizeAndDecodes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val graphic = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val payload = "https://example.org/qr"
        val small = generateBrandedQr(context, payload, QR_BRAND_STATE, null, graphic, 5)
        val large = generateBrandedQr(context, payload, QR_BRAND_STATE, null, graphic, 9)
        try {
            fun pixels(image: Bitmap): IntArray = IntArray(image.width * image.height).also {
                image.getPixels(it, 0, image.width, 0, 0, image.width, image.height)
            }
            fun decode(image: Bitmap): String = QRCodeReader().decode(BinaryBitmap(
                HybridBinarizer(RGBLuminanceSource(image.width, image.height, pixels(image))))).text
            assertEquals(payload, decode(small))
            assertEquals(payload, decode(large))
            assertEquals(Color.RED, small.getPixel(small.width / 2, small.height / 2))
            assertTrue(pixels(large).count { it == Color.RED } > pixels(small).count { it == Color.RED })
        } finally {
            small.recycle(); large.recycle(); graphic.recycle()
        }
    }

    @Test fun sizeIsBoundedAndOriginalDefaultPreserved() {
        assertEquals(5, qrLogoPercent(0))
        assertEquals(9, QR_LOGO_DEFAULT_PERCENT)
        assertEquals(20, qrLogoPercent(100))
    }
}
