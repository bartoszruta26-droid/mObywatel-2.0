<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Nextcloud Tables - Polish local search

Base: 05b9db3b353563191994fd2e7c791e260d450923. The local page filter now matches the nine Polish letters and their uppercase forms with or without diacritics. Original values, existing case-insensitive matching, sorting and server page size are unchanged. Empty queries reuse the input list, without mutating it. Filtering is restricted to the loaded page and does not change write operations or server requests.

Local Kotlin/JVM on the extracted row model and filter: RED exit 1 (ASCII query failed to match both spellings); GREEN exit 0 (7 checks). No mock libraries. One additional JUnit regression test on actual project types; full Android CI pending. No device performance measurement. Context7 Kotlin documentation, Superpowers TDD, isolated branch. Existing Nextcloud UI PRs remain separate.
