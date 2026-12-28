// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.json.JSONObject

internal data class LocalModelList(
    val models: List<QwenPack>,
    val links: List<PublicQwenVariant>,
    val translateQwen: Boolean,
    val bielik: List<BielikChoice> = emptyList()
)

internal object ModelJson {
    private val segment = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,159}")
    private val revision = Regex("[a-f0-9]{40}")
    private val source = Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/resolve/[a-f0-9]{40}/(?:onnx/)?[A-Za-z0-9_.-]+")
    private fun JSONObject.name(field: String) = getString(field).also { require(segment.matches(it)) }
    private fun JSONObject.rows(field: String, max: Int = 200): List<JSONObject> {
        val array = getJSONArray(field)
        require(array.length() <= max)
        return List(array.length()) { array.getJSONObject(it) }
    }

    fun parse(raw: String): LocalModelList {
        val root = JSONObject(raw)
        require(root.toString(2).toByteArray().size <= 524280)
        require(root.getInt("version") == 1)
        val models = root.rows("models").map { m ->
            val repo = m.getString("repo")
            require(repo.split('/').let { it.size == 2 && it.all(segment::matches) })
            val rev = m.getString("revision").also { require(revision.matches(it)) }
            val parts = m.rows("parts", 32).mapIndexed { index, p ->
                val name = p.name("name")
                require(name.endsWith(".gguf") || (index == 0 && name.endsWith(".onnx")))
                val url = p.getString("url")
                require(url.startsWith("https://huggingface.co/") && url.endsWith("?download=true"))
                val path = url.removePrefix("https://huggingface.co/").removeSuffix("?download=true")
                require(source.matches(path) && path.split('/').all(segment::matches) && path.endsWith("/$name"))
                require(index > 0 || path.startsWith("$repo/resolve/$rev/"))
                QwenPart(name, p.getLong("size").also { require(it in 1L..500_000_000_000L) },
                    p.getString("sha256").also { require(it.matches(Regex("[a-f0-9]{64}"))) }, path)
            }
            require(parts.isNotEmpty() && parts.distinctBy { it.name }.size == parts.size)
            val onnx = parts.first().name.endsWith(".onnx")
            require(!onnx || parts.size == 2)
            val title = m.getString("title").trim()
            require(title.length in 1..160 && title.none { it.isISOControl() })
            val reserve = m.getLong("reserveMb")
            require(reserve in (if (onnx) 960L else 768L)..64000L)
            QwenPack(title, repo, rev, parts, m.getBoolean("compact"), m.getBoolean("medical"), reserve * 1000000L)
        }
        require(models.isNotEmpty() && models.distinctBy { it.key }.size == models.size)
        val links = root.rows("links").map {
            PublicQwenVariant(it.name("family"), it.name("filename").also { f -> require(f.endsWith(".gguf")) },
                it.name("quantization"), it.getInt("approxMb").also { mb -> require(mb > 0) },
                it.getString("revision").also { r -> require(r == "main" || revision.matches(r)) },
                it.optString("owner", "Qwen").also { owner -> require(owner in setOf("Qwen", "unsloth")) })
        }
        require(links.distinctBy { it.id }.size == links.size)
        val choices = if (!root.has("bielik")) emptyList() else root.rows("bielik").map { item ->
            val repo = item.getString("repo")
            val name = item.name("name")
            val hash = item.getString("sha256")
            val url = item.getString("url")
            require(repo.substringBefore('/') in setOf("second-state", "speakleash") &&
                repo.substringAfter('/').startsWith("Bielik-") && segment.matches(repo.substringAfter('/')))
            require(name.endsWith(".gguf") && hash.matches(Regex("[a-f0-9]{64}")))
            val ref = url.substringAfter("/resolve/").substringBefore('/')
            require((ref == "main" || revision.matches(ref)) &&
                url == "https://huggingface.co/$repo/resolve/$ref/$name?download=true")
            BielikChoice(item.getString("title"), repo, name, item.getInt("approxMb"), hash, url)
        }
        require(choices.distinctBy { it.hash }.size == choices.size)
        return LocalModelList(models, links, root.getBoolean("translateQwen"), choices)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("llm_catalog_v1", Context.MODE_PRIVATE)
    private val bundled by lazy {
        requireNotNull(ModelJson::class.java.getResourceAsStream("/llm-models.json")).bufferedReader().use { it.readText() }
    }
    private val defaults by lazy { parse(bundled) }
    @Volatile private var current: LocalModelList? = null
    val data get() = current ?: defaults

    @Synchronized fun load(context: Context): LocalModelList {
        current?.let { return it }
        val raw = prefs(context).getString("json", null)
        return (if (raw == null) defaults else runCatching { parse(raw) }.getOrDefault(defaults))
            .also { current = it }
    }

    fun translating(context: Context) = prefs(context).getBoolean("translate", false)
    fun toggle(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("translate", enabled).apply()
    }
    fun export(context: Context): String =
        JSONObject(prefs(context).getString("json", null) ?: bundled)
            .put("translateQwen", translating(context)).toString(2)

    @Synchronized fun registerBielik(context: Context, item: BielikChoice, descriptor: JSONObject) {
        val catalog = load(context)
        check(item in catalog.bielik && catalog.models.none { it.parts.first().hash == item.hash })
        val root = JSONObject(export(context))
        val old = root.getJSONArray("models")
        val models = org.json.JSONArray().put(descriptor)
        for (i in 0 until old.length()) models.put(old.getJSONObject(i))
        replace(context, root.put("models", models).toString())
    }

    @Synchronized fun replace(context: Context, raw: String?) {
        val next = raw?.let { parse(it) } ?: defaults
        val active = activeQwen(context)
        if (active != null && next.models.none { it.key == active.key && it.parts == active.parts }) {
            check(context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE).edit().remove("checked").commit())
        }
        check(prefs(context).edit().putString("json", raw).apply {
            if (raw == null) remove("translate")
        }.commit())
        current = next
    }
}

@Composable
internal fun CatalogControls(context: Context, changed: () -> Unit) {
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(ModelJson.translating(context)) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun perform(action: () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                enabled = ModelJson.translating(context)
                changed()
                status = "Gotowe • pakiety: " + qwenPacks.size
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = "Operacja nie powiodła się. Sprawdź dostęp i format JSON (do 512 KiB)." }
            finally { busy = false }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) perform {
            val raw = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                val buffer = ByteArray(524289)
                var n = 0
                while (n < buffer.size) {
                    val count = input.read(buffer, n, buffer.size - n)
                    if (count < 0) break
                    require(count > 0)
                    n += count
                }
                require(n < buffer.size)
                String(buffer, 0, n, Charsets.UTF_8)
            }
            ModelJson.replace(context, raw)
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) perform {
            val bytes = ModelJson.export(context).toByteArray()
            requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        }
    }
    var showBielik by remember { mutableStateOf(false) }
    val choices = ModelJson.load(context).bielik
    if (choices.isNotEmpty()) {
        OutlinedButton(onClick = { showBielik = !showBielik }) {
            Text("Bielik • dodatkowe wersje GGUF " + if (showBielik) "−" else "+")
        }
        if (showBielik) {
            Text("Dodaj wariant do listy „Modele lokalne”. Pobranie wag uruchomisz osobno. Przy małej ilości RAM użyj „Pokaż wszystkie modele”.")
            choices.forEach { item ->
                val added = qwenPacks.any { it.parts.first().hash == item.hash }
                TextButton(enabled = !busy && !added, onClick = {
                    perform { ModelJson.registerBielik(context, item, item.resolve()) }
                }) { Text((if (added) "Dodano • " else "Dodaj • ") + item.title + " • ok. " + item.mb + " MB") }
            }
        }
    }
    Text("Katalog LLM • kolejność według szacowanej jakości odpowiedzi PL lub EN, bez pomiarów. Importuj tylko zaufane pliki. Import zmienia listy. Tłumaczenie włączasz osobno.")
    TextButton(enabled = !busy, onClick = { save.launch("llm-models.json") }) { Text("Eksportuj JSON") }
    TextButton(enabled = !busy, onClick = { open.launch(arrayOf("*/*")) }) { Text("Importuj JSON") }
    TextButton(enabled = !busy, onClick = { perform { ModelJson.replace(context, null) } }) { Text("Przywróć katalog aplikacji") }
    Text("ML Kit • domyślnie wyłączone • pytanie i kontekst PL → EN → lokalny Qwen → PL. Pierwsze użycie wymaga pobrania języków przez Wi-Fi. Tłumaczenie może zmienić sens.")
    Switch(checked = enabled, enabled = !busy, onCheckedChange = {
        ModelJson.toggle(context, it)
        enabled = it
    })
    if (status.isNotEmpty()) Text(status)
}
