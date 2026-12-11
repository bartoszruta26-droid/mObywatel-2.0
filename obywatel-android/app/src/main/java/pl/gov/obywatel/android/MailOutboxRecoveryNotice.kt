// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException

/** Report recovery without hiding incoming mail or exposing storage exceptions. */
internal fun mailOutboxRecoveryNotice(recover: () -> Int?): String = try {
    val count = recover()
    when {
        count == null -> "Trwa inna operacja kolejki. Odśwież skrzynkę nadawczą później."
        count == 0 -> ""
        count > 0 -> "Przerwane operacje oznaczone jako wynik niepewny: $count. Nie ponawiaj bez sprawdzenia folderu Wysłane."
        else -> error("Invalid recovery count")
    }
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    "Nie można uzgodnić kolejki. Sprawdź skrzynkę nadawczą przed ponowieniem wiadomości."
}
