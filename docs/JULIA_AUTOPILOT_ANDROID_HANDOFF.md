<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# Julia ↔ ChatGPT / AutoPilot ↔ mObywatel
Status: HANDOFF_READY. Manual Android ACTION_SEND + correlated pasted reply, not a live API.

Request: {"schemaVersion":1,"kind":"assistant.request","requestId":"<uuid>","command":"<user-approved text>"}
Reply: {"schemaVersion":1,"kind":"assistant.reply","requestId":"<same uuid>","answer":"<text>"}
Reply is untrusted text, not an authenticated receipt. No automatic execution, login, signing, or document disclosure.

## Production integration (remaining)
1. Pair the app with an explicitly configured authenticated relay (device key in Android Keystore, revocable per-device grant).
2. Android makes outbound HTTPS requests; no public listening port or accessibility-based UI injection.
3. AutoPilot MCP tools discover, submit, poll, cancel and read verified receipts via the relay. Julia uses the same tools with scoped authorization; no assumption that installing the ChatGPT mobile app exposes its process or current conversation.
4. App-side typed actions: read non-sensitive status, open own screens, propose new private template; user approves mutations. Remote requests cannot access patient records, identity credentials, signing keys or financial actions.
5. Outbound assistant requests go to a configured authorized agent/API; this is not silent injection into a personal ChatGPT chat. Correlate request IDs and operation keys, expiration, durable queue, replay protection, cancellation and verification.
6. Acceptance: actual Android device/emulator, actual relay, authenticated Julia/AutoPilot tool call, response, denial/revocation/replay tests. Until then HANDOFF_READY.
References: https://developers.openai.com/plugins/build/mcp-server ; https://developer.android.com/develop/ui/compose/sharing/send
