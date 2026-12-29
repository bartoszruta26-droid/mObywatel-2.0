// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ai.onnxruntime.*
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.text.Normalizer
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.*

// Offline Polish approximation for Multi8's IPA alphabet. Keep stress and word boundaries.
internal object Multi8Polish {
    private const val vowels = "aąeęioóuy"
    private val sounds = mapOf(
        "dzi" to "dʑ", "dź" to "dʑ", "dż" to "dʒ", "dz" to "dz", "cz" to "tʃ",
        "sz" to "ʃ", "rz" to "ʒ", "ch" to "x", "ci" to "tɕ", "si" to "ɕ",
        "zi" to "ʑ", "ni" to "ɲ", "ć" to "tɕ", "ś" to "ɕ", "ź" to "ʑ",
        "ń" to "ɲ", "ż" to "ʒ", "c" to "ts", "w" to "v", "ł" to "w",
        "ó" to "u", "y" to "ɨ", "g" to "ɡ", "h" to "x", "e" to "ɛ", "o" to "ɔ",
        "x" to "ks", "q" to "k")
    private val unvoice = mapOf("b" to "p", "d" to "t", "ɡ" to "k", "v" to "f",
        "z" to "s", "ʒ" to "ʃ", "ʑ" to "ɕ", "dʒ" to "tʃ", "dʑ" to "tɕ", "dz" to "ts")
    private val digits = listOf("zero","jeden","dwa","trzy","cztery","pięć","sześć","siedem","osiem","dziewięć")

    private fun word(value: String): String {
        val syllables = value.indices.filter { i ->
            value[i] in vowels && !(value[i] == 'i' && i+1 < value.length && value[i+1] in vowels)
        }
        val stress = syllables.getOrNull((syllables.size - 2).coerceAtLeast(0))
        var i = 0
        return buildString {
            while (i < value.length) {
                val key = (min(3, value.length - i) downTo 1).map { value.substring(i, i + it) }
                    .first { it.length == 1 || it in sounds }
                val next = value.getOrNull(i + key.length) ?: ' '
                if (i == stress) append('ˈ')
                var phone = when (key) {
                    "ą", "ę" -> (if (key == "ą") "ɔ" else "ɛ") + when (next) {
                        'b','p' -> "m"
                        'd','t','c','z' -> "n"
                        'k','g' -> "ŋ"
                        'ł','l' -> ""
                        ' ' -> if (key == "ę") "" else "̃"
                        else -> "̃"
                    }
                    "i" -> if (next in vowels) "j" else "i"
                    else -> sounds[key] ?: key
                }
                if (next in " ptkfsśch" || (key in listOf("rz","w") && i > 0 && value[i-1] in "ptkfsśch"))
                    phone = unvoice[phone] ?: phone
                append(phone)
                if (key.length > 1 && key.endsWith('i') && next !in vowels) {
                    if (stress == i + key.lastIndex) append('ˈ')
                    append('i')
                }
                i += key.length
            }
        }
    }

    fun phones(text: String): String {
        val expanded = text.lowercase().map { if (it in '0'..'9') " " + digits[it - '0'] + " " else it.toString() }.joinToString("")
        return Regex("[a-ząćęłńóśźż]+|[.,!?:;]").findAll(expanded)
            .joinToString(" ") { if (it.value.first().isLetter()) word(it.value) else it.value }
            .replace(Regex(" ([.,!?:;])"), "$1")
    }

    fun ids(text: String, alphabet: Map<String, Long>): LongArray {
        require(text.length <= 2048)
        val phones = phones(text)
        require(phones.any { it.isLetter() } && phones.length <= 1023) { "Podziel tekst Multi8 na krótsze polskie zdania" }
        val pad = alphabet.getValue("_")
        val ids = mutableListOf(alphabet.getValue("^"), pad)
        for (ch in phones) {
            ids.add(alphabet.getValue(ch.toString()))
            ids.add(pad)
        }
        ids.add(alphabet.getValue("$"))
        return ids.toLongArray()
    }
}
