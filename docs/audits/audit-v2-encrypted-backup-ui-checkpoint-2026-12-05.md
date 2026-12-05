<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 encrypted backup integration

Base main: 1b5922ef15c09b3931edf34a1911644c69dffb8e.
Branch: fix/audit-v2-encrypted-backup-ui-20261205.

## Implemented

- Full-profile export now requests a confirmed password and writes an authenticated OWDB v1 envelope to a SAF destination; no plaintext full-profile export is offered by this path. Ordinary contact vCard sharing is unchanged.
- Encrypted imports are detected by the OWDB family prefix, bounded to the envelope limit, and authenticated before displaying the existing import confirmation. Legacy vCard imports remain available.
- Password dialogs use non-saveable state, masked input, explicit secure windows, a length limit and best-effort clearing of temporary char arrays. Immutable strings and internal provider buffers cannot be guaranteed to be erased.
- Export checks exact round-trip payload values before encryption and verifies the saved ciphertext byte-for-byte before reporting success.
- Strict profile reads avoid silently exporting an empty profile after a decryption failure.
- vCard folding respects supplementary Unicode characters and UTF-8 byte boundaries; unfolding no longer repeatedly concatenates the full preceding logical line.
- Added JVM regression tests for encrypted import/export, password failure, unknown format versions, bounded reads, legacy input, large folded fields and Unicode.

## Remaining work

- CI, Android API 26+ provider compatibility, actual SAF and emulator UI tests must pass before merge.
- The encrypted payload limit is 64 MiB. Encoding and decoding still use in-memory buffers; measure peak RAM and address large archives with a separately versioned streaming format.
- Existing multi-store restore is still non-atomic: comprehensive validation, recovery journal and rollback remain open. SAF providers do not guarantee atomic replacement; keep previous backup until the new backup has been independently verified.
- Selective backup, complete inventory of auxiliary stores, non-exportable key reactivation and physical-device migration remain open.
- No change to applicationId, signing key, ordinary contact sharing or official issuer trust status.
- Latest tested main at branch creation was 1b5922e, with successful build and GUI validation and public debug-latest asset. This branch is not included in that APK.
