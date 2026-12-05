<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# Checkpoint G-04 / G-06 — 2026-12-05

Base: main c534132959d792bdec35960c1122ce509122b79c. Independent branch from privacy PR #292 to avoid restarting its validation. No release or merge. Partial implementation.

## Delivered

- G-04: conservative origin vocabulary; fixed notices in imported file list and preview and local certificate preview; local validity is not authentication.
- G-04: designer-generated PDF gets a fixed 30-point top band on every page, rendered last, independent of user-editable footer and watermark. QR remains the existing local identifier, with explicit disclosure. Original imported files are unchanged.
- G-06: strict calendar parser, deterministic 90-day expiry classifier, unknown status for malformed or ambiguous values, no unrelated document-specific fallback in shared profile, explicit invalidity precedence.
- Tests: JVM provenance and expiry regressions; imported document list/preview instrumentation regression. All file writes read back; CI and device tests not yet verified.

## Acceptance gaps

- G-04: inventory remaining document surfaces and export paths, QR verification protocol, durable metadata migration, issuer verification, independent legal review. Fixed band does not prevent external editing or cropping of exported PDFs. Custom templates using the top 30 points require adjustment; test multi-page PDFs, font rendering and custom layouts.
- G-06: expiry dashboard and reminder integration, date localization, durable document model and migration; explicitly test shared generic status fields and all legacy document types.
- G-08: existing all-data vCard export in MainActivity uses an unencrypted textual archive; current import mutates multiple stores before all validation completes. Design a versioned authenticated encrypted archive, bounded KDF, validate before mutation and journal/rollback recovery. Do not claim G-08 complete.
- G-14/G-20: deletion, cache and key lifecycle, local diagnostics remain pending.

Before merging, require Android build, JVM tests and GUI tests. Do not mark audit items complete until all acceptance gates pass. G-01/G-02 remain excluded by the existing audit plan. 
