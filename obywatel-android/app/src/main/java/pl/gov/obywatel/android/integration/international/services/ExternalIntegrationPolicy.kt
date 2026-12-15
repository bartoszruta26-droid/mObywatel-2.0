// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

internal enum class ExternalService(val documentation: String, val requiresInstitutionalAccess: Boolean) {
    INJI("https://docs.inji.io/", false),
    GENIE("https://genie-ai-7e342b.opensource.unicc.org/", false),
    GOVSTACK("https://specs.govstack.global/", false),
    WHO_GDHCN("https://www.who.int/initiatives/global-digital-health-certification-network", true),
    UN_DIGITAL_ID("https://www.unicc.org/un-digital-id/", true)
}

internal enum class ExternalDataKind { SYNTHETIC, PUBLIC, PERSONAL, HEALTH, CREDENTIAL, SECRET }
internal enum class IntegrationDecision { DISABLED, RESTRICTED, CONSENT_REQUIRED, DATA_NOT_ALLOWED, CONTRACT_NOT_READY, SANDBOX_ONLY }

/** Policy for first-stage integration development, not an authorization or trust verifier.
 * This module performs no network calls. It never grants production access.
 */
internal data class SandboxRequest(
    val service: ExternalService,
    val enabled: Boolean = false,
    val explicitConsent: Boolean = false,
    val reviewedContract: Boolean = false,
    val dataKind: ExternalDataKind = ExternalDataKind.SYNTHETIC
)

internal object ExternalIntegrationPolicy {
    fun evaluate(request: SandboxRequest): IntegrationDecision = when {
        request.service.requiresInstitutionalAccess -> IntegrationDecision.RESTRICTED
        !request.enabled -> IntegrationDecision.DISABLED
        request.dataKind !in setOf(ExternalDataKind.SYNTHETIC, ExternalDataKind.PUBLIC) ->
            IntegrationDecision.DATA_NOT_ALLOWED
        !request.explicitConsent -> IntegrationDecision.CONSENT_REQUIRED
        !request.reviewedContract -> IntegrationDecision.CONTRACT_NOT_READY
        else -> IntegrationDecision.SANDBOX_ONLY
    }
}
