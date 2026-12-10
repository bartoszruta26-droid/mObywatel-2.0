<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Nextcloud Tables - multiword local search

Base: 8e02b2f0e571c45beb2bfa71a78a96d827a4ef98. Require all whitespace-separated query terms to occur in the loaded row, allowing matches across different cells and in any order. Keep the existing Polish diacritic matching, empty query reuse, ordering and server page size. Original values and server requests are unchanged. Search is now word-based rather than a single contiguous phrase.

Local Kotlin/JVM on the extracted row model and filter: RED exit 1, multiword query failed; GREEN exit 0, six assertions. Candidate extracted source blob 50091fbe9e58c6fd0ffb1b8691c32ecbdd63501b. One JUnit regression test on actual project model; full Android CI pending. No UI source edits or device performance claims.
