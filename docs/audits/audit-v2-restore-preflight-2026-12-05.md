<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 restore preflight

Base main: 7242e896921c3139074e09c1a374ced0b0f51dde.
Branch: fix/audit-v2-restore-preflight-20261205.

Read-only preflight now executes before the first profile or auxiliary-store write. It recognizes the three unversioned document-field map archives and ten versioned auxiliary archive sections, rejects malformed versions and wrong array types, validates nested family vaccination/medical image arrays and identity JSON arrays, and shares the same map parser with all three document stores. Added validation of signed PDF headers, duplicate identifiers, registry SHA-256 digests, qualification file metadata/Base64 and imported-file MIME/size limits. Parser failures expose only the section name, not private payloads. Missing historically optional arrays remain compatible.

New unit tests cover valid and invalid archive shapes and binary checks; exact-head CI pending. This is not a full restore transaction. Individual stores still perform their own validation, including device state, image decoding, ownership, assignment consistency and write failures. Preflight can decode binary data twice and does not guarantee all late failures are prevented. Comprehensive transactional rollback and recovery journal, independent store preparation, memory profiling and selective backup remain open.

Main 7242e89 completed build and GUI validation; release debug-latest was verified to identify this commit. The Actions APK (artifact 15919410739) was downloaded, ZIP digest verified, extracted and CRC checked. This new preflight branch is not included in that binary until merged and rebuilt.
