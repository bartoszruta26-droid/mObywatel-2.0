// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@SdkSuppress(minSdkVersion = 33)
@RequiresApi(33)
class CredentialOpticalRenderingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun ShaderSample(tag: String, halfTransparent: Boolean, lightZ: Float, strength: Float = 0f, textureSize: Int = 8) {
        val bitmap = remember(halfTransparent, textureSize) {
            Bitmap.createBitmap(textureSize, textureSize, Bitmap.Config.ARGB_8888).apply {
                for (y in 0 until height) for (x in 0 until width) {
                    setPixel(x, y, if (halfTransparent && x >= textureSize / 2) android.graphics.Color.TRANSPARENT else android.graphics.Color.WHITE)
                }
            }
        }
        val shader = remember { RuntimeShader(CREDENTIAL_OPTICAL_AGSL) }
        val source = remember(bitmap) { BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        val paint = remember(shader) { Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader } }
        Canvas(Modifier.size(64.dp).testTag(tag)) {
            drawRect(Color.Black)
            source.setLocalMatrix(Matrix().apply { setScale(size.width / bitmap.width, size.height / bitmap.height) })
            shader.setInputShader("source", source)
            shader.setFloatUniform("resolution", size.width, size.height)
            shader.setFloatUniform("mapStep", CredentialReliefMap.sampleStep(size.width, 8), CredentialReliefMap.sampleStep(size.height, 8))
            shader.setFloatUniform("lightDir", 0f, 0f, lightZ)
            shader.setFloatUniform("tilt", 0f, 0f)
            shader.setFloatUniform("time", 0f)
            shader.setFloatUniform("strength", strength)
            shader.setFloatUniform("profile", 1f)
            shader.setFloatUniform("bitDepth", 8f)
            shader.setFloatUniform("borderWidth", 0f)
            shader.setFloatUniform("borderHeight", 0f)
            shader.setFloatUniform("borderRadius", 0f)
            drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }

    private fun brightness(color: Color): Float = color.red + color.green + color.blue

    @Test
    fun transparentFragmentsRemainUnpaintedWhileOpaqueFragmentsReflectLight() {
        composeRule.setContent { ShaderSample("optical-sample", true, 1f) }
        val pixels = composeRule.onNodeWithTag("optical-sample").captureToImage().toPixelMap()
        val left = brightness(pixels[pixels.width / 4, pixels.height / 2])
        val right = brightness(pixels[pixels.width * 3 / 4, pixels.height / 2])
        assertTrue("Opaque half must reflect light: $left", left > 0.05f)
        assertTrue("Transparent half must retain black background: $right", right < 0.02f)
    }

    @Test
    fun frontLightingProducesMoreReflectionThanBackLighting() {
        composeRule.setContent {
            Row {
                ShaderSample("front-light", false, 1f)
                ShaderSample("back-light", false, -1f)
            }
        }
        val front = composeRule.onNodeWithTag("front-light").captureToImage().toPixelMap()
        val back = composeRule.onNodeWithTag("back-light").captureToImage().toPixelMap()
        assertTrue(
            brightness(front[front.width / 2, front.height / 2]) >
                brightness(back[back.width / 2, back.height / 2]) + 0.05f
        )
    }

    @Test
    fun nonzeroReliefStrengthRendersAVisibleOpaqueRegion() {
        composeRule.setContent { ShaderSample("raised-sample", true, 1f, 1f) }
        val pixels = composeRule.onNodeWithTag("raised-sample").captureToImage().toPixelMap()
        assertTrue(brightness(pixels[pixels.width / 8, pixels.height / 2]) > 0.05f)
        assertTrue(brightness(pixels[pixels.width * 7 / 8, pixels.height / 2]) < 0.02f)
    }

    @Test
    fun sameNormalizedGraphicHasComparableReliefAcrossTextureResolutions() {
        composeRule.setContent {
            Row {
                ShaderSample("small-texture", true, 1f, 1f, textureSize = 8)
                ShaderSample("large-texture", true, 1f, 1f, textureSize = 64)
            }
        }
        val small = composeRule.onNodeWithTag("small-texture").captureToImage().toPixelMap()
        val large = composeRule.onNodeWithTag("large-texture").captureToImage().toPixelMap()
        // Sample away from the single-pixel texture interpolation transition.
        for (fraction in listOf(0.125f, 0.25f, 0.375f, 0.75f)) {
            val a = brightness(small[(small.width * fraction).toInt(), small.height / 2])
            val b = brightness(large[(large.width * fraction).toInt(), large.height / 2])
            assertTrue("Unexpected source-resolution dependence at $fraction: $a vs $b",
                kotlin.math.abs(a - b) < 0.12f)
        }
    }
}
