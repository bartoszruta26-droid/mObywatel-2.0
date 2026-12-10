<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# ASR - consistent language-tag casing

Base: 929a163b201c1dd8b8dcacd013c2c5e09960f7cb. Both request and capability validation previously required a lowercase primary language subtag despite case-insensitive language matching in the policy engine. Accept either ASCII case in the same existing restricted shape. No change to session ID, supported language matching, execution location, network or audio policy. No expansion to additional subtag formats.

Local Kotlin/JVM on extracted request and capability data models and their validation patterns: RED exit 1, PL-pl rejected; GREEN exit 0, 21 assertions. Two JUnit regression tests on actual project types; full Android CI pending.
