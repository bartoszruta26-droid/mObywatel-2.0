// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

private val previewGate = Mutex()

internal fun multi8PreviewKey(style: ReaderStyle) = listOf(style.stockSid,style.slot, style.rate,
    style.emotion, style.piperNoise, style.piperRhythm, style.piperBlend, style.backend, style.threads)

@Composable
internal fun Multi8Live(style: ReaderStyle, studio: Boolean, allowed: Boolean, revision: Int) {
    val context = LocalContext.current
    if (!allowed || ReaderControl.status.value.isNotBlank() || !Multi8.installed(context)) return
    val voice = style.stockSid?.toString() ?: Multi8.selected(context,style.slot).voice
    var live by remember(style.slot,voice,revision) { mutableStateOf(false) }
    TextButton(onClick = { live = !live }) {
        Text(if (live) "Wyłącz odsłuch suwaków" else "Włącz odsłuch suwaków")
    }
    if (!live) return
    val phrase = "Dzień dobry, tak brzmi wybrany głos."
    val cache = remember(voice,revision,multi8PreviewKey(style)) { arrayOfNulls<FloatArray>(1) }
    var message by remember { mutableStateOf("") }
    Text(message)
    LaunchedEffect(style,studio,voice,revision) {
        delay(280)
        previewGate.withLock {
            try {
                message = "Przygotowuję odsłuch…"
                val pcm = cache[0] ?: WarmGraph<Multi8>().use {
                    Multi8.render(context,it,phrase,style).first
                }.also { cache[0] = it }
                ensureActive()
                val file = File.createTempFile("piper-slider-", ".wav", context.cacheDir)
                try {
                    withContext(Dispatchers.IO) { writeVoiceWave(pcm,file,Multi8.RATE) }
                    val adjusted = TtsProsody.apply(context,style).copy(rate=1f)
                    context.shapeVoice(file,adjusted,phrase,
                        outputRate=if (studio) style.soxrRate else Multi8.RATE,
                        forceRate=studio,outputBits=16)
                    ensureActive()
                    StudioPlayback().playFile(file) { message = "Odsłuch • zapisany głos" }
                    message = "Przesuń suwak, aby usłyszeć zmianę."
                } finally { file.delete() }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.message ?: "Błąd odsłuchu" }
            catch (_: LinkageError) { message = "Brak biblioteki audio" }
        }
    }
}
