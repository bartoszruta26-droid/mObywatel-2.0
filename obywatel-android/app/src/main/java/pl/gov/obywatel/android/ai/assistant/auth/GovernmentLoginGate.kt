// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.auth

internal enum class GovernmentService { LOGIN_GOV_PL, EPUAP, MOBYWATEL, E_URZAD_SKARBOWY, EZUS, IKP, E_DORECZENIA }

/** Local UI policy. The provider owns the credentials, MFA and authenticated browser session. */
internal class GovernmentLoginGate(private val elapsedMillis: () -> Long) {
    class Attempt internal constructor(val service: GovernmentService)

    private var pending: Attempt? = null
    private var active: GovernmentService? = null
    private var lastActivity = 0L

    @Synchronized
    fun begin(service: GovernmentService): Attempt {
        lock()
        lastActivity = elapsedMillis()
        return Attempt(service).also { pending = it }
    }

    /** Called only by the trusted UI after the user confirms this service and biometrics succeeds. */
    @Synchronized
    fun confirmFromUi(attempt: Attempt): Boolean {
        if (pending !== attempt) return false
        val now = elapsedMillis()
        if (!withinWindow(now)) return false
        pending = null
        active = attempt.service
        lastActivity = now
        return true
    }

    /** Only explicit foreground user activity may renew the local inactivity window. */
    @Synchronized
    fun recordUserActivity(service: GovernmentService): Boolean {
        if (active != service) return false
        val now = elapsedMillis()
        if (!withinWindow(now)) return false
        lastActivity = now
        return true
    }

    @Synchronized
    fun isActive(service: GovernmentService): Boolean =
        active == service && withinWindow(elapsedMillis())

    @Synchronized
    fun lock() {
        pending = null
        active = null
    }

    private fun withinWindow(now: Long): Boolean {
        if (lastActivity >= 0 && now >= lastActivity && now - lastActivity < IDLE_TIMEOUT_MS) return true
        lock()
        return false
    }

    companion object {
        const val IDLE_TIMEOUT_MS = 15 * 60 * 1_000L
    }
}
