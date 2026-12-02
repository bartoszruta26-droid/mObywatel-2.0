// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.test.filters.SdkSuppress
import org.junit.Test

class CredentialOpticalShaderTest {
    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun productionOpticalShaderCompilesAndAcceptsAllUniforms() {
        val shader = RuntimeShader(CREDENTIAL_OPTICAL_AGSL)
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            shader.setInputShader("source", BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
            shader.setFloatUniform("resolution", 8f, 8f)
            shader.setFloatUniform("mapStep", 1f, 1f)
            shader.setFloatUniform("lightDir", 0f, 0.5f, 0.8660254f)
            shader.setFloatUniform("tilt", 0f, 0f)
            shader.setFloatUniform("time", 0f)
            shader.setFloatUniform("strength", 1f)
            shader.setFloatUniform("profile", 1f)
            shader.setFloatUniform("bitDepth", 8f)
            shader.setFloatUniform("borderWidth", 2f)
            shader.setFloatUniform("borderHeight", 0.65f)
            shader.setFloatUniform("borderRadius", 0f)
        } finally {
            bitmap.recycle()
        }
    }
}
