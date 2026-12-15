// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context

/** Independent service profiles. No network calls, session import or automatic token reuse. */
internal enum class CommunicationApiService(
    val component: DiagnosticComponent,
    val kind: CommunicationCredentialKind
) {
    MOODLE(DiagnosticComponent.MOODLE, CommunicationCredentialKind.API_TOKEN),
    JOOMLA(DiagnosticComponent.JOOMLA, CommunicationCredentialKind.API_TOKEN),
    AI(DiagnosticComponent.AI, CommunicationCredentialKind.API_KEY),
    AI_GATEWAY(DiagnosticComponent.AI, CommunicationCredentialKind.OAUTH_ACCESS_TOKEN)
}

internal fun canonicalCommunicationApiEndpoint(input: String): String =
    serviceCheckUrl(input).toString()

/** Only a configured HTTPS endpoint for the documented service contract is eligible.
 * Existing profiles remain readable; incompatible endpoints cannot be used for a probe. */
internal fun supportsCommunicationApiProbe(service: CommunicationApiService, endpoint: String): Boolean {
    val url = try { serviceCheckUrl(endpoint) } catch (_: Exception) { return false }
    val path = url.encodedPath
    return when (service) {
        CommunicationApiService.MOODLE -> path.endsWith("/webservice/rest/server.php")
        CommunicationApiService.JOOMLA -> path.endsWith("/api/index.php/v1/content/articles")
        // A provider-specific, authenticated backend is required for external AI.
        CommunicationApiService.AI, CommunicationApiService.AI_GATEWAY -> false
    }
}


/** No probe when the editor contains an unsaved endpoint or replacement secret. */
internal fun canCheckSavedCommunicationApi(
    service: CommunicationApiService,
    savedEndpoint: String?,
    editedEndpoint: String,
    hasUnsavedSecret: Boolean
): Boolean = savedEndpoint != null && !hasUnsavedSecret &&
    savedEndpoint == editedEndpoint && supportsCommunicationApiProbe(service, savedEndpoint)

internal fun requireCommunicationApiSecret(value: String): String {
    // Reject invalid input instead of repairing, trimming or truncating it.
    require(value.isNotEmpty() && value.length <= 8192 &&
        value.none { it.isWhitespace() || it.isISOControl() }) {
        "Token lub klucz API jest pusty albo zawiera niedozwolone znaki."
    }
    return value
}

/** Do not include authentication material or endpoint in implicit object logging. */
internal class CommunicationApiProfile(
    val service: CommunicationApiService,
    endpoint: String,
    secret: String
) {
    val endpoint = canonicalCommunicationApiEndpoint(endpoint)
    val secret = requireCommunicationApiSecret(secret)
    fun matchesEndpoint(candidate: String): Boolean =
        endpoint == canonicalCommunicationApiEndpoint(candidate)
    override fun toString() = "CommunicationApiProfile(redacted)"
}

/** This store uses an independent Keystore key and noBackupFilesDir.
 * It does not expose a credential to an adapter whose configured endpoint differs.
 * No token is sent by this storage layer or by the public HEAD diagnostics.
 */
internal class CommunicationApiCredentialStore(private val encrypted: EncryptedFieldMapStore) {
    companion object {
        val device = CommunicationApiCredentialStore(EncryptedFieldMapStore(
            "owd.communication.api.credentials.v1", "communication-api-credentials.enc"))
    }

    private fun load(context: Context, service: CommunicationApiService): CommunicationApiProfile? =
        encrypted.loadStrict(context)[service.name]?.let {
            require(it.getValue("kind") == service.kind.name)
            CommunicationApiProfile(service, it.getValue("endpoint"), it.getValue("secret"))
        }

    /** UI metadata only: do not populate a form with a saved secret. */
    @Synchronized
    fun savedEndpoint(context: Context, service: CommunicationApiService): String? =
        load(context, service)?.endpoint

    @Synchronized
    fun loadForEndpoint(context: Context, service: CommunicationApiService,
        endpoint: String): CommunicationApiProfile? {
        val canonical = canonicalCommunicationApiEndpoint(endpoint)
        val profile = load(context, service)?.takeIf { it.endpoint == canonical } ?: return null
        verifyCommunicationToken(service.component, service.kind, profile.secret)
        return profile
    }

    @Synchronized
    fun save(context: Context, profile: CommunicationApiProfile) {
        verifyCommunicationToken(profile.service.component, profile.service.kind, profile.secret)
        val data = encrypted.loadStrict(context).toMutableMap()
        data[profile.service.name] = mapOf("kind" to profile.service.kind.name,
            "endpoint" to profile.endpoint, "secret" to profile.secret)
        encrypted.save(context, data)
        val restored = load(context, profile.service)
        check(restored?.endpoint == profile.endpoint) { "Nie potwierdzono przypisania tokenu do usługi." }
        verifyCommunicationToken(profile.service.component, profile.service.kind,
            profile.secret, stored = restored?.secret.orEmpty())
    }

    /** Explicit removal of a single service; does not affect the other profiles. */
    @Synchronized
    fun clear(context: Context, service: CommunicationApiService) {
        val data = encrypted.loadStrict(context).toMutableMap()
        if (data.remove(service.name) != null) encrypted.save(context, data)
    }
}
