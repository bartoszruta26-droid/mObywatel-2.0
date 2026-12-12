// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable

/** Only non-personal presentation settings may enter Android saved instance state. */
internal class MailInboxViewPreferences(
    unread: Boolean = false,
    initialOrder: MailInboxOrder = MailInboxOrder.NEWEST
) {
    var unreadOnly by mutableStateOf(unread)
    var order by mutableStateOf(initialOrder)

    fun reset() {
        unreadOnly = false
        order = MailInboxOrder.NEWEST
    }
}

private val mailInboxViewSaver = listSaver<MailInboxViewPreferences, Any>(
    save = { listOf(it.unreadOnly, it.order.name) },
    restore = { values ->
        MailInboxViewPreferences(
            unread = values.getOrNull(0) as? Boolean ?: false,
            initialOrder = MailInboxOrder.entries.firstOrNull {
                it.name == values.getOrNull(1)
            } ?: MailInboxOrder.NEWEST
        )
    }
)

@Composable
internal fun rememberMailInboxViewPreferences(): MailInboxViewPreferences =
    rememberSaveable(saver = mailInboxViewSaver) { MailInboxViewPreferences() }
