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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun fileQrBitmap(payload: String): Bitmap {
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 960, 960,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4))
    val pixels = IntArray(matrix.width * matrix.height) { i ->
        if (matrix[i % matrix.width, i / matrix.width]) Color.BLACK else Color.WHITE
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

@Composable
internal fun QrFileTransferScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var frames by remember { mutableStateOf<List<String>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var receiving by remember { mutableStateOf(false) }
    var received by remember { mutableStateOf<QrFileProtocol.Received?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var count by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    val receiver = remember { QrFileProtocol.Receiver() }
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
            frames = emptyList(); bitmap = null; running = false; busy = true
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val resolver = context.contentResolver
                        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "plik"
                        val mime = resolver.getType(uri) ?: "application/octet-stream"
                        val bytes = resolver.openInputStream(uri)?.use { input ->
                            val buffer = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(4096)
                            while (true) {
                                val n = input.read(chunk)
                                if (n < 0) break
                                require(buffer.size() + n <= QrFileProtocol.MAX_BYTES) { "Limit pliku: 64 KiB." }
                                buffer.write(chunk, 0, n)
                            }
                            buffer.toByteArray()
                        } ?: error("Brak dostępu do pliku.")
                        QrFileProtocol.encode(name, mime, bytes)
                    }
                    index = 0; frames = result
                    status = "Przygotowano ${result.size} kodów. Uruchom wyświetlanie."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { status = "Nie można odczytać pliku. Limit: 64 KiB, plik nie może być pusty." }
                finally { busy = false }
            }
        }
    }
    LaunchedEffect(frames, index, running) {
        bitmap = null
        if (running && frames.isNotEmpty()) {
            bitmap = withContext(Dispatchers.Default) { fileQrBitmap(frames[index]) }
            if (frames.size > 1) {
                delay(500)
                index = (index + 1) % frames.size
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Transfer plików przez QR", style = MaterialTheme.typography.headlineSmall)
        Text("Bez internetu. Plik 1–65 536 bajtów. PDF, PNG, DOC, DOCX i inne pliki są przekazywane w oryginalnej postaci.")
        Text("Kody nie są szyfrowane: każdy, kto je zeskanuje, może odtworzyć plik. Używaj tylko dla niesensytywnych danych. SHA-256 sprawdza kompletność, nie tożsamość nadawcy.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(enabled = !busy && !receiving, onClick = { pick.launch(arrayOf("*/*")) }) { Text("Wybierz plik do wysłania") }
        if (frames.isNotEmpty()) {
            Button(enabled = !receiving, onClick = { running = !running }) {
                Text(if (running) "Zatrzymaj wyświetlanie" else "Wyświetl kody QR")
            }
            if (running) {
                Text("Ramka ${index + 1} / ${frames.size}")
                bitmap?.let { Image(it.asImageBitmap(), "Kod transferu pliku", Modifier.fillMaxWidth().aspectRatio(1f)) }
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
                        if (received != null) {
                            receiving = false
                            status = "Odebrano wszystkie ramki. SHA-256 zgodny."
                        }
                    } catch (_: Exception) { status = "Odrzucono nieprawidłową lub obcą ramkę. W razie potrzeby wyzeruj odbiór." }
                }
            }
            OutlinedButton(onClick = { receiving = false }) { Text("Zatrzymaj skanowanie") }
        }
        if (count > 0) Text("Odebrano ${progress} / ${count} ramek")
        received?.let { file ->
            Text("Plik: ${file.meta.name} • ${file.meta.size} B • ${file.meta.mime}")
            Button(enabled = !busy, onClick = { save.launch(file.meta.name) }) { Text("Zapisz odebrany plik") }
        }
        OutlinedButton(enabled = !busy, onClick = {
            receiving = false; receiver.reset(); received = null; progress = 0; count = 0; status = "Odbiór wyzerowany."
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
        onDispose { lifecycle.removeObserver(observer); scanner.pause() }
    }
    AndroidView(factory = { scanner }, modifier = Modifier.fillMaxWidth().height(300.dp))
}
