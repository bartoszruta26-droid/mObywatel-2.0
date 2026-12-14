// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation

/** Only booleans are retained, never credential values, lengths or hashes. */
internal data class CommunicationCredentialIntegrity(
    val passwordPresent: Boolean,
    val passwordMatchesInput: Boolean? = null,
    val passwordMatchesStored: Boolean? = null
) {
    val valid: Boolean get() = passwordPresent &&
        passwordMatchesInput != false && passwordMatchesStored != false
    fun reportFields(): String = buildString {
        append("passwordPresent=").append(passwordPresent)
        passwordMatchesInput?.let { append(" passwordMatchesInput=").append(it) }
        passwordMatchesStored?.let { append(" passwordMatchesStored=").append(it) }
    }
}

internal fun credentialIntegrity(actual: String?, input: String? = null, stored: String? = null) =
    CommunicationCredentialIntegrity(!actual.isNullOrEmpty(),
        input?.let { actual == it }, stored?.let { actual == it })

internal fun selectedCommunicationPassword(entered: String, saved: () -> String?): String =
    if (entered.isEmpty()) saved().orEmpty() else entered

internal fun verifyCommunicationPassword(
    component: DiagnosticComponent,
    protocol: DiagnosticProtocol,
    actual: String?,
    input: String? = null,
    stored: String? = null,
    log: DiagnosticBuffer = AppDiagnostics.log
): String {
    val integrity = credentialIntegrity(actual, input, stored)
    log.record(if (integrity.valid) DiagnosticLevel.DEBUG else DiagnosticLevel.ERROR,
        component, protocol, DiagnosticStage.CREDENTIAL_SELECTION,
        if (integrity.valid) DiagnosticOutcome.OK else DiagnosticOutcome.ERROR,
        error = if (integrity.valid) null else DiagnosticError.CONFIGURATION,
        credentialIntegrity = integrity)
    require(integrity.valid) { "Brak hasła lub niezgodność danych uwierzytelniających." }
    return requireNotNull(actual)
}

/** Masking is presentation only. The exact input is retained in caller state.
 * Visibility is opt-in and not saved across screen recreation. */
@Composable
internal fun CommunicationPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLength: Int? = null
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) { if (!enabled) visible = false }
    val tooLong = maxLength != null && value.length > maxLength
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        enabled = enabled,
        singleLine = true,
        isError = tooLong,
        supportingText = if (tooLong) ({ Text("Hasło przekracza dopuszczalny limit. Popraw je przed zapisem.") }) else null,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password
        ),
        visualTransformation = if (visible && enabled) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }, enabled = enabled) {
                Text(if (visible) "Ukryj" else "Pokaż")
            }
        }
    )
}
