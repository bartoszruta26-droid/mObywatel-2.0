<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# ASR - UTF-16 insertion boundary

Base: 929a163b201c1dd8b8dcacd013c2c5e09960f7cb. Invalid cursor/selection offsets could split an otherwise valid UTF-16 pair. A collapsed cursor inside a pair moves just after the character; a nonempty selection expands to encompass the entire pair. Valid indices, source-anchor validation and explicit user acceptance remain unchanged. No microphone, ASR model or execution policy changes. This guards surrogate pairs, not all grapheme clusters.

Local Kotlin/JVM on exact original file blob e4eb6966106b66aef0503df0779041f85ee9e9a3: RED exit 1, collapsed cursor splits surrogate pair. GREEN exit 0, nine assertions, exact candidate blob f4b04c4d12e47be98ea1b7ff2b98b53f53ed4f44. Two JUnit regression tests; full Android CI pending.
