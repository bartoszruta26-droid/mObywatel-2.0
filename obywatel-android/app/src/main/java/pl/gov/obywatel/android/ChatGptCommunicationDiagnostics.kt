// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.Intent
import java.util.concurrent.CancellationException

private const val CHATGPT_PACKAGE = "com.openai.chatgpt"

/** Success means Android accepted a launch request, not that ChatGPT connected or responded. */
internal fun observeChatGptAppLaunch(log: DiagnosticBuffer = AppDiagnostics.log, dispatch: () -> Boolean): Boolean {
    val observation = CommunicationObservation(DiagnosticComponent.CHATGPT,
        DiagnosticProtocol.LOCAL, DiagnosticStage.APP_LAUNCH, log)
    return try {
        val accepted = dispatch()
        if (accepted) observation.success() else observation.failure(DiagnosticError.SERVICE_UNAVAILABLE)
        accepted
    } catch (failure: Exception) {
        observation.failed(failure)
        throw failure
    }
}

internal fun launchChatGptApp(context: Context): Boolean = observeChatGptAppLaunch {
    val intent = context.packageManager.getLaunchIntentForPackage(CHATGPT_PACKAGE)
        ?: return@observeChatGptAppLaunch false
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}

/** Logs local actions only. No command, response, correlation ID, recipient or intent is recorded. */
internal fun <T> observeHandoffStage(
    stage: DiagnosticStage,
    log: DiagnosticBuffer = AppDiagnostics.log,
    block: () -> T
): T {
    require(stage in setOf(DiagnosticStage.HANDOFF_PREPARE, DiagnosticStage.SHARE_CHOOSER,
        DiagnosticStage.REPLY_VALIDATION, DiagnosticStage.WEB_LINK_DISPATCH))
    val observation = CommunicationObservation(DiagnosticComponent.CHATGPT, DiagnosticProtocol.LOCAL, stage, log)
    return try {
        val result = block()
        observation.success()
        result
    } catch (failure: Exception) {
        if (stage == DiagnosticStage.REPLY_VALIDATION && failure !is CancellationException)
            observation.failure(DiagnosticError.PROTOCOL)
        else observation.failed(failure)
        throw failure
    }
}

/** User ended the local handoff; remote receipt or cancellation is not observable. */
internal fun recordHandoffEnded(log: DiagnosticBuffer = AppDiagnostics.log, replyAccepted: Boolean = false) {
    log.record(DiagnosticLevel.DEBUG, DiagnosticComponent.CHATGPT, DiagnosticProtocol.LOCAL,
        DiagnosticStage.HANDOFF_END, if (replyAccepted) DiagnosticOutcome.OK else DiagnosticOutcome.CANCELLED)
}
