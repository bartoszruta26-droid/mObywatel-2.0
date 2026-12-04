# Bridge wire v1 — local read-only contract

This is a protocol prototype, not an installed service, authorization mechanism or verified remote connection. The only commands are health and capabilities, both with empty arguments. A successful result identifies the response kind; it does not advertise actual hardware, invoke a browser or prove an execution. The caller must independently verify authenticated transport and state. No secrets, documents, cookies or arbitrary payloads are accepted.

- Exactly the required fields, UTF-8 JSON, maximum 4096 bytes for a single message; reject duplicate keys and unknown fields. No silent type coercion, floating timestamp, trailing JSON or extension field.
- IDs: ASCII 1–64 chars, first alphanumeric, remaining alphanumeric, underscore or hyphen.
- Time: non-negative integer milliseconds, at most 2^53−1; issuedAtMs <= observed time < expiresAtMs, TTL <= 60 seconds. Receipt completion must lie within the request interval and not in the future at verification.
- Receipt must match protocolVersion, requestId, sessionId, operationKey, target and command. Error receipt does not imply success.
- JSON Schema checks shape, not relative times, authorization, duplicate JSON keys or replay. Application validators are mandatory. Fixtures contain only fictitious identifiers and synthetic time.
- AB-03–06 security gates and AB-08/22 actual transport remain open. No default endpoint, server, background listener or permission grant.

Canonical fixture names and expectations must remain synchronized in github-autopilot; compare the exact bytes when importing.

## Local manifest (static metadata)
`bridge-v1.local-manifest.json` declares only the fixed LOCAL_MODEL profile, transport NONE and two MODEL_ONLY operations. It is not a discovery result, authorization, remote capability or proof of execution. A device, endpoint, live transport, unknown operation or additional field is rejected. `bridge-v1.manifest-fixtures.json` preserves 12 shared cases; wire decoder and application validator are both required. Active response verification uses the separate live receipt helper; historical correlation remains available for audit.

## Local consent and trust boundary
The in-memory consent registry and serialized session model demonstrate selected scope, revocation, replay and clock rules only. See [trust boundary](TRUST_BOUNDARY.md) for design gates. No production authorization or durable security is claimed.

## Local persistent replay reservation prototype (AB-05/10)
The standalone Kotlin key helper and SQLite ledger are intended for synthetic local-model identifiers only. The ledger contains one scoped SHA-256 digest per reserved operation; hashing is not anonymity or authentication. A reservation is not a receipt, permission, persisted consent or proof of execution. Initialization is explicit for a deliberately new empty fixture. Reopening an existing initialized database does not permit the same key to be reserved again. A full, unavailable, closed, missing-schema or invalid-input store never authorizes an operation. There is no eviction, automatic recreation, recovery, remote endpoint or production wiring. The instrumented tests use ephemeral private cache files, never existing user stores. Production durable authority, lifecycle and recovery remain separate acceptance gates. The focused CI workflow runs six Android instrumented tests; check the actual run before asserting success.

## Shared local replay key vectors
`replay-v1.fixtures.json` contains 10 synthetic test vectors (six valid and four rejected). Both Kotlin and Python derive a SHA-256 digest using the same scoped ASCII domain and identifier grammar. Local standalone checks passed 10/10 vectors per language; the Python probe also rejected 15 non-string inputs. This is a deterministic local reservation identifier, not authentication, anonymization, a receipt or a transport protocol. No real device identifiers or grants are exchanged. The AutoPilot copy must preserve the identical fixture bytes.

## Aggregate diagnostic panel (AB-18)
The local session model can now expose an immutable aggregate status: OPEN/CLOSED, active confirmations, occupied slots and inactive slots. Expired and revoked confirmations are inactive; closed status has zero counts. Observing an invalid or regressed clock closes the model just as handling a request would. The fixed profile LOCAL_MODEL and transport NONE are not a device discovery or a health check. No identity, individual grant, request or receipt is exposed by this status. The debug-only `BridgeLocalDiagnosticPanel` is a test-harness component, not a released screen or exported Android activity. Refresh updates the aggregate counts; stop closes the exclusively owned model, including its confirmations. Detaching the panel closes it; an unavailable clock fails closed. No UI action creates a grant or authorizes a remote command. The focused emulator workflow runs both replay-ledger and diagnostic-panel test classes. Confirm the exact run before claiming success. Production pairing, consent UI, lifecycle, authorized transport and receipt verification remain separate gates.

### Shared aggregate local status examples
The identical `local-status-v1.fixtures.json` contains 18 synthetic cases: six accepted aggregate states and twelve rejected observations. Android compares the six accepted examples against its native status type (it does not import a wire status). AutoPilot validates all 18 plus six invalid input types, and its result vocabulary is restricted to UNVERIFIED, LOCAL_OPEN and LOCAL_CLOSED. The local Python standalone test passed three methods. No example is a live connection, grant, receipt, dispatch instruction, or production API. The AutoPilot fixture must be byte-identical.
