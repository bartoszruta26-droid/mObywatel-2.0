// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val ENTRY_BRAND_MARK_SIZE = 64.dp

@Composable
private fun BrandMark(size: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val appearance = LocalApplicationAppearance.current
    Image(
        painter = painterResource(applicationDrawable(context, appearance.headerEmblem,
            R.drawable.file_00000000532082108d561dcd2385f8f9)),
        contentDescription = "Godło aplikacji",
        modifier = Modifier.size(size),
        contentScale = ContentScale.Fit
    )
}

@Composable
private fun EntryBackground() {
    val context = LocalContext.current
    val appearance = LocalApplicationAppearance.current
    Image(
        painter = painterResource(
            applicationDrawable(
                context,
                appearance.loginBackground,
                R.drawable.file_00000000e0e4820a839fa3184993f41b
            )
        ),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )
    Box(Modifier.fillMaxSize().background(Color(0x55000000)))
}

@Composable
private fun ApplicationBrandTitle(color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            "mObywatelska 2.0",
            color = color,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun EntryFooter(foreground: Color) {
    val context = LocalContext.current
    var showPlan by remember { mutableStateOf(false) }
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            ENTRY_RECOVERY_PLAN_LABEL,
            modifier = Modifier.weight(1f).clickable { showPlan = true }.padding(vertical = 8.dp),
            color = foreground,
            textDecoration = TextDecoration.None,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            version?.let { "wersja $it" } ?: "",
            color = foreground,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
    if (showPlan) RecoveryPlanWebDialog(onClose = { showPlan = false })
}

internal const val ENTRY_RECOVERY_PLAN_LABEL = "Więcej o Krajowym Planie\nOdbudowy"
internal const val ENTRY_RECOVERY_PLAN_URL = "https://www.gov.pl/web/planodbudowy"

/** Public information navigation only; no app credentials or JavaScript bridge. */
internal fun isRecoveryPlanNavigationAllowed(uri: Uri): Boolean {
    val host = uri.host?.lowercase(java.util.Locale.ROOT) ?: return false
    return uri.scheme == "https" && uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) &&
        (host == "gov.pl" || host.endsWith(".gov.pl"))
}

@Composable
private fun RecoveryPlanWebDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var canGoBack by remember { mutableStateOf(false) }
    var pageAddress by remember { mutableStateOf(ENTRY_RECOVERY_PLAN_URL) }
    var message by remember { mutableStateOf("") }
    val webView = remember(context) {
        WebView(context).apply {
            settings.javaScriptEnabled = false
            settings.domStorageEnabled = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val allowed = isRecoveryPlanNavigationAllowed(request.url)
                    if (!allowed && request.isForMainFrame) {
                        message = "Odnośnik poza zabezpieczonym serwisem gov.pl."
                    }
                    return !allowed
                }

                override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                    if (!isRecoveryPlanNavigationAllowed(Uri.parse(url))) {
                        view.stopLoading()
                        message = "Zablokowano nawigację poza gov.pl."
                        return
                    }
                    pageAddress = url
                    message = ""
                }

                override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                    canGoBack = view.canGoBack()
                    if (url != null && isRecoveryPlanNavigationAllowed(Uri.parse(url))) pageAddress = url
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) message = "Nie udało się otworzyć strony. Sprawdź połączenie."
                }
            }
            loadUrl(ENTRY_RECOVERY_PLAN_URL)
        }
    }
    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            (webView.parent as? android.view.ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }
    val goBackOrClose = { if (webView.canGoBack()) webView.goBack() else onClose() }
    Dialog(
        onDismissRequest = goBackOrClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = goBackOrClose, enabled = canGoBack) { Text("Wstecz") }
                    TextButton(onClick = { webView.reload() }) { Text("Odśwież") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("Zamknij") }
                }
                Text("Krajowy Plan Odbudowy • gov.pl", modifier = Modifier.padding(horizontal = 12.dp),
                    fontWeight = FontWeight.SemiBold)
                Text(pageAddress, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall, maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (message.isNotBlank()) Text(message, modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.error)
                AndroidView(factory = { webView }, modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
internal fun EntryWelcomeScreen(onStart: () -> Unit, onSkip: () -> Unit) {
    val foreground = Color(0xFFFFF1D1)
    val context = LocalContext.current
    val hasLocalCredential = remember { runCatching { LocalAccessCredentialStore.mode(context) != null }.getOrDefault(false) }
    Box(Modifier.fillMaxSize()) {
        EntryBackground()
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BrandMark(size = ENTRY_BRAND_MARK_SIZE)
                ApplicationBrandTitle(foreground)
            }
            Spacer(Modifier.height(34.dp))
            Text(
                "Dzień dobry!",
                color = foreground,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (hasLocalCredential) "Zaloguj się do aplikacji" else "Przejdź do aplikacji",
                color = foreground,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(17.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(if (hasLocalCredential) "Zaloguj się" else "Kontynuuj", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(18.dp))
            EntryFooter(foreground)
        }
    }
}

@Composable
internal fun EntryLoginScreen(onDemo: () -> Unit, onBack: () -> Unit) {
    val cream = Color(0xFFFFF1D1)
    val context = LocalContext.current
    var pending by remember { mutableStateOf(false) }
    var accessError by remember { mutableStateOf(false) }
    val localRecord = remember { runCatching { LocalAccessCredentialStore.mode(context) } }
    val localMode = localRecord.getOrNull()
    var secret by remember { mutableStateOf("") }
    var localMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        EntryBackground()
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BrandMark(size = ENTRY_BRAND_MARK_SIZE)
                ApplicationBrandTitle(cream)
            }
            Spacer(Modifier.height(38.dp))
            Text(
                when (localMode) {
                    LocalAccessMode.PIN -> "Wpisz PIN"
                    LocalAccessMode.PASSWORD -> "Wpisz hasło"
                    null -> "Wpisz PIN"
                },
                color = cream,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Zaloguj się do aplikacji",
                color = cream,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(42.dp))
            if (localRecord.isFailure) {
                Text("Nie można odczytać blokady lokalnej.", color = cream)
            } else {
                OutlinedTextField(
                    value = secret,
                    onValueChange = {
                        if (localMode != LocalAccessMode.PASSWORD) {
                            if (it.length <= (if (localMode == LocalAccessMode.PIN) 12 else 8) && it.all { ch -> ch in '0'..'9' }) secret = it
                        } else if (it.length <= 128) secret = it
                    },
                    enabled = !pending,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (localMode == LocalAccessMode.PASSWORD) "Hasło aplikacji" else "PIN aplikacji") },
                    shape = RoundedCornerShape(17.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = if (localMode == LocalAccessMode.PASSWORD) KeyboardType.Password else KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedLabelColor = cream, unfocusedLabelColor = cream,
                        focusedBorderColor = cream, unfocusedBorderColor = cream.copy(alpha = 0.8f), cursorColor = cream,
                        focusedContainerColor = Color.Black.copy(alpha = 0.28f), unfocusedContainerColor = Color.Black.copy(alpha = 0.20f)
                    )
                )
                Spacer(Modifier.height(8.dp))
                Text(if (localMode == null) "PIN nie jest ustawiony. Pozostaw pole puste i zaloguj się." else "Użyj PIN-u lub hasła aplikacji.",
                    color = cream, style = MaterialTheme.typography.bodyMedium)
                if (localMessage.isNotBlank()) Text(localMessage, color = cream)
            }
            if (accessError) {
                Text("Nie potwierdzono dostępu.", color = cream, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.weight(1f))
            Button(
                enabled = !pending && localRecord.isSuccess && (localMode == null || secret.isNotEmpty()),
                onClick = {
                    accessError = false
                    if (localMode != null) {
                        val candidate = secret.toCharArray()
                        secret = ""
                        pending = true
                        localMessage = ""
                        scope.launch {
                            val result = try {
                                withContext(Dispatchers.IO) {
                                    LocalAccessCredentialStore.verify(context, candidate)
                                }
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            } finally {
                                candidate.fill('\u0000')
                            }
                            pending = false
                            when (result) {
                                LocalAccessResult.SUCCESS -> onDemo()
                                LocalAccessResult.THROTTLED -> localMessage = "Zbyt wiele prób. Spróbuj później."
                                LocalAccessResult.INVALID -> localMessage = "Niepoprawny PIN lub hasło."
                                else -> localMessage = "Nie można potwierdzić dostępu."
                            }
                        }
                    } else {
                        if (runCatching { LocalAccessCredentialStore.mode(context) == null }.getOrDefault(false)) onDemo()
                        else accessError = true
                    }
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(17.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("Zaloguj się", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(18.dp))
            EntryFooter(cream)
        }
    }
}
