<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# TTS - adjacent half-open prosody ranges

Base: 8e02b2f0e571c45beb2bfa71a78a96d827a4ef98. The plan rejected adjacent half-open output intervals, even when they did not overlap. Allow equality between the previous exclusive end and the next start. Overlapping ranges, incorrect indexes and out-of-bounds intervals remain rejected. No prosody rules, timing or audio runtime changes.

Local Kotlin/JVM on extracted plan and segment models: RED exit 1, adjacent ranges rejected; GREEN exit 0, six assertions. Two JUnit regression tests including the actual analyzer await Android CI. No local full Android build.
