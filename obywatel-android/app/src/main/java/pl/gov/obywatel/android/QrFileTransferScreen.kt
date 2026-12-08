// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import android.view.WindowManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.ResultPoint
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun fileQrBitmap(payload: String, profile: QrFileProtocol.Profile): Bitmap {
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 1, 1,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.valueOf(profile.correction), EncodeHintType.MARGIN to 4))
    val pixels = IntArray(matrix.width * matrix.height) { i ->
        if (matrix[i % matrix.width, i / matrix.width]) Color.BLACK else Color.WHITE
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

/** Integer-scale rendering avoids blurred QR modules on different screen resolutions. */
@Composable
private fun PixelAlignedQr(bitmap: Bitmap, description: String, modifier: Modifier) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Canvas(modifier.semantics { contentDescription = description }) {
        drawRect(androidx.compose.ui.graphics.Color.White)
        val scale = minOf(size.width.toInt() / image.width, size.height.toInt() / image.height)
        if (scale >= 1) {
            val width = image.width * scale
            val height = image.height * scale
            drawImage(image, dstOffset = IntOffset((size.width.toInt() - width) / 2, (size.height.toInt() - height) / 2),
                dstSize = IntSize(width, height), filterQuality = FilterQuality.None)
        }
    }
}

@Composable
internal fun QrFileTransferScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var frames by remember { mutableStateOf<QrFileProtocol.Transmission?>(null, referentialEqualityPolicy()) }
    var profile by remember { mutableStateOf(QrFileProtocol.Profile.BALANCED) }
    var interval by remember { mutableIntStateOf(100) }
    var prepared by remember { mutableStateOf<List<Bitmap>>(emptyList(), referentialEqualityPolicy()) }
    var preparing by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf<Triple<String, String, ByteArray>?>(null) }
    var repaired by remember { mutableIntStateOf(0) }
    var repeated by remember { mutableIntStateOf(0) }
    var rejected by remember { mutableIntStateOf(0) }
    var index by remember { mutableIntStateOf(0) }
    var repairSelection by remember { mutableStateOf<List<Int>?>(null) }
    var requestBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var running by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var receiving by remember { mutableStateOf(false) }
    var received by remember { mutableStateOf<QrFileProtocol.Received?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    val receiver = remember { QrFileProtocol.Receiver() }
    val repairScanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val transmission = frames
        val raw = result.contents
        if (transmission != null && raw != null) {
            runCatching { QrFileProtocol.repairIndices(transmission.meta, raw) }
                .onSuccess { repairSelection = it; index = 0; status = "Przygotowano tylko brakujące bloki." }
                .onFailure { status = "Nieprawidłowe żądanie naprawy lub inna sesja." }
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        receiving = allowed
        if (!allowed) status = "Brak zgody na dostęp do aparatu."
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val snapshot = received
        if (uri != null && snapshot != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("Brak strumienia zapisu.")
                        output.use { it.write(snapshot.bytes) }
                    }
                    status = "Zapisano plik. Nie został automatycznie otwarty."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { status = "Nie udało się zapisać pliku." }
                finally { busy = false }
            }
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            frames = null; source = null; bitmap = null; running = false; busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val resolver = context.contentResolver
                        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "plik"
                        val mime = resolver.getType(uri) ?: "application/octet-stream"
                        val limit = QrFileProtocol.fileLimit(name)
                        val bytes = resolver.openInputStream(uri)?.use { input ->
                            val buffer = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(4096)
                            while (true) {
                                val n = input.read(chunk)
                                if (n < 0) break
                                require(buffer.size() + n <= limit) { "Przekroczono limit pliku." }
                                buffer.write(chunk, 0, n)
                            }
                            buffer.toByteArray()
                        } ?: error("Brak dostępu do pliku.")
                        Triple(name, mime, bytes)
                    }
                    source = result
                    status = "Wczytano ${result.third.size} bajtów. Wybierz profil."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { status = "Nie można wczytać pliku: ${e.message ?: "błąd odczytu"}" }
                finally { busy = false }
            }
        }
    }
    LaunchedEffect(source, profile) {
        frames = null; repairSelection = null; index = 0; running = false
        val file = source
        if (file != null) {
            busy = true
            try {
                frames = withContext(Dispatchers.Default) { QrFileProtocol.encode(file.first, file.second, file.third, profile, compress = true) }
                status = "Dane gotowe. Przygotowywanie obrazów QR…"
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { status = "Nie można przygotować pliku: ${e.message ?: "błąd danych"}" }
            finally { busy = false }
        }
    }
    // The wire-size limit bounds this cache to at most 104 small module bitmaps.
    // Generate once outside the timed display loop; reuse for selective retransmission.
    LaunchedEffect(frames?.meta?.id) {
        prepared = emptyList()
        val transmission = frames
        if (transmission != null) {
            preparing = true
            try {
                prepared = withContext(Dispatchers.Default) {
                    transmission.indices.map { frameIndex ->
                        ensureActive()
                        fileQrBitmap(transmission[frameIndex], transmission.meta.profile)
                    }
                }
                status = "Wszystkie obrazy QR gotowe."
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { status = "Nie można przygotować obrazów QR." }
            finally { preparing = false }
        } else preparing = false
    }
    LaunchedEffect(frames?.meta?.id, running, interval, repairSelection, prepared) {
        val transmission = frames
        val images = prepared
        if (running && transmission != null && images.size == transmission.size) {
            val selection = repairSelection
            val total = selection?.size ?: transmission.size
            var start = withFrameNanos { it }
            while (true) {
                bitmap = images[selection?.get(index) ?: index]
                if (total == 1) break
                // One display-clock boundary per transition. Never skip frames to catch up.
                val duration = interval.toLong() * 1_000_000L
                do {
                    val now = withFrameNanos { it }
                    // Sub-millisecond tolerance avoids an extra refresh due to clock rounding.
                    if (now - start >= duration - 500_000L) {
                        start = now
                        break
                    }
                } while (true)
                index = (index + 1) % total
            }
        } else bitmap = null
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Transfer plików przez QR", style = MaterialTheme.typography.headlineSmall)
        Text("Bez internetu. TXT, MD, DOC, DOCX, CSV, XML do 128 KiB, SVG do 32 KiB. Po kompresji maksymalnie 64 KiB. Inne formaty nie są obsługiwane.")
        Text("Kody nie są szyfrowane: każdy, kto je zeskanuje, może odtworzyć plik. Używaj tylko dla niesensytywnych danych. SHA-256 sprawdza kompletność, nie tożsamość nadawcy.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(enabled = !busy && !preparing && !receiving, onClick = { pick.launch(QrFileProtocol.pickerTypes) }) { Text("Wybierz plik do wysłania") }
        if (source != null) {
            Text("Profil transferu")
            QrFileProtocol.Profile.entries.forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = profile == option, enabled = !busy && !preparing && !running && !receiving, onClick = { profile = option })
                    Text(when (option) {
                        QrFileProtocol.Profile.ROBUST -> "Odporny Q — 750 B"
                        QrFileProtocol.Profile.BALANCED -> "Zrównoważony M — 1350 B"
                        QrFileProtocol.Profile.DENSE -> "Gęsty L — 1800 B"
                    })
                }
            }
        }
        frames?.let { transmission ->
            Text("${transmission.meta.count} ramek danych, ${transmission.size - transmission.meta.count} naprawczych")
            Text("Rozmiar danych: ${transmission.meta.size} B → ${transmission.meta.wireSize} B" + if (transmission.meta.compressed) " (kompresja bezstratna)" else " (bez kompresji)")
            Text("Interwał: $interval ms • cykl nominalnie ${(repairSelection?.size ?: transmission.size).toLong() * interval / 1000} s")
            OutlinedButton(enabled = !receiving && !running && !busy, onClick = {
                repairScanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Zeskanuj żądanie brakujących bloków"))
            }) { Text("Skanuj żądanie naprawy od odbiorcy") }
            repairSelection?.let { selection ->
                Text("Ponawianie: ${selection.size} ramek")
                TextButton(onClick = { repairSelection = null; index = 0 }, enabled = !running) { Text("Wróć do pełnej sekwencji") }
            }
            Text("100 ms: 10 QR/s (kamera 30 kl./s); 50 ms: 20 QR/s (kamera 60 kl./s). Tempo rzeczywiste zależy od dekodera i wyświetlacza.")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(50, 100, 250).forEach { ms ->
                    FilterChip(selected = interval == ms, onClick = { interval = ms }, label = { Text("$ms ms") }, enabled = !running)
                }
            }
            Slider(value = interval.toFloat(), onValueChange = { interval = (it.toInt() / 50 * 50).coerceIn(50, 900) }, valueRange = 50f..900f, steps = 16, enabled = !running)
            if (preparing) Text("Przygotowywanie obrazów QR…")
            Button(enabled = !receiving && !busy && !preparing && prepared.size == transmission.size, onClick = { running = true }) { Text("Wyświetl kody QR na pełnym ekranie") }
        }
        if (running) {
            Dialog(onDismissRequest = { running = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                val view = LocalView.current
                DisposableEffect(view) {
                    val window = (view.parent as? DialogWindowProvider)?.window
                    window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val old = window?.attributes?.screenBrightness
                    if (window != null) window.attributes = window.attributes.apply { screenBrightness = 1f }
                    onDispose {
                        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        if (old != null && window != null) window.attributes = window.attributes.apply { screenBrightness = old }
                    }
                }
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text("Ramka ${index + 1} / ${repairSelection?.size ?: frames?.size ?: 0}")
                        bitmap?.let { PixelAlignedQr(it, "Kod transferu pliku", Modifier.fillMaxWidth().weight(1f)) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Tempo: $interval ms")
                            TextButton(onClick = { interval = (interval + 100).coerceAtMost(900) }) { Text("Wolniej") }
                            TextButton(onClick = { interval = (interval - 50).coerceAtLeast(50) }) { Text("Szybciej") }
                        }
                        OutlinedButton(onClick = { running = false }) { Text("Zakończ wyświetlanie") }
                    }
                }
            }
        }
        HorizontalDivider()
        Button(enabled = !busy && !running && !receiving && received == null, onClick = {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
                receiving = true
            else cameraPermission.launch(Manifest.permission.CAMERA)
        }) { Text("Odbierz plik — skanuj kody") }
        if (receiving) {
            ContinuousFileScanner { raw ->
                if (receiving && received == null) {
                    try {
                        received = receiver.accept(raw)
                        progress = receiver.progress
                        count = receiver.meta?.count ?: 0
                        repaired = receiver.recovered
                        repeated = receiver.duplicates
                        if (received != null) {
                            receiving = false
                            status = "Odebrano wszystkie ramki. SHA-256 zgodny."
                        }
                    } catch (_: Exception) {
                        rejected++
                        if (receiver.meta?.let { receiver.progress == it.count } == true) {
                            receiving = false; receiver.reset(); progress = 0; count = 0; repaired = 0; repeated = 0
                            status = "Plik nie przeszedł końcowej walidacji. Rozpocznij odbiór ponownie."
                        } else status = "Odrzucono ramkę. Pętla nada kolejne kopie."
                    }
                }
            }
            OutlinedButton(onClick = { receiving = false }) { Text("Zatrzymaj skanowanie") }
        }
        if (count > 0) {
            LinearProgressIndicator(progress = { progress.toFloat() / count }, modifier = Modifier.fillMaxWidth())
            Text("Odebrano $progress / $count ramek danych • odzyskano: $repaired • duplikaty: $repeated • odrzucono: $rejected")
            if (received == null) {
                Text("Brakujące indeksy: " + receiver.missing().take(20).joinToString(", ") + if (count - progress > 20) "…" else "")
                OutlinedButton(enabled = progress < count, onClick = {
                    receiving = false
                    val m = receiver.meta
                    if (m != null) requestBitmap = fileQrBitmap(QrFileProtocol.repairRequest(m, receiver.missing()), QrFileProtocol.Profile.ROBUST)
                }) { Text("Pokaż żądanie brakujących bloków") }
            }
        }
        requestBitmap?.let { request ->
            Dialog(onDismissRequest = { requestBitmap = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Nadawca skanuje ten kod, aby ponowić brakujące bloki.")
                        PixelAlignedQr(request, "Żądanie naprawy", Modifier.fillMaxWidth().weight(1f))
                        Button(onClick = { requestBitmap = null; receiving = true }) { Text("Wznów odbiór") }
                        TextButton(onClick = { requestBitmap = null }) { Text("Zamknij") }
                    }
                }
            }
        }
        received?.let { file ->
            Text("Plik: ${file.meta.name} • ${file.meta.size} B • ${file.meta.mime}")
            Button(enabled = !busy, onClick = { save.launch(file.meta.name) }) { Text("Zapisz odebrany plik") }
        }
        OutlinedButton(enabled = !busy, onClick = {
            receiving = false; requestBitmap = null; receiver.reset(); received = null; progress = 0; count = 0; repaired = 0; repeated = 0; rejected = 0; status = "Odbiór wyzerowany."
        }) { Text("Wyzeruj odbiór") }
        if (status.isNotBlank()) Text(status)
    }
}

@Composable
private fun ContinuousFileScanner(onCode: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentCallback by rememberUpdatedState(onCode)
    val scanner = remember(context) {
        DecoratedBarcodeView(context).apply {
            barcodeView.decoderFactory = DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
            barcodeView.cameraSettings.setAutoFocusEnabled(true)
            barcodeView.cameraSettings.setContinuousFocusEnabled(true)
            setStatusText("Skieruj aparat na wyświetlane kody QR")
        }
    }
    DisposableEffect(scanner, lifecycle) {
        scanner.decodeContinuous(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult) { result.text?.let(currentCallback) }
            override fun possibleResultPoints(resultPoints: List<ResultPoint>) = Unit
        })
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) scanner.resume()
            if (event == Lifecycle.Event.ON_PAUSE) scanner.pause()
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) scanner.resume()
        onDispose { lifecycle.removeObserver(observer); scanner.pause() }
    }
    AndroidView(factory = { scanner }, modifier = Modifier.fillMaxWidth().height(300.dp))
}
