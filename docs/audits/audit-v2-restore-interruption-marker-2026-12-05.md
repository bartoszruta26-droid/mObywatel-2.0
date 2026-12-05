<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 restore interruption marker and verification reporting

Base main: 661db8c3b7fbc31a8233826331eb51e9b1f1ab23 (PR #298 merged).

Persist a static phase marker before the first profile write and advance it before auxiliary stores, presentation settings and verification. Clear only when the existing restore workflow and its available read-back checks complete. If an exception or process interruption occurs after writes start, the marker survives; the settings and import confirmation show a generic warning about possible partial state. It contains no archive contents, paths, identifiers, passwords or personal values.

Removed the prior tautological verification count for auxiliary fields: the success message now distinguishes profile/placement read-back from auxiliary calls that were executed without a full independent read-back. Errors no longer display arbitrary parser messages in the restore status. Added isolated instrumentation coverage.

This is not rollback, atomic multi-store restore or automatic recovery. The journal only indicates an unconfirmed outcome. A failed operation may have changed none, some or all stores; inspection and manual recovery remain necessary. #299 separately adds structural preflight and selected binary checks. Exact-head CI is pending; do not mark G-08 complete.
