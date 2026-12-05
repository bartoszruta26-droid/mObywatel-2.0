<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# AB-03/06/08 — trust and privacy gates before a real connection

Status: design proposal; no production identity, device key, relay, live transport, exported Android component, new permission or installed service. The current Bridge is a local read-only model. Its exact v1 static manifest is LOCAL_MODEL / NONE / MODEL_ONLY. These labels must not be interpreted as device discovery.

## Assets and boundaries

| Boundary | Allowed at this stage | Not authorized |
|---|---|---|
| Local model | synthetic health/capabilities request, typed result/error, test identity and clock | personal documents, health data, credentials, actual hardware telemetry |
| Confirmation model | one explicit test-session scope, 15-minute upper bound, non-reusable session IDs within one registry lifetime | automatic grants, remote approval, inferred user consent |
| Browser | restricted public test viewer in dedicated process/profile | session cookies, authenticated portal content, file import, arbitrary JS or automation of login |
| AutoPilot source | validation, local evidence classification, prepared handoff | device access, arbitrary RPC, production dispatch |

Dedicated process and WebView data-directory suffix do not create an independent Android UID or isolate all app-private files. Do not treat them as a production security boundary for sensitive information.

## Proposed state transitions (not a wire protocol)

UNPAIRED → AWAITING_LOCAL_CONFIRMATION → AUTHORIZED_SCOPE → REVOKED or EXPIRED. Any unverified identity or invalid trust state fails closed. Revocation or disconnect must stop new operations; an ambiguous prior outcome must remain UNKNOWN pending independent readback. A new authorization requires a new session and explicit confirmation. No reuse of an old session after revocation.

Before any actual transport:
1. Establish an authorized relay identity and owner-controlled configuration. No hardcoded public endpoint or inbound listener on the phone.
2. Select a reviewed, standard authenticated transport and platform-backed key management; do not design a custom cryptographic handshake. Observe supported Android Keystore security level; never assert TEE/StrongBox from device model alone. Do not export private keys. Key possession is not user consent.
3. Present local confirmation identifying peer, requested read-only operations, expiry, data categories and cancellation. Reject mismatched scope, stale identity and requests outside the authorized window.
4. Bind requests to the authenticated session and immutable operation identity, use bounded validation and an independently verified receipt. Prevent replay and ambiguous retries; durable persistence must be separately reviewed before any operation with side effects.
5. Keep transport and browser code separate from credential/document/signing repositories. Use a typed allowlist, no generic document read, private DOM, cookies, OTP, passwords or shell. Do not pass raw personal content to remote logs, GitHub or AI.
6. Revoke authorization on explicit user action, session expiration or untrusted state. Provide visible stop and status; observe actual Android lifecycle limitations. Do not bypass OS safeguards or start an unapproved background service.

The new in-memory registry and serialized local session model demonstrate only selected scope, revocation and clock rules. An old returned grant snapshot is not a live authorization. The wrapper does not expose snapshots and serializes local handle/revoke/close calls. Its invalid/regressing observed clock closes the model; the caller must be trusted, and no restart/durable replay protection is claimed.

## Acceptance matrix

| ID | Scenario | Required evidence | Status |
|---|---|---|---|
| TB-01 | Unpaired peer | no dispatch; user-visible reason | NOT_RUN live |
| TB-02 | Different authenticated identity | deny unrelated session and receipt | NOT_RUN live |
| TB-03 | No local consent or wrong scope | denial, no operation | local model coverage; live NOT_RUN |
| TB-04 | Revocation and repeated session ID | deny prior cached result and reauthorization | local model coverage; durable NOT_RUN |
| TB-05 | Invalid/regressing clock | no reopening of expired grant | local model coverage; device NOT_RUN |
| TB-06 | Lost connection / unknown outcome | reconcile before retry, no fabricated success | NOT_RUN |
| TB-07 | Sensitive document or credential request | deny without reading underlying store | NOT_RUN live |
| TB-08 | Browser-originated instructions | untrusted content, no elevated authority | NOT_RUN live |
| TB-09 | Process restart / durable replay | no automatic regrant; verified ledger | NOT_RUN |
| TB-10 | Real authorized connection | exact peer, scope, receipt and independent readback | NOT_RUN |

Reference documentation: https://developer.android.com/privacy-and-security/keystore and https://developer.android.com/privacy-and-security/security-tips. The current prototype does not implement these production gates. AB-03/06 remain PARTIAL design; AB-08/22/35 remain blocked for live connection until an authorized transport and device evidence exist.
