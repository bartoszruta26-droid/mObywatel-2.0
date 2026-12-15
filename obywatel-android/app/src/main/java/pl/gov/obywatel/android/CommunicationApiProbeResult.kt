// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONObject

/** Classifications contain no server payload, endpoint, account identifier or credential. */
internal enum class CommunicationApiProbeResult(val error: DiagnosticError?) {
    SERVICE_RESPONSE(null),
    CREDENTIAL_REJECTED(DiagnosticError.AUTHENTICATION),
    PERMISSION_DENIED(DiagnosticError.PERMISSION),
    RATE_LIMITED(DiagnosticError.RATE_LIMIT),
    REDIRECT_BLOCKED(DiagnosticError.PROTOCOL),
    ENDPOINT_UNAVAILABLE(DiagnosticError.SERVICE_UNAVAILABLE),
    SERVER_ERROR(DiagnosticError.SERVER),
    UNEXPECTED_RESPONSE(DiagnosticError.PROTOCOL);

    fun userMessage(): String = when (this) {
        SERVICE_RESPONSE -> "Otrzymano oczekiwaną odpowiedź API. Zakres dostępu może być ograniczony."
        CREDENTIAL_REJECTED -> "Serwer odrzucił uwierzytelnianie."
        PERMISSION_DENIED -> "Serwer odmówił uprawnień do tej operacji."
        RATE_LIMITED -> "Serwer ograniczył liczbę żądań. Nie ponowiono próby."
        REDIRECT_BLOCKED -> "Serwer przekierowuje żądanie. Nie przekazano danych dalej."
        ENDPOINT_UNAVAILABLE -> "Wskazany interfejs API jest niedostępny."
        SERVER_ERROR -> "Serwer zgłosił błąd."
        UNEXPECTED_RESPONSE -> "Nie otrzymano oczekiwanej odpowiedzi API."
    }
}

internal fun classifyCommunicationApiHttp(status: Int): CommunicationApiProbeResult? = when (status) {
    in 200..299 -> null
    in 300..399 -> CommunicationApiProbeResult.REDIRECT_BLOCKED
    401 -> CommunicationApiProbeResult.CREDENTIAL_REJECTED
    403 -> CommunicationApiProbeResult.PERMISSION_DENIED
    404, 405 -> CommunicationApiProbeResult.ENDPOINT_UNAVAILABLE
    429 -> CommunicationApiProbeResult.RATE_LIMITED
    in 500..599 -> CommunicationApiProbeResult.SERVER_ERROR
    else -> CommunicationApiProbeResult.UNEXPECTED_RESPONSE
}

/** Moodle may return an application exception with HTTP 200.
 * Use only fixed allowlisted error identifiers; discard all text and user data. */
internal fun classifyMoodleApiPayload(payload: JSONObject): CommunicationApiProbeResult {
    if (payload.has("exception") || payload.has("errorcode")) {
        return when (payload.optString("errorcode")) {
            "invalidtoken" -> CommunicationApiProbeResult.CREDENTIAL_REJECTED
            "accessexception", "nopermissions", "webservice_access_exception" ->
                CommunicationApiProbeResult.PERMISSION_DENIED
            else -> CommunicationApiProbeResult.UNEXPECTED_RESPONSE
        }
    }
    return if (payload.optLong("userid", 0) > 0 && payload.optJSONArray("functions") != null)
        CommunicationApiProbeResult.SERVICE_RESPONSE
    else CommunicationApiProbeResult.UNEXPECTED_RESPONSE
}

internal fun classifyJoomlaApiPayload(payload: JSONObject): CommunicationApiProbeResult =
    if (!payload.has("errors") && payload.optJSONArray("data") != null && !payload.has("exception"))
        CommunicationApiProbeResult.SERVICE_RESPONSE
    else CommunicationApiProbeResult.UNEXPECTED_RESPONSE
