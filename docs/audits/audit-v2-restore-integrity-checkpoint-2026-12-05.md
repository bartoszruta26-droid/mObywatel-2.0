<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->
# G-08 — restore integrity checkpoint, 2026-12-05

Base: 85824cdb3714c0f264c3e6e14002a9607792b08b.

- The interruption journal now accepts only consecutive phase transitions and cannot be cleared before verification. A new explicit restore may restart an interrupted sequence; the journal is not a rollback log.
- Unversioned document-field maps reject numeric, boolean, null and structured values instead of permitting platform-specific JSON coercion.
- Explicit imported profile values that conflict with propagation are rejected before the first persistent write.
- The complete merged profile is compared with the encrypted store readback, not merely the incoming subset.
- Profile writes reject keys that cannot be read back by the existing strict reader.
- Unit and Android instrumentation regression coverage added for malformed fields, journal transitions and preservation of an existing profile after rejected writes.

No entry-screen text, layout, branding, document template or authentication changes are included. No release version is assigned until build verification. Full multi-store atomic restoration, per-store independent readback and recovery remain open. CI execution must be verified separately; source readback is not a passing build.
