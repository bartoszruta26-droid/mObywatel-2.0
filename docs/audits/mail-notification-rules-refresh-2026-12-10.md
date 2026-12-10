<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 - background mail notifications

Base: acc654c2c8767fb95aa2ac5430861a15059e288a. Previously the worker normalized and split the same rules for each eligible sender; blank rules still parsed the sender. After synchronization it rechecked enabled but matched using stale pre-sync rules. Prepare a matcher once, skip address parsing for empty rules, use current preferences after sync and check cancellation before notification. Exact address/domain matching, scheduling, private notification content and account namespace are unchanged.

Local Kotlin/JVM on extracted matcher and simple parser fixture: RED (empty rules caused unnecessary parsing), GREEN 8 assertions. Two JUnit tests use the real parser and require CI. No local Android test of a concurrent preference change; no measured latency claim. Context7 Kotlin sequences; Superpowers TDD. Separate branch.
