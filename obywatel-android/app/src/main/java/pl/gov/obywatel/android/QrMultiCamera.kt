// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun MultiFileScanner(onCode: (String) -> Unit, onError: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val callback by rememberUpdatedState(onCode)
    val errorCallback by rememberUpdatedState(onError)
    val view = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    DisposableEffect(view, owner) {
        val active = AtomicBoolean(true)
        val analyzer = Executors.newSingleThreadExecutor()
        val workers = Executors.newFixedThreadPool(4)
        val main = ContextCompat.getMainExecutor(context)
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build()
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(1920, 1080),
                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(selector)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .build()
        var frameNo = 0
        val posted = AtomicBoolean(false)
        analysis.setAnalyzer(analyzer) { image ->
            try {
                if (active.get() && !posted.get()) {
                    val plane = image.planes[0]
                    val data = QrMultiDecoder.luminance(plane.buffer, image.width, image.height,
                        plane.rowStride, plane.pixelStride)
                    val codes = QrMultiDecoder.decode(data, image.width, image.height, workers, frameNo++ % 4 == 0)
                    if (codes.isNotEmpty() && active.get() && posted.compareAndSet(false, true)) {
                        main.execute {
                            try { if (active.get()) codes.forEach { if (active.get()) callback(it) } }
                            finally { posted.set(false) }
                        }
                    }
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (_: Exception) {
                if (active.compareAndSet(true, false)) main.execute {
                    errorCallback("Błąd dekodera wielokanałowego. Wybierz skaner pojedynczy.")
                }
            } finally { image.close() }
        }
        providerFuture.addListener({
            if (active.get()) {
                try {
                    provider = providerFuture.get()
                    preview.surfaceProvider = view.surfaceProvider
                    requireNotNull(provider).bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) {
                    if (active.compareAndSet(true, false)) errorCallback("Nie można uruchomić kamery wielokanałowej. Wybierz skaner pojedynczy.")
                }
            }
        }, main)
        onDispose {
            active.set(false)
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis)
            analyzer.shutdownNow()
            workers.shutdownNow()
        }
    }
    AndroidView(factory = { view }, modifier = Modifier.fillMaxWidth().height(360.dp))
}
