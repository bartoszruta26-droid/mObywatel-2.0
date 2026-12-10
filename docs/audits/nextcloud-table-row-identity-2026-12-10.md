<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Nextcloud Tables - row identity consistency

Base: acc654c2c8767fb95aa2ac5430861a15059e288a. The row decoder previously accepted duplicate and non-positive row IDs, and silently overwrote duplicate cell column IDs. Reject these malformed pages before the result reaches the UI. Column IDs may recur across different rows, not within the same row. Valid values, limits and empty pages are unchanged. No write operation or server API changes.

Local Kotlin/JVM on extracted original and modified rows function using synthetic JSON object fixtures: RED (duplicate row accepted), GREEN 8 assertions. This is not an Android JSON parser run. Two new instrumentation tests use actual JSON strings; full CI required. No overlapping NextcloudIntegration.kt changes in open #412/#413.

Superpowers TDD; AutoPilot isolated branch. Existing UI work is not modified.
