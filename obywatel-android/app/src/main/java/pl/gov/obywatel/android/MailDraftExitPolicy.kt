// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal enum class MailDraftExitAction { BLOCK, EXIT, CONFIRM }
internal fun mailDraftExitAction(busy: Boolean, loading: Boolean, hasUnsavedChanges: Boolean): MailDraftExitAction = when {
    busy || loading -> MailDraftExitAction.BLOCK
    hasUnsavedChanges -> MailDraftExitAction.CONFIRM
    else -> MailDraftExitAction.EXIT
}
