// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.CancellationException

private const val MAX_API_PROBE_BYTES = 256L * 1024L

/** One actual HTTP exchange per user-confirmed diagnostic operation.
 * Client configuration disables ordinary retries; this also blocks internal HTTP follow-ups. */
internal class CommunicationSingleExchangeGate {
    private val used = java.util.concurrent.atomic.AtomicBoolean(false)
    fun acquire() {
        if (!used.compareAndSet(false, true)) throw java.io.IOException("Dodatkowe żądanie diagnostyczne zablokowane.")
    }
}

/** Only a single, user-initiated read-only service operation. No discovery, redirects
 * or automatic retry; no account data or response body leaves this adapter. */
internal fun buildCommunicationApiProbeRequest(profile: CommunicationApiProfile): Request {
    require(supportsCommunicationApiProbe(profile.service, profile.endpoint)) {
        "Nieobsługiwany adres interfejsu API."
    }
    val endpoint = serviceCheckUrl(profile.endpoint)
    val builder = Request.Builder().url(endpoint).header("Cache-Control", "no-store")
    return when (profile.service) {
        CommunicationApiService.MOODLE -> builder
            .header("Accept", "application/json")
            .post(FormBody.Builder().add("wstoken", profile.secret)
                .add("wsfunction", "core_webservice_get_site_info")
                .add("moodlewsrestformat", "json").build()).build()
        CommunicationApiService.JOOMLA -> {
            require(profile.secret.all { it in '!'..'~' }) { "Nieprawidłowy format tokenu HTTP." }
            builder.url(endpoint.newBuilder().addQueryParameter("list[limit]", "1").build())
                .header("Accept", "application/vnd.api+json")
                .header("X-Joomla-Token", profile.secret).get().build()
        }
        CommunicationApiService.AI, CommunicationApiService.AI_GATEWAY -> error("Wymagany jest odrębny adapter dostawcy AI.")
    }
}

internal fun checkSavedCommunicationApi(
    context: Context,
    service: CommunicationApiService,
    endpoint: String,
    store: CommunicationApiCredentialStore = CommunicationApiCredentialStore.device,
    log: DiagnosticBuffer = AppDiagnostics.log
): CommunicationApiProbeResult {
    val operation = DiagnosticOperationIds.next()
    val started = System.nanoTime()
    fun record(outcome: DiagnosticOutcome, level: DiagnosticLevel, error: DiagnosticError? = null) {
        log.record(level, service.component, DiagnosticProtocol.HTTPS, DiagnosticStage.API_RESPONSE,
            outcome, elapsedMillis = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0),
            error = error, operationId = operation,
            credentialAuthScope = CommunicationAuthScope.APP_MANAGED_TOKEN)
    }
    record(DiagnosticOutcome.START, DiagnosticLevel.VERBOSE)
    try {
        require(supportsCommunicationApiProbe(service, endpoint)) { "Nieobsługiwany adres API." }
        val profile = requireNotNull(store.loadForEndpoint(context, service, endpoint)) {
            "Brak lokalnej konfiguracji dla tego adresu API."
        }
        val request = buildCommunicationApiProbeRequest(profile)
        val exchangeGate = CommunicationSingleExchangeGate()
        val client = OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .cookieJar(okhttp3.CookieJar.NO_COOKIES)
            .authenticator(okhttp3.Authenticator.NONE)
            .proxyAuthenticator(okhttp3.Authenticator.NONE)
            .connectTimeout(8, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .eventListenerFactory(IntegrationNetworkEvents.factory(service.component, log))
            .addNetworkInterceptor { chain ->
                exchangeGate.acquire()
                chain.proceed(chain.request())
            }
            .addInterceptor(IntegrationDiagnosticInterceptor(service.component, log,
                credentialScope = CommunicationAuthScope.APP_MANAGED_TOKEN))
            .build()
        val result = client.newCall(request).execute().use { response ->
            classifyCommunicationApiHttp(response.code) ?: run {
                val body = response.body
                if (body == null || body.contentLength() > MAX_API_PROBE_BYTES) {
                    CommunicationApiProbeResult.UNEXPECTED_RESPONSE
                } else {
                    val source = body.source()
                    if (source.request(MAX_API_PROBE_BYTES + 1L)) {
                        CommunicationApiProbeResult.UNEXPECTED_RESPONSE
                    } else {
                        val payload = try { JSONObject(source.readUtf8()) }
                        catch (_: org.json.JSONException) { null }
                        if (payload == null) CommunicationApiProbeResult.UNEXPECTED_RESPONSE
                        else when (service) {
                            CommunicationApiService.MOODLE -> classifyMoodleApiPayload(payload)
                            CommunicationApiService.JOOMLA -> classifyJoomlaApiPayload(payload)
                            CommunicationApiService.AI, CommunicationApiService.AI_GATEWAY -> CommunicationApiProbeResult.UNEXPECTED_RESPONSE
                        }
                    }
                }
            }
        }
        record(if (result.error == null) DiagnosticOutcome.OK else DiagnosticOutcome.ERROR,
            if (result.error == null) DiagnosticLevel.DEBUG else DiagnosticLevel.ERROR, result.error)
        return result
    } catch (cancelled: CancellationException) {
        record(DiagnosticOutcome.CANCELLED, DiagnosticLevel.DEBUG)
        throw cancelled
    } catch (failure: Exception) {
        record(DiagnosticOutcome.ERROR, DiagnosticLevel.ERROR, diagnosticError(failure))
        throw failure
    }
}
