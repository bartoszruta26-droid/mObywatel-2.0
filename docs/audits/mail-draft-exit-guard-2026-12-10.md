<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# MASTER-09-02 - prevent accidental loss of mail draft edits

Base: 9f9bff56ed8f41202e5d08d933950a03cce86c6a. Both editor back button and Android BackHandler use the same exit policy: block during busy/attachment load, ask before discarding changes, leave directly if unchanged relative to initial or successfully saved snapshot. The save callback acknowledges success only after MailDraftStore.save returns; a failed save does not advance baseline. No automatic save, network operation or encryption change. This guards in-app back navigation, not process death or all external navigation.

Local Kotlin/JVM: original behavior model RED, new isolated policy GREEN all eight combinations. One JVM and two Compose instrumentation tests cover policy, stay/discard, failed/successful save. Full Android tests have not run locally, and system back wiring awaits integration verification. Context7 BackHandler/AlertDialog, Superpowers TDD. Branch created after #426 merged, #420 does not modify these two screens.
