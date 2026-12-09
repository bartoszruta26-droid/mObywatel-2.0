<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# JSON migration — phase 2
Runtime split files now cover official, private-source, church, family/entity/service-subject and generic profile editor catalogs. Bank registers and other specialized workflows retain dedicated logic. Every migrated schema has stable storage key, graphic key, label, placeholder and default (including explicit empty defaults). Groups and inventory list specialized IDs separately. Existing encrypted user records and appearance keys are not rewritten. Existing form editors read compatible JSON definitions, fall back to compiled definitions on invalid/incompatible files. Builtin catalogs remain compiled compatibility sources; fully replacing them with generated bundled per-document JSON and making dynamic groups/tiles authoritative is a subsequent migration. Custom template defaults must not contain personal data; encrypted custom metadata and automatic recovery integration remain open. No user-entered field values are exported to source code or catalog files.

The 255 existing bundled official content entries are now separate assets under content/documents/official with a manifest. Runtime reads the split assets, not the combined legacy fixture. Instrumentation verifies parity and materialization of known generic IDs. Historical overlapping schema kinds are retained as variants, not discarded.


## Test migration baseline — 2026-12-09

The immutable schema-5 snapshot is now in
`obywatel-android/app/src/androidTest/assets/migration/official_document_content-schema5.json`.
It is byte-identical to blob `2ee76388acdc8d2aad7712a10fc5f37c747bc88e` from the last
fully verified baseline `746e2649ddb4d82f9d3b382c0eadf354892c69d8`. The instrumentation
test loads it from the test APK and pins its SHA-256 before comparing all 255 entries.
Object key order is ignored; keys, scalar values, array contents and order remain strict.
The application still reads the indexed split assets, and the edited legacy aggregate
is retained unchanged. See the [fixture provenance](../obywatel-android/app/src/androidTest/assets/migration/README.md)
for the three explicitly identified differences and future migration rules.
