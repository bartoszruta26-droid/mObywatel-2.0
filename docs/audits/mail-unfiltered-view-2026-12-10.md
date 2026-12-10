<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 - unfiltered all-folders view

Base: 8e02b2f0e571c45beb2bfa71a78a96d827a4ef98. Reuse the read-only input list only when all folders are selected and no text, contact or unread filter is active. Avoid a full scan and allocation; preserve all active-filter behavior and original ordering.

Local Kotlin/JVM on exact original MailInboxFilter and MailIncomingModels files, with stubs for unrelated account and contact parsing: RED exit 1, unfiltered list copied; GREEN exit 0, six assertions. Test fixture changed the subject search from a single letter to an unambiguous term. Tested candidate blob 5c06b8a8e8a8122889c37372d22c744b26fdcce1. JUnit test and full Android CI pending. No device performance measurements.
