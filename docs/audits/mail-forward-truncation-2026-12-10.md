<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# MASTER-09-02 - forward preview truncation

Base: f85f1798e549686b4b4da295a3fae614ce608ea1. Preserve the truncation warning for shortened previews and drafts clipped by the existing UTF-16 limit. Do not split a surrogate pair at the clipping boundary. No transport or attachment changes.

Local Kotlin/JVM: extracted function and simple model fixtures, RED exit 1, GREEN exit 0 (10 assertions). Three JUnit tests with real project models await Android CI. No local Android build. No changes to shared roadmap.
