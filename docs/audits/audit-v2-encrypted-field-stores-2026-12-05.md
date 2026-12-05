<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 encrypted field stores checkpoint

Base: fbe4fc75453f940a645130d54dff39fd84213793.

Church and family/entity field-map stores now share a synchronized AtomicFile implementation. Existing aliases, filenames and AES-GCM wire format remain unchanged. Reading an existing file cannot create a new key. Replacement authenticates the previous file first and compares the new decoded map with the expected map. Archive export uses strict reads rather than interpreting an unreadable file as an empty map.

Android tests cover interrupted writes, tampering, missing keys and compatibility with the prior ciphertext layout. No document layout or entry screen changes.

Remaining: strict UI error reporting for existing load() callers; official-document index and attachment key lifecycle; other stores; global rollback. A successful single-store write does not imply multi-store atomicity. Exact-head build and device validation required.

Reference: https://developer.android.com/reference/android/util/AtomicFile
