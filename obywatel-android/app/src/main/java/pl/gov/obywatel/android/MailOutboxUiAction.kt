// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal enum class MailOutboxUiAction { SEND, REQUEUE, CANCEL }

/** Never offer submission of a copy whose preview or account binding is unavailable. */
internal fun mailOutboxUiActions(record: MailOutboxRecord, currentBinding: String?,
    previewAvailable: Boolean): List<MailOutboxUiAction> {
    if (record.revision == Long.MAX_VALUE) return emptyList()
    val actions = mutableListOf<MailOutboxUiAction>()
    val canSubmit = previewAvailable && currentBinding == record.binding
    if (record.state == MailOutboxState.QUEUED && canSubmit && record.revision <= Long.MAX_VALUE - 2)
        actions.add(MailOutboxUiAction.SEND)
    if (record.state == MailOutboxState.RETRYABLE && canSubmit && record.revision <= Long.MAX_VALUE - 3)
        actions.add(MailOutboxUiAction.REQUEUE)
    if (mailOutboxUserActionTarget(record, currentBinding ?: record.binding, MailOutboxUserAction.CANCEL) != null)
        actions.add(MailOutboxUiAction.CANCEL)
    return actions
}
