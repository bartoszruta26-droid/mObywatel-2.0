// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import java.util.Locale
import org.json.JSONObject

internal const val LOCAL_CREDENTIAL_PREVIEW_NOTICE_PL =
    "Dokument obywatelski"

/** Only packaged, versioned translations; never read mutable user document fields. */
internal fun localCredentialPreviewNotice(context: Context, language: String): String {
    val code = language.substringBefore('-').substringBefore('_').lowercase(Locale.ROOT)
    return LOCAL_CREDENTIAL_PREVIEW_NOTICE_PL
}

@Composable
internal fun LocalCredentialPreviewNotice() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val language = ConfigurationCompat.getLocales(configuration)[0]?.language ?: "pl"
    val notice = remember(context, language) { localCredentialPreviewNotice(context, language) }
   
}
