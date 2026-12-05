<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Local entry credential — checkpoint (2026-12-05)

Base: 85824cdb3714c0f264c3e6e14002a9607792b08b.

- Restore neutral welcome text and a functional local login action without capturing passwords in the app.
- If Android reports a configured screen lock, request its own device credential confirmation UI. Only a pending successful response while on the login screen unlocks the session.
- Cancelled, stale and unsolicited results are not accepted. The session is not restored from a saved instance-state bundle.
- If no device lock is configured, explicitly disclose the existing unauthenticated local path and offer Android security settings. A failure to inspect the lock or start confirmation does not silently unlock.
- Keep truthful issuer identification. Do not copy government login credentials, grant claims, or hard-coded official build numbers.
- Unit regression exercises all eight response-state combinations; UI instrumentation checks entry text and navigation.
- Pending: CI on the exact PR head, physical-device PIN/password tests, background session timeout, mandatory lock policy and biometric support. This change is not a complete authentication or authorization subsystem. Existing local storage access by an already unlocked session is unchanged.
