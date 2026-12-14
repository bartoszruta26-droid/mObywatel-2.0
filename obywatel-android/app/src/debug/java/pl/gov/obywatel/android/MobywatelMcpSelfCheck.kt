// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import pl.gov.obywatel.android.ai.catalog.StrictJsonObjectDecoder
import java.net.Proxy
import java.util.concurrent.TimeUnit

/** Explicit same-device read-only self-check. No configurable destinations or external requests. */
internal object MobywatelMcpSelfCheck {
    private const val MAX_RESPONSE = 8192L

    fun check(server: MobywatelMcpLocalServer): Boolean {
        val client = OkHttpClient.Builder()
            .proxy(Proxy.NO_PROXY)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .callTimeout(3, TimeUnit.SECONDS)
            .build()
        return try {
            val request = Request.Builder()
                .url(MobywatelMcpLocalServer.URL)
                .header("Authorization", "Bearer " + server.token)
                .header("Accept", "application/json, text/event-stream")
                .header("MCP-Protocol-Version", MobywatelMcpProtocol.VERSION)
                .post("""{"jsonrpc":"2.0","id":1,"method":"ping"}"""
                    .toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body
                if (response.code != 200 || body == null ||
                    body.contentType()?.subtype != "json" ||
                    body.contentLength() > MAX_RESPONSE) return false
                val source = body.source()
                if (source.request(MAX_RESPONSE + 1)) return false
                verifyPing(source.readByteArray())
            }
        } catch (_: Exception) {
            false
        } finally {
            client.connectionPool.evictAll()
            client.dispatcher.executorService.shutdown()
        }
    }

    fun verifyPing(bytes: ByteArray): Boolean = try {
        val root = StrictJsonObjectDecoder.decodeObject(bytes, MAX_RESPONSE.toInt(), "MCP self-check")
        root.keys().asSequence().toSet() == setOf("jsonrpc", "id", "result") &&
            root.opt("jsonrpc") == "2.0" && root.opt("id") == 1 &&
            root.optJSONObject("result")?.length() == 0
    } catch (_: Exception) {
        false
    }
}
