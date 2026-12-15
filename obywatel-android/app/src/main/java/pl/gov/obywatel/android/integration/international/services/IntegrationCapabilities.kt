// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

internal enum class CapabilityAvailability { DOCUMENTATION_ONLY, OFFLINE_SANDBOX }
internal data class IntegrationCapability(
    val service: ExternalService,
    val availability: CapabilityAvailability,
    val description: String,
    val source: String
)

/** Describes current prototype capabilities, not live upstream features or entitlements. */
internal object IntegrationCapabilities {
    fun describe(service: ExternalService): IntegrationCapability {
        val availability = when (service) {
            ExternalService.GENIE, ExternalService.GOVSTACK -> CapabilityAvailability.OFFLINE_SANDBOX
            else -> CapabilityAvailability.DOCUMENTATION_ONLY
        }
        val text = when (service) {
            ExternalService.INJI -> "Dokumentacja i analiza zgodności biblioteki"
            ExternalService.GENIE -> "Testy lokalne odpowiedzi asystenta"
            ExternalService.GOVSTACK -> "Testy lokalne katalogu usług"
            ExternalService.WHO_GDHCN -> "Wymagany uprawniony uczestnik sieci"
            ExternalService.UN_DIGITAL_ID -> "Wymagane uprawnienie i oficjalna dokumentacja"
        }
        return IntegrationCapability(service, availability, text, service.documentation)
    }

    fun all(): List<IntegrationCapability> = ExternalService.values().map(::describe)
}
