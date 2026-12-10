<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 - Polish contact discovery

Base: 929a163b201c1dd8b8dcacd013c2c5e09960f7cb. Fold nine Polish letters in contact substring search, including uppercase, in both query and displayed contact fields. This also applies to recipient suggestions; the actual address, group membership, duplicate detection and delivery rules are unchanged. No server operations or identity data modifications.

Local Kotlin/JVM RED exit 1 on extracted previous matching expression; GREEN exit 0, seven assertions against new helper, exact helper blob 47a5dece3b232a4ddd0f8bd10596b25cb531e285. No local vCard or Android runtime; JUnit test with actual contact codec and suggestion integration awaits CI. Context7 Kotlin documentation. Separate branch.
