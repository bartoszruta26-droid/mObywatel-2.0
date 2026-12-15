// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

internal sealed interface LocalSandboxOutcome {
    data class Refused(val decision: IntegrationDecision) : LocalSandboxOutcome
    data class Answer(val preview: SyntheticAnswerPreview) : LocalSandboxOutcome
    data class Catalogue(val preview: SandboxServiceCatalog) : LocalSandboxOutcome
    object NotImplemented : LocalSandboxOutcome
    object InvalidFixture : LocalSandboxOutcome
}

/** Only bundled, explicitly synthetic fixtures. No user-provided documents, networking or credentials. */
internal object IntegrationSandboxExamples {
    private const val GENIE_FIXTURE = """{"fixtureVersion":1,"synthetic":true,"text":"Przykładowa odpowiedź lokalna — nie odpowiedź usługi GENIE.AI.","sources":[{"label":"Próbka testowa","reference":"fixture:genie:1"}]}"""
    private const val GOVSTACK_FIXTURE = """{"fixtureVersion":1,"synthetic":true,"services":[{"id":"demo-catalogue","title":"Przykładowy katalog","description":"Dane syntetyczne. Nie jest to usługa urzędowa."}]}"""
    fun run(service: ExternalService, enabled: Boolean, consent: Boolean): LocalSandboxOutcome {
        val request = SandboxRequest(service, enabled = enabled, explicitConsent = consent,
            reviewedContract = true, dataKind = ExternalDataKind.SYNTHETIC)
        val decision = ExternalIntegrationPolicy.evaluate(request)
        if (decision != IntegrationDecision.SANDBOX_ONLY) return LocalSandboxOutcome.Refused(decision)
        return when (service) {
            ExternalService.GENIE -> GenieResponsePreview.decode(GENIE_FIXTURE, request)?.let { LocalSandboxOutcome.Answer(it) } ?: LocalSandboxOutcome.InvalidFixture
            ExternalService.GOVSTACK -> GovStackCatalogPreview.decode(GOVSTACK_FIXTURE, request)?.let { LocalSandboxOutcome.Catalogue(it) } ?: LocalSandboxOutcome.InvalidFixture
            else -> LocalSandboxOutcome.NotImplemented
        }
    }
}
