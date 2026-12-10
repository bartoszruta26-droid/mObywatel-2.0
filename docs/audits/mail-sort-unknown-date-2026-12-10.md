<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 - stable unknown mail date ordering

Base: 929a163b201c1dd8b8dcacd013c2c5e09960f7cb. Existing sort marks nonpositive dates unknown but compares their raw negative timestamps, changing the source order. Treat all unknown dates as equal for date comparison while retaining unknown-last placement and unread grouping. The default repository order, original timestamp values and positive dates are unchanged. No server operations.

Local Kotlin/JVM on exact original file blob ed105bc9c8ff4f305e914fbf0af5ee77bc148f2e with a minimal MailHeader fixture: RED exit 1, unknown dates reordered; GREEN exit 0, five assertions, exact candidate blob aa85e6bfc1849e79079768392fd8d761dbc05149. One JUnit regression test on actual project model; full Android CI pending.
