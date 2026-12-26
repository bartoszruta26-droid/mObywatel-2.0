// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.common.model.DownloadConditions
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Composable
internal fun OfficialDocumentsScreen(onBack:()->Unit, readOnly:Boolean=false, initialDocumentId:String?=null, onEditGraphic:(String)->Unit = {}) {
    val context= LocalContext.current
    var records by remember { mutableStateOf(OfficialDocumentStore.loadWithDefaults(context)) }
    var selected by remember(initialDocumentId) { mutableStateOf(initialDocumentId) }
    var status by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var translationTarget by remember(selected) { mutableStateOf("en") }
    var translating by remember(selected) { mutableStateOf(false) }
    var translationStatus by remember(selected) { mutableStateOf("") }
    val translationScope = rememberCoroutineScope()
    val translatedFields = remember(selected) { mutableStateMapOf<String, String>() }
    val attachmentPicker= rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val id=selected
        if(id!=null && uris.isNotEmpty()) runCatching {
            uris.forEach { OfficialDocumentStore.addAttachment(context,it,id) }
        }.onSuccess { status="Dodano załączniki. Pliki zapisano w zaszyfrowanym archiwum lokalnym."; refresh++ }
            .onFailure { status="Błąd załącznika: ${it.message}" }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("‹  Powrót", color=MaterialTheme.colorScheme.primary, fontWeight=FontWeight.SemiBold, modifier=Modifier.clickable(onClick=onBack).padding(vertical=5.dp))
        Text(if(readOnly) "Dokumenty urzędowe i ubezpieczeniowe" else "Formularze i ewidencja dokumentów", style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.Bold)
        Text("Wprowadzaj dane zgodnie z dokumentem źródłowym. Pliki i wpisy zachowują status nadany im przez właściwego wystawcę.", style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(selected==null) {
            if (!readOnly) CollapsibleGraphicSettingsSection("Szablony dokumentów") { JsonDocumentCatalogPanel() }
            officialDocTypes.groupBy { documentVisibilityGroup(it.id) }.forEach { (group, types) ->
                androidx.compose.runtime.key(group) {
                CollapsibleGraphicSettingsSection(group) {
            types.forEach { type ->
                val values=records[type.id].orEmpty()
                val populated=values.values.any { it.isNotBlank() }
                MoreTileSurface(Modifier.clickable { selected=type.id }) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Description,contentDescription=null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(30.dp))
                        Column(Modifier.weight(1f)) {
                            Text(OfficialDocumentContentRepository.title(context, type.id, type.title),fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                            Text(if(populated) "Dane zapisane" else "Brak danych",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            if (!readOnly) TextButton(onClick = { onEditGraphic(type.id) }) { Text("Wygląd") }
                            Text("Otwórz",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
                }
                }
            }
        } else {
            val type=officialDocTypes.first { it.id==selected }
            val documentTitle = OfficialDocumentContentRepository.title(context, type.id, type.title)
            val documentFields = OfficialDocumentContentRepository.fields(context, type.id, type.fields)
            val isCivicAgreement = type.id == CivicInterventionAgreementRenderer.DOCUMENT_ID
            val values=records[type.id].orEmpty()
            val settingsState = rememberLegitimacyPreviewSettings(type.id)
            val isHumanitarianExportForm = type.id.startsWith("export_customs_import_evidence_") ||
                type.id.startsWith("export_delivery_declaration_")
            val local = remember(type.id, records) { mutableStateMapOf<String, String>().apply { putAll(OfficialDocumentContentRepository.defaults(context, type.id).ifEmpty { defaultOfficialDocumentFieldValues(type.id) }); putAll(values) } }
            Text(documentTitle,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
            val documentNote = if (isCivicAgreement) {
                OfficialDocumentContentRepository.note(context, type.id, type.note)
            } else {
                JsonDocumentCatalog.builtinEntry(context, type.id)?.optString("note") ?: type.note
            }
            // Both previews and PDF export receive this exact rendering of the current form.
            // A broken template must never fall back to exporting only the field values.
            val templateResult = if (isCivicAgreement) runCatching {
                require(documentFields.size == CivicInterventionAgreementRenderer.FIELD_KEYS.size) {
                    "Pola formularza nie odpowiadają wzorowi umowy."
                }
                CivicInterventionAgreementRenderer.render(
                    requireNotNull(OfficialDocumentContentRepository.templateMarkdown(context, type.id)) {
                        "Brak kompletnego wzoru umowy."
                    },
                    local.toMap(),
                    documentNote
                )
            } else null
            if(documentNote.isNotBlank()) Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)) {
                Text(documentNote,Modifier.padding(12.dp),color=MaterialTheme.colorScheme.onSurface,style=MaterialTheme.typography.bodySmall)
            }
            if (isHumanitarianExportForm && !readOnly) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Tłumaczenie dwujęzyczne / Bilingual translation", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Oryginał pozostaje niezmieniony. Model językowy może wymagać pobrania przez Wi-Fi. Tłumaczenie jest maszynowe, pomocnicze i niepoświadczone; nie zastępuje urzędowego tłumaczenia ani dokumentu wystawcy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("en" to "English", "it" to "Italian", "fr" to "Français", "de" to "Deutsch").forEach { (code, name) ->
                                TextButton(enabled = !translating, onClick = { translationTarget = code; translatedFields.clear() }) {
                                    Text(if (translationTarget == code) "• $name" else name)
                                }
                            }
                        }
                        Button(enabled = !translating, onClick = {
                            translating = true
                            translationStatus = "Tłumaczenie w toku…"
                            translationScope.launch {
                                try {
                                    val target = requireNotNull(TranslateLanguage.fromLanguageTag(translationTarget))
                                    val provider = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.POLISH).setTargetLanguage(target).build())
                                    try {
                                    provider.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build()).await()
                                    val result = linkedMapOf<String, String>()
                                    documentFields.forEachIndexed { index, label ->
                                        result["label_$index"] = provider.translate(label).await()
                                        val value = local["f$index"].orEmpty()
                                        if (value.isNotBlank()) {
                                            result["value_$index"] = provider.translate(value).await()
                                        }
                                    }
                                    result["title"] = provider.translate(documentTitle).await()
                                    result["note"] = if (documentNote.isBlank()) "" else provider.translate(documentNote).await()
                                    translatedFields.clear()
                                    translatedFields.putAll(result)
                                    translationStatus = "Utworzono tłumaczenie robocze. Oryginał nie został zmieniony."
                                    } finally { provider.close() }
                                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                                catch (failure: Exception) {
                                    translationStatus = "Nie udało się przetłumaczyć formularza: ${failure.message ?: "błąd tłumacza"}"
                                } finally {
                                    translating = false
                                }
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (translating) "Tłumaczenie…" else "Przetłumacz formularz")
                        }
                        if (translationStatus.isNotBlank()) Text(translationStatus, style = MaterialTheme.typography.bodySmall)
                        translatedFields["title"]?.let { Text(it, fontWeight = FontWeight.Bold) }
                        translatedFields["note"]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        documentFields.forEachIndexed { index, _ ->
                            val translatedLabel = translatedFields["label_$index"]
                            val translatedValue = translatedFields["value_$index"]
                            if (!translatedLabel.isNullOrBlank() || !translatedValue.isNullOrBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    translatedLabel?.let { Text(it, fontWeight = FontWeight.SemiBold) }
                                    translatedValue?.let { Text(it) }
                                }
                            }
                        }
                    }
                }
            }
            if (readOnly) {
                val previewSettings = settingsState.value
                val previewFields = documentFields.mapIndexed { index, label ->
                    Triple("field_$index", label.uppercase(), local["f$index"].orEmpty().ifBlank { "—" })
                }
                if (isCivicAgreement) OfficialTemplatePreview(requireNotNull(templateResult)) else CredentialCardSides(
                    documentKey = type.id,
                    title = documentTitle.uppercase(),
                    subtitle = "PODGLĄD EWIDENCYJNY",
                    holderName = local.values.firstOrNull { it.isNotBlank() } ?: "DANE DOKUMENTU",
                    fields = previewFields,
                    settings = previewSettings
                )
                Text("Podgląd wyłącznie do odczytu. Edycja jest dostępna w Więcej → Ustawienia → dokumenty cywilne.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            } else {
                if (!LocalDocumentOcrStageRendered.current) {
                    GeneralDocumentOcrEditor("civil", local, context) { status = it }
                }
                key(type.id, documentFields, records) {
                    OfficialFormPrefill(type.id, documentFields, records, local) { status = it }
                }
                documentFields.forEachIndexed { index, label ->
                    DocumentFieldEditor(
                        documentKey = type.id,
                        fieldKey = "field_$index",
                        label = label,
                        settingsState = settingsState,
                        value = local["f$index"].orEmpty(),
                        onValueChange = { local["f$index"] = it },
                        minLines = if (index >= 6) 2 else 1,
                        maxLines = 4
                    )
                    val suggestions = OfficialDocumentContentRepository.suggestions(context, type.id, "f$index")
                    if (suggestions.isNotEmpty()) {
                        Text("Podpowiedzi — wybierz, aby wstawić:", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            suggestions.forEach { option ->
                                TextButton(onClick = { local["f$index"] = option }) { Text(option) }
                            }
                        }
                    }
                }
                DocumentOriginalAttachments(type.id)
            }
            if (!readOnly) {
                OutlinedButton(onClick = { onEditGraphic(type.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Edytuj wygląd graficzny")
                }
                val previewFields = documentFields.mapIndexed { index, label ->
                    Triple("field_$index", label.uppercase(), local["f$index"].orEmpty().ifBlank { "—" })
                }
                Text("Podgląd dokumentu", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                if (isCivicAgreement) OfficialTemplatePreview(requireNotNull(templateResult)) else CredentialCardSides(
                    documentKey = type.id,
                    title = type.title.uppercase(),
                    subtitle = "PODGLĄD EWIDENCYJNY",
                    holderName = local.values.firstOrNull { it.isNotBlank() } ?: "DANE DOKUMENTU",
                    fields = previewFields,
                    settings = settingsState.value
                )
            }
            if(type.id=="criminal_record") {
                if (!readOnly) OutlinedButton(onClick={attachmentPicker.launch(arrayOf("application/pdf","text/xml","application/xml"))},modifier=Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.FolderOpen,contentDescription=null); Spacer(Modifier.width(8.dp)); Text("Dodaj oryginalny plik PDF lub XML")
                }
                OfficialDocumentStore.attachments(context,type.id).forEach { Text("Załącznik: $it",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.bodySmall) }
                Text("Plik PDF/XML jest przechowywany jako załącznik. Aplikacja nie weryfikuje podpisu elektronicznego, pieczęci ani statusu KRK.",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
            }
            if(!readOnly) Button(onClick=RegisterFormSave {
                runCatching { OfficialDocumentStore.save(context,records+(type.id to local)); records=OfficialDocumentStore.load(context); status="Zapisano dane lokalnie." }
                    .onFailure { status="Błąd zapisu: ${it.message}" }
            },modifier=Modifier.fillMaxWidth()) { Text("Zapisz zmiany") }
            DocumentPdfExportButton(documentTitle, local.mapKeys { (key, _) ->
                if (key.startsWith("f")) documentFields.getOrNull(key.removePrefix("f").toIntOrNull() ?: -1) ?: key else key
            }, documentType = type.id, templateText = templateResult?.getOrNull(),
                enabled = templateResult?.isSuccess != false)
            if(status.isNotBlank()) Text(status,color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.bodySmall)
            TextButton(onClick={selected=null;status=""}) { Text("Wróć do katalogu") }
        }
        Text("Dane są szyfrowane lokalnie w pamięci aplikacji. Aplikacja nie pobiera danych z rejestrów państwowych i nie wystawia dokumentów w imieniu organów.",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun OfficialTemplatePreview(result: Result<OfficialTemplateText>) {
    val rendered = result.getOrNull()
    if (rendered != null) {
        Card(Modifier.fillMaxWidth()) {
            Text(rendered.text, Modifier.padding(16.dp).testTag("official-template-preview"),
                style = MaterialTheme.typography.bodyMedium)
        }
    } else {
        Text(
            "Nie można wyświetlić pełnego wzoru umowy ani zapisać go do PDF. " +
                (result.exceptionOrNull()?.message ?: "Nieprawidłowy wzór dokumentu."),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("official-template-error")
        )
    }
}
