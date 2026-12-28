// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import org.jsoup.Jsoup

internal data class AssistantPage(val text: String, val forms: List<List<String>>)

internal fun assistantPage(html: String): AssistantPage {
    val doc = Jsoup.parse(html)
    doc.select("script,style,head,nav,footer,template,noscript,[hidden],[aria-hidden=true],fieldset[disabled]").remove()
    val labels = doc.select("label[for]").associate { it.attr("for") to it.text() }
    val sensitive = Regex("password|passwd|hasło|haslo|login|token|otp|one-time|cc-|cardnumber|cvv|cvc|pin\\b|captcha|kod sms", RegexOption.IGNORE_CASE)
    val forms = doc.select("form").take(12).mapNotNull { form ->
        val fields = form.select("input,textarea").take(100).mapNotNull field@{ el ->
            if (el.hasAttr("readonly") || el.hasAttr("disabled") ||
                el.attr("type").lowercase() !in setOf("", "text", "email", "tel", "url", "search", "number", "date")) return@field null
            val title = listOf(el.attr("aria-label"), labels[el.id()].orEmpty(),
                el.closest("label")?.ownText().orEmpty(), el.attr("placeholder"), el.attr("name"), el.id())
                .firstOrNull { it.isNotBlank() } ?: return@field null
            if (sensitive.containsMatchIn(listOf(title, el.id(), el.attr("name"), el.attr("autocomplete")).joinToString(" "))) return@field null
            title.replace(Regex("\\s+"), " ").trim().take(100)
        }.take(40)
        fields.takeIf { it.isNotEmpty() }
    }
    doc.select("input,textarea,select,button").remove()
    return AssistantPage(doc.body().wholeText().replace(Regex("\\n{3,}"), "\n\n").trim().take(24000), forms)
}

@Composable
internal fun AssistantWebForms(forms: List<List<String>>) {
    var selected by remember(forms) { mutableIntStateOf(-1) }
    if (forms.isEmpty()) return
    Text("Lokalna kopia pól tekstowych. Dane nie trafią na stronę. Nie wpisuj haseł ani danych płatniczych.")
    forms.forEachIndexed { index, labels ->
        TextButton(onClick = { selected = if (selected == index) -1 else index }) {
            Text("Formularz ${index + 1} · ${labels.first()} · pól: ${labels.size}")
        }
        val values = remember(forms, index) { mutableStateMapOf<Int,String>() }
        if (selected == index) key(index) {
            val bridge = remember { FormBridge() }
            CompositionLocalProvider(LocalFormBridge provides bridge) {
                labels.forEachIndexed { n, label ->
                    val value = values[n].orEmpty()
                    RegisterFormField("web:$index:$n", label, value) { values[n] = it }
                    OutlinedTextField(value, { values[n] = it }, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
                }
                FormBridgeButton(bridge)
                TextButton(onClick = { values.clear() }) { Text("Wyczyść szkic") }
            }
        }
    }
}
