// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context

/**
 * Durable interruption marker, not a transaction log or rollback snapshot.
 * Contains only a static phase name; never a password, document value or path.
 */
internal object RestoreProgressJournal {
    private const val PREFS = "restore_progress_journal"
    private const val KEY = "phase"

    enum class Phase { PROFILE, AUXILIARY_STORES, PRESENTATION, VERIFICATION }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun begin(context: Context) {
        check(prefs(context).edit().putString(KEY, Phase.PROFILE.name).commit()) {
            "Nie można zapisać znacznika rozpoczęcia importu."
        }
    }

    @Synchronized
    fun mark(context: Context, phase: Phase) {
        val preferences = prefs(context)
        val previous = Phase.entries.firstOrNull { it.name == preferences.getString(KEY, null) }
        check(previous != null && phase.ordinal == previous.ordinal + 1) {
            "Nieprawidłowa kolejność etapów importu."
        }
        check(preferences.edit().putString(KEY, phase.name).commit()) {
            "Nie można zapisać znacznika etapu importu."
        }
    }

    @Synchronized
    fun complete(context: Context) {
        val preferences = prefs(context)
        check(preferences.getString(KEY, null) == Phase.VERIFICATION.name) {
            "Nie można zakończyć importu przed etapem weryfikacji."
        }
        check(preferences.edit().remove(KEY).commit()) {
            "Nie można usunąć znacznika zakończonego importu."
        }
    }

    fun warning(context: Context): String? {
        val raw = prefs(context).getString(KEY, null) ?: return null
        val phase = when (raw) {
            Phase.PROFILE.name -> "profil"
            Phase.AUXILIARY_STORES.name -> "magazyny dodatkowe"
            Phase.PRESENTATION.name -> "ustawienia prezentacji"
            Phase.VERIFICATION.name -> "sprawdzanie zapisu"
            else -> "nieustalony"
        }
        return "Poprzedni import nie ma potwierdzenia zakończenia (etap: $phase). Dane mogły zostać zapisane częściowo. Sprawdź stan aplikacji i zachowaj wcześniejszą kopię. Automatyczne cofnięcie zmian nie jest dostępne."
    }
}
