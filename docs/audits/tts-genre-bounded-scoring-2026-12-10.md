<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# TTS - bounded genre scoring

Base: 929a163b201c1dd8b8dcacd013c2c5e09960f7cb. Existing scores are capped at 20, but each rule counted every match. Stop consuming the lazy match sequence once the cap is reachable. All existing weights (2, 3, 4), score cap, genre rules, sorting, confidence and delivery modes stay unchanged. No model or audio changes.

Local Kotlin/JVM: previous score expression RED exit 1 (10000 matches consumed rather than 7 at weight 3), new helper GREEN exit 0 (95 assertions, including 93 score-equivalence cases). Exact helper blob 56ccaafef0f39838d0bd834205cc75c16494efa8. Count of consumed matches, not a measured runtime speedup. Three JUnit tests, including integration with the existing classifier, await CI. Context7 Kotlin collection docs; isolated branch.
