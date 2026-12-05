<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 integrated restore checkpoint

Base: fbe4fc75453f940a645130d54dff39fd84213793 (PRs #302 and #303 merged).
This package consolidates the non-overlapping restore integrity changes from PR #305 after #303 supplied ordered journal transitions and original-attachment preflight. It retains #302 local authentication without touching entry screens.

- Strict string-only field parsing with regression tests.
- Pure merge preflight validates field names and rejects conflicting explicit profile aliases before persistent changes; existing unrelated fields remain intact.
- Full merged-profile readback equality check.
- Shared field-key validation in encrypted profile reader and writer, with an Android test proving that invalid keys cannot replace the existing encrypted file.
- Unit coverage for merge behavior, input immutability and key boundaries.

Remaining gates: CI on integrated head, multi-store transaction and recovery design, per-store independent readback, selective backup and physical-device verification. No release version or complete audit closure claimed.
