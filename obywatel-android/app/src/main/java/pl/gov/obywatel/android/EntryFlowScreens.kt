// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0

package pl.gov.obywatel.android

import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
        Text(
            "aplikacja niezależna",
            color = color.copy(alpha = 0.92f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EntryFooter(foreground: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            "Nie jest aplikacją rządową ani usługą COI.",
            modifier = Modifier.weight(1f),
            color = foreground,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Tryb lokalny",
            color = foreground,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
internal fun EntryWelcomeScreen(onStart: () -> Unit, onSkip: () -> Unit) {
    val foreground = Color(0xFFFFF1D1)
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
                "Przejdź do aplikacji",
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
                Text("Kontynuuj", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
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
    val keyguard = context.getSystemService(KeyguardManager::class.java)
    var pending by remember { mutableStateOf(false) }
    var accessError by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pending = false
        if (result.resultCode == Activity.RESULT_OK) onDemo()
        else accessError = true
    }
    val secured = keyguard?.isDeviceSecure == true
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
                "Dostęp do aplikacji",
                color = cream,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Dostęp lokalny",
                color = cream,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(42.dp))
            Text(
                if (secured) "Potwierdź dostęp w systemowym oknie blokady Androida." else "Brak blokady urządzenia — dostęp nie jest uwierzytelniany.",
                color = cream,
                style = MaterialTheme.typography.bodyLarge
            )
            if (accessError) {
                Text("Nie potwierdzono dostępu.", color = cream, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.weight(1f))
            Button(
                enabled = !pending,
                onClick = {
                    accessError = false
                    if (keyguard == null) {
                        accessError = true
                    } else if (!keyguard.isDeviceSecure) {
                        onDemo()
                    } else {
                        @Suppress("DEPRECATION")
                        val intent = keyguard.createConfirmDeviceCredentialIntent(
                            "mObywatelska 2.0 — aplikacja niezależna",
                            "Potwierdzenie lokalnego dostępu na tym urządzeniu"
                        )
                        if (intent == null) {
                            accessError = true
                        } else {
                            pending = true
                            try {
                                launcher.launch(intent)
                            } catch (_: android.content.ActivityNotFoundException) {
                                pending = false
                                accessError = true
                            } catch (_: SecurityException) {
                                pending = false
                                accessError = true
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(17.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("Kontynuuj", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(18.dp))
            EntryFooter(cream)
        }
    }
}
