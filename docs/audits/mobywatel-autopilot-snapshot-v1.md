<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Android–AutoPilot communication snapshot v1

The snapshot is read-only and user-mediated. The Android AssistantHandoffPanel prepares a preview and exposes a separate share action. The receiver is selected by the user. It does not open a background connection, issue commands, change application permissions or assert remote receipt.

## Wire contract

- One UTF-8 JSON object, schemaVersion integer 1, kind `mobywatel.communication.snapshot`, source `ANDROID_LOCAL_UNVERIFIED`, level from OFF/ERROR/DEBUG/VERBOSE, and components array.
- Exactly eight components in this order: MAIL, NEXTCLOUD, CARDDAV, TOR, AI, MOODLE, JOOMLA, CHATGPT.
- Each component contains only component, eventCount, errorCount and lastError (a DiagnosticError enum name or null).
- Counts are nonnegative integers; errorCount <= eventCount <= 1000 and sum(eventCount) <= 1000. lastError is null if errorCount is zero. Counts describe only the retained process-local buffer, not total historical events.
- Receiver limit: 4096 UTF-8 bytes. Reject extra fields, duplicate keys, invalid types, unknown versions and inconsistent counts.
- No account names, addresses, tokens, cookies, passwords, request/response contents, raw event metadata, device identifiers or patient data.

The matching private AutoPilot package version 0.43.3-6.17 contains the skill mobywatel-communication-diagnostics with a fixed schema and synthetic example. A valid snapshot is classified SNAPSHOT_RECEIVED_UNVERIFIED. It is not a permission grant, authenticated device observation, command, or independent execution receipt. Existing manual assistant.request/assistant.reply exchange remains separate.

## Acceptance

- Verify snapshot field set and aggregate counts using the Android JVM tests.
- Verify plugin manifest preservation and validation of synthetic valid and invalid snapshots.
- Require fresh Android CI, a user-initiated test on a device and independent observation of a host response before describing end-to-end handoff as verified.
- A direct connection remains a separate integration requiring a real supported transport and explicit authorization. Do not expose a listener, copy secrets or add device-control commands as a fallback.
