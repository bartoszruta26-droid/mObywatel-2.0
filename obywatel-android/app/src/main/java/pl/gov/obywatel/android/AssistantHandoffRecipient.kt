// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** A user-selected destination, not evidence that the remote assistant is connected. */
internal enum class AssistantHandoffRecipient(
    val label: String,
    val selectionHint: String,
    val preferChatGptShare: Boolean
) {
    CHATGPT("ChatGPT", "Wybierz rozmowę w ChatGPT.", true),
    ANDROID("Android", "Wybierz wtyczkę Android w ChatGPT i zatwierdź polecenie. Dostępność wtyczki nie jest potwierdzona.", true),
    AUTOPILOT("GitHub AutoPilot", "Wybierz GitHub AutoPilot w ChatGPT, jeżeli jest dostępny.", true),
    DOT("Julia (Dot)", "Wybierz Julię w ChatGPT, jeżeli jest dostępna. Samo udostępnienie nie wybiera Dot.", false),
    UNSPECIFIED("Asystent", "Wybierz właściwego odbiorcę samodzielnie.", false);

    companion object {
        fun fromLabel(label: String?): AssistantHandoffRecipient =
            entries.firstOrNull { it.label == label } ?: UNSPECIFIED
    }

    fun handoffText(request: AssistantHandoffRequest): String =
        "Wybrany odbiorca: " + label + ". " + selectionHint +
        " Przetwórz polecenie wyłącznie w dozwolonym zakresie. " +
        "Zwróć odpowiedź JSON z polami schemaVersion=1, kind=assistant.reply, " +
        "requestId (bez zmian) i answer (tekst). " +
        "Nie uznawaj przekazania za wykonanie zdalnej operacji.\n" + request.json()
}
