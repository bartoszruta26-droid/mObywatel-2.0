<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 backup and profile persistence follow-up

Base main: 7242e896921c3139074e09c1a374ced0b0f51dde, merged PR #296.
PR #296 provides password-before-picker encrypted export and authenticated import. PR #297 was developed concurrently from the same prior main. Do not merge both UI implementations. This follow-up preserves the distinct improvements from #297 and adds profile persistence protection.

## Implemented

- Linear-time vCard unfolding and UTF-8 code-point folding, with regression cases for supplementary Unicode and large fields.
- Reject whitespace-only new passwords and obviously oversized snapshots before encoding. Older envelopes remain readable.
- Clear temporary bounded-read scratch buffers, including on failure. Immutable text and internal copies are not guaranteed erased.
- Align password dialog validation with codec policy.
- Replace encrypted profile file using Android AtomicFile, serialize in-process store reads/writes, and verify persisted ciphertext.
- Existing encrypted profiles require their existing AndroidKeyStore key; a read or overwrite must not silently create a replacement key.
- Isolated Android instrumentation test verifies prior profile remains readable after an interrupted replacement.

## Pending gates

Exact-head JVM and Android CI, physical device/API 26 compatibility, memory measurements and real SAF flows. AtomicFile protects only this profile file, not a transaction spanning the auxiliary stores. Comprehensive restore preflight, rollback/recovery journal, selective export and external key/attachment lifecycle are still pending. No new release number or applicationId change.

The verified previous main artifact 15918427812 has ZIP digest 54e44bed9056aa7d14569596147520fb5b1a6a8673784adb1b48eccfa6b72e06 and extracted APK digest 278963bce44568bad5baa75629f924050238175dda6e7157bf11d06847596302. Main after #296 requires its own CI and artifact. Do not mislabel prior binaries as new builds.
