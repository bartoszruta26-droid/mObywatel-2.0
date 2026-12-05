<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 portable encrypted archive integration

Base main: 1b5922ef15c09b3931edf34a1911644c69dffb8e (PR #294 and #295 merged).
Branch: fix/audit-v2-encrypted-archive-ui-20261205.
Status: implemented on branch, pending exact-head CI and device acceptance.

## Changes

- New protected export writes an authenticated OWDB v1 envelope, never a plaintext full-profile vCard. The password is requested before opening the system destination picker; confirmation requires at least 12 characters. Saved ciphertext is read back with a bound and compared byte-for-byte.
- Existing legacy vCard import remains available. The file family is identified by its magic, including unsupported future versions; encrypted input cannot fall back to legacy contact decoding.
- Encrypted import authenticates the ciphertext before parsing and before showing the existing mutation confirmation. Incorrect passwords or changed payloads cannot be imported.
- SAF input is bounded (64 MiB payload plus envelope overhead for OWDB; the existing 256 MiB legacy limit). The encoded UTF-8 bytes must round-trip to the original archive fields before encryption.
- Password dialogs use non-saveable state, password keyboard and explicit secure window policy; mutable password copies are cleared. JVM/Android String and provider-internal copies cannot be guaranteed to be erased.
- Tests cover bounded input, format routing, exact field round-trip, minimum password length and Android provider round-trip/tamper rejection.

## Gates and outstanding work

- Verify JVM tests, Android instrumentation, real SAF provider behavior, process recreation and cancellation on representative devices (including API 26). Memory allocation for large archives still needs measurement and streaming implementation.
- Existing multi-store import is not atomic; authenticated encryption is not a guarantee of application-level transactional restoration. Selective export, durable recovery journal, rollback and nonexportable key lifecycle remain pending.
- No claim that all local data or external provider attachments are included. Review store inventory, skipped attachment errors and access-grant migration before G-08 is marked complete.
- APK from main 1b5922e was retrieved from Actions artifact 15918427812; its ZIP digest matches Actions metadata and APK ZIP integrity and manifest were checked. It does not contain this branch until merged and rebuilt.

Continue from the exact branch HEAD; verify CI and remaining acceptance conditions before declaring success.
