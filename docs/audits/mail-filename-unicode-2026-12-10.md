<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 - attachment filename Unicode boundary

Base: 929a163b201c1dd8b8dcacd013c2c5e09960f7cb. Existing filename limit is 180 UTF-16 units. Clipping could leave a dangling high surrogate. Drop the trailing high surrogate after clipping, retaining all other existing sanitization and fallback checks. No change to upload, MIME types, attachment size or storage.

Local Kotlin/JVM on full original file blob acf628312cb81792e33fd6d5741f52fa7f0ced87: RED exit 1, filename cut splits UTF-16 pair. GREEN exit 0, 6 assertions, exact candidate blob 3e423421e9deffb4cd2d77e20500949e094635cf. Two JUnit regression tests added; full Android CI pending. No device performance claim.
