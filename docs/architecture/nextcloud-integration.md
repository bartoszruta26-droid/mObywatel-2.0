<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->
# Nextcloud integration: implementation and remaining acceptance gates

Settings → Nextcloud is an explicit user-operated client. It never uses the assistant's
credentials and does not provide secrets, file lists or notes to an LLM or AutoPilot.
The user configures HTTPS and a dedicated revocable app password; authentication is
tested using OCS user info. Credentials are encrypted by the existing Android Keystore
field-map store in noBackupFilesDir. Redirects are disabled; platform TLS trust remains
intact. Account removal is local only; revoke the app password on the server.

| Module | Implemented | Next acceptance gates |
|---|---|---|
| Files | WebDAV root PROPFIND, bounded list, web UI | Safe child-path selection, streaming download/upload, conflict/ETag handling |
| Passwords | Web UI, no vault data fetched by native client | Dedicated Passwords session challenge, E2EE compatibility, explicit unlock, mask/reveal, revoke, no secret logs, no AI/clipboard by default |
| Calendar | CalDAV collection list, web UI | Principal discovery, collection capability detection, bounded REPORT VEVENT, TZID/all-day/recurrence/ETag, manual selection then reminders |
| Tasks | CalDAV collection list, web UI | REPORT VTODO, due/completed status, conflict handling and explicit user-controlled writes |
| Notes | Notes API v1 titles/categories only, web UI | Body read/write with explicit authorization and ETag/conflict resolution |
| Official deadlines | User-confirmed deadline and 0/1/3/7/14/30-day lead time; encrypted inbox and WorkManager | Explicit import of selected VEVENT/VTODO, deduplication by account/UID/recurrence ID, cancellation/reschedule on verified update |

Do not silently calculate procedural/legal deadlines or represent a local alert as
official delivery. The user verifies deadline and timezone. WorkManager may be delayed;
system notification permission is separate. No private server has been contacted by CI.
Integration tests require a disposable Nextcloud instance with Files, Calendar, Tasks,
Notes and Passwords installed, app password revocation, expired sessions, untrusted TLS,
redirects and malformed/oversize responses. Native vault sync is intentionally not claimed.

Sources:
- https://docs.nextcloud.com/server/stable/developer_manual/client_apis/WebDAV/basic.html
- https://docs.nextcloud.com/server/stable/developer_manual/client_apis/LoginFlow/index.html
- https://github.com/nextcloud/notes/blob/main/docs/api/README.md
- https://passwordsapp.org/
