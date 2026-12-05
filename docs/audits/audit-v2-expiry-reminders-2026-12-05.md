<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-07 local document date reminders

Base main: 7242e896921c3139074e09c1a374ced0b0f51dde.
Branch: fix/audit-v2-expiry-reminders-20261205.

Implemented explicit profile-field expiry planner, deterministic 90/30/7/1-day windows with catch-up, bounded per-date deduplication tokens, opt-in local periodic WorkManager job, Android 13 notification permission, generic notification content hidden on lock screen, and accessible in-app date list. Corrected More menu navigation so Notifications opens its own screen rather than Help. No reminders are enabled by default; no network, document values, names or dates are sent in notification payloads. A date is not verified legal validity. A periodic worker does not guarantee exact delivery times.

Tests cover calendar boundary cases, delayed scheduling, deduplication, malformed/generic values, screen disclosure and navigation. Exact-head CI and device tests for permission denial/revocation, channel blocking, battery restrictions, reboot, clock changes and notification delivery remain pending. Only explicitly mapped profile fields are covered; dates in separate auxiliary stores and selective per-document opt-in remain open. No automatic authorization, issuer verification, or data migration is introduced.
