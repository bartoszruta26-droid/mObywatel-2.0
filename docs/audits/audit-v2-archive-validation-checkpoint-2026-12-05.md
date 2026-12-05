<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 archive validation and encrypted-envelope checkpoint

Base main: 0862866b5e0292908b7ab36092075f3739ce0670 (merged PR #292).
Branch: fix/audit-v2-archive-validation-20261205.
Status: partial implementation; CI and Android compatibility verification pending.

## Implemented

- Application vCard archives with unsupported or duplicate version markers fail rather than falling back to ordinary contact import.
- Version 2 field names require canonical unpadded Base64URL and valid UTF-8.
- Declared document/group schema versions, prospective group configuration, catalog and known placements are checked before persistent profile or auxiliary store writes.
- Legacy plaintext export explicitly discloses sensitive-data exposure; transient export snapshot is released on completion and cancellation.
- New standalone encrypted archive codec and regression tests (not yet used by UI or import/export workflow).

## Encrypted envelope v1

The binary header is 33 bytes: ASCII OWDB, version byte 1, random 16-byte salt, random 12-byte GCM nonce. It is authenticated as AAD. Payload uses AES-256-GCM with a 128-bit tag; PBKDF2-HMAC-SHA256 with 600,000 iterations derives a 256-bit key. Fixed version parameters prevent attacker-controlled KDF work factors. The plaintext limit is 64 MiB, which is intentionally lower than the legacy vCard limit; streaming and larger-archive support need independent engineering and memory tests. No data migration is activated in this patch.

## Verification and release

- PR #292 merged and main verified at 0862866; Android prototype build 47483440995 successful. Main GUI 47483440982 was still in progress when last read.
- PR #293: original GUI compile failure at DocumentsScreenTest.kt:69 repaired by explicit PdfDocument.close() (f1858c32e062be3506098400ee01d02e5990a9e4); new build succeeded, GUI pending.
- Archive code and tests were read back after each write. No claim that new crypto/unit/instrumentation tests passed until exact-head CI is observed.
- No new APK from this archive branch is released; the codec remains isolated until Android API 26+ provider checks, UI secret handling, memory limits, migration and restoration tests pass.
- Remaining G-08: explicit password UX and encrypted SAF import/export, legacy import policy, comprehensive store validation, rollback/journal, key lifecycle, selective export and migration. Existing multi-store import is still not atomic.
