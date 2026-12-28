// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal fun catalogNames(service: CommunicationApiService, raw: String): List<String> {
    val articles = service == CommunicationApiService.JOOMLA
    require(articles || service == CommunicationApiService.MOODLE)
    val rows = if (articles) JSONObject(raw).getJSONArray("data") else JSONArray(raw)
    require(rows.length() <= 5000)
    return List(rows.length()) { i ->
        val item = rows.getJSONObject(i)
        (if (articles) item.getJSONObject("attributes").getString("title")
            else item.getString("fullname")).take(320)
    }
}

private val catalogClient = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
    .retryOnConnectionFailure(false).callTimeout(35, TimeUnit.SECONDS).build()

private fun readCatalog(request: Request): String = catalogClient.newCall(request).execute().use {
    check(it.isSuccessful)
    val source = requireNotNull(it.body).source()
    check(!source.request(4_194_305L))
    source.readUtf8()
}

internal fun catalogRequest(profile: CommunicationApiProfile, uid: Long = 0L, offset: Int = 0): Request {
    require(supportsCommunicationApiProbe(profile.service, profile.endpoint))
    val request = buildCommunicationApiProbeRequest(profile)
    return when (profile.service) {
        CommunicationApiService.JOOMLA -> request.newBuilder().url(request.url.newBuilder()
            .setQueryParameter("list[limit]", "50").setQueryParameter("list[start]", offset.toString())
            .build()).build()
        CommunicationApiService.MOODLE -> {
            require(uid > 0L)
            request.newBuilder().post(FormBody.Builder().add("wstoken", profile.secret)
                .add("wsfunction", "core_enrol_get_users_courses").add("userid", uid.toString())
                .add("moodlewsrestformat", "json").build()).build()
        }
        else -> error("Unsupported catalog")
    }
}

private suspend fun fetchTitles(context: Context, store: CommunicationApiCredentialStore,
                                service: CommunicationApiService, endpoint: String): List<String> {
    val profile = requireNotNull(store.loadForEndpoint(context, service, endpoint))
    fun verifyAccount() = check(store.loadForEndpoint(context, service, endpoint)?.secret == profile.secret)
    val titles = mutableListOf<String>()
    if (service == CommunicationApiService.MOODLE) {
        val uid = JSONObject(readCatalog(buildCommunicationApiProbeRequest(profile))).getLong("userid")
        currentCoroutineContext().ensureActive()
        verifyAccount()
        titles.addAll(catalogNames(service, readCatalog(catalogRequest(profile, uid))))
    } else {
        val pages = hashSetOf<String>()
        while (titles.size < 500) {
            currentCoroutineContext().ensureActive()
            verifyAccount()
            val raw = readCatalog(catalogRequest(profile, offset = titles.size))
            val page = catalogNames(service, raw)
            if (page.isEmpty()) break
            val result = JSONObject(raw)
            val first = result.getJSONArray("data").getJSONObject(0).getString("id")
            if (!pages.add(first)) break
            titles.addAll(page.take(500 - titles.size))
            if (result.optJSONObject("links")?.optString("next").isNullOrBlank() && page.size < 50) break
        }
    }
    verifyAccount()
    return titles
}

@Composable
internal fun CatalogSyncPanel(service: CommunicationApiService, store: CommunicationApiCredentialStore,
                              endpoint: String, enabled: Boolean) {
    val app = LocalContext.current.applicationContext
    val tasks = backgroundTasks()
    val state = tasks.catalogs.getOrPut(service.name) { BackgroundCatalog() }
    val articles = service == CommunicationApiService.JOOMLA
    var limit by remember(endpoint) { mutableIntStateOf(20) }
    OutlinedButton(enabled = enabled && state.job == null, onClick = {
        state.start(tasks.scope) { fetchTitles(app, store, service, endpoint) }
    }) { Text(if (articles) "Synchronizuj artykuły w tle" else "Synchronizuj moje kursy w tle") }
    if (articles) Text("Lista do 500 tytułów artykułów. Odświeżanie tylko do odczytu.")
    if (state.job != null) TextButton(onClick = { state.job?.cancel() }) { Text("Przerwij synchronizację") }
    if (state.status.isNotEmpty()) Text(state.status)
    state.titles.take(limit).forEach { Text("• $it") }
    if (limit < state.titles.size) TextButton(onClick = { limit += 20 }) { Text("Pokaż więcej") }
}
