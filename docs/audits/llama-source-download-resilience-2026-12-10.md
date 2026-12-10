<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Native LLM source download resilience

Base: 872ead7de9fc8b23feb05d5e95340f49a600e21d. CI runs 48584413096, 48583812955, 48581860404 failed downloading pinned llama.cpp with HTTP 503/504. Add the direct GitHub codeload archive URL as a fallback, keeping the existing commit and SHA-256, with explicit TLS verification and 120 s total / 30 s inactivity download limits. Both endpoints depend on GitHub, not independent mirrors; no promise of recovery from a shared outage. The actual upstream archive at the alternate endpoint has not been downloaded in the local environment; the existing hash remains mandatory.

Local checks on the exact FetchContent declaration: static regression RED (missing second URL), GREEN 1 test. CMake 3.31.6 synthetic loopback fixture: first URL HTTP 404, second URL success with correct SHA-256 (exit 0); incorrect hash rejected (exit 1). No upstream archive or full Android build was tested locally. Context7 ExternalProject documentation confirms multiple URL support since 3.7 and inactivity timeout since 3.19. Full native and Android CI required; no release promotion.

Queue: #420 ASR-dependent GUI failure; #425/#427/#428 retries in progress; #426/#429 awaiting CI. Separate branch, no shared roadmap overwrite.
