<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Local IMAP mail client

The receiving client follows an offline-first design inspired by [Thunderbird for Android / K-9 Mail](https://github.com/thunderbird/thunderbird-android) and its [architecture documentation](https://thunderbird.github.io/thunderbird-android/docs/latest/architecture/index.html). No Thunderbird source files are copied. Protocol and MIME handling use Jakarta Mail 2.0.1 with the existing Jakarta Activation dependency; see [JavaMail Android documentation](https://javaee.github.io/javamail/Android).

## Setup

Enter the account address, login, IMAP hostname, TLS port (993 by default) and password or application-specific password in mail settings. Leave IMAP empty to use POP3S on port 995. Configure the SMTP hostname and port 465 (implicit TLS) or 587 (required STARTTLS) to send. Server identity and certificate validation remain enabled. Do not disable TLS. Credentials are bound to the account and endpoint and encrypted with Android Keystore.

## Synchronization and reading

- Discover selectable server folders using recursive IMAP LIST, preserving full paths and recognizing special-use attributes for Sent, Drafts, Archive, Spam and Trash.
- Open folders read-only for receiving; fetch UIDs and flags and only download missing envelopes. UIDVALIDITY identifies a folder generation. POP3 uses UIDL and never deletes server messages. Explicit user-selected moves use IMAP MOVE only when the server supports it, without global EXPUNGE.
- Initial load fetches Inbox if no cached index exists. Other folders synchronize on first opening, or use explicit all-folder synchronization in a single connection.
- Cache headers and folder synchronization timestamps in an account-partitioned SQLite database, using AES-GCM ciphertext per record and an Android Keystore key. Existing encrypted file indexes migrate on first load. Save after each completed folder so a later network failure does not erase earlier results.
- Search locally by subject, sender, recipient and folder. Opening a message retrieves a bounded text preview and caches it; HTML is converted to text without loading external images or executing scripts.
- History: fetch pages of 150 messages, without fixed folder/header count or preview count ceilings. The full-history action scans one or all folders and checkpoints each page; previously read text previews remain available offline. Preview size remains 128 KiB per message. Attachments are retrieved separately. Full-history synchronization indexes headers, not all MIME bodies or attachments. Disk space, memory, server retention, and mailbox changes during scanning still limit practical completeness. Search is local.

## Scope and verification

Receiving/reading supports IMAP and POP3. Explicitly confirmed SMTP submission, replies with threading headers, IMAP MOVE, attachment listing/export and outgoing attachments are implemented. Attachment selection uses Android's system file picker; maximum 5 outgoing files and 16 MiB combined, 16 MiB per exported attachment. No automatic execution or remote images. OAuth, push, large-mailbox performance and interoperability tests require further work. No production mail account was contacted during development. Verify with a disposable IMAPS test account before claiming live interoperability. Review dependencies and CI before deployment.

## Optional delivery and read receipts

The composer exposes independent opt-in DSN and MDN controls for every outgoing message, including replies. DSN uses SMTP NOTIFY=SUCCESS,FAILURE,DELAY and RET=HDRS when the SMTP server advertises DSN (RFC 3461). Unsupported DSN is reported after successful submission; the message is sent without that request. MDN uses Disposition-Notification-To with the configured sender address (RFC 8098). Recipient software may refuse or automate the request; manual confirmation is not enforceable. No tracking pixels, no automatic MDN responses, no claim of actual delivery or reading, and no legal acknowledgement. Incoming receipt messages can be read as normal mail; correlation and receipt status indexing are not yet implemented.


## Contacts, draft and notification increment

- The local address book is account-scoped and encrypted using MailIndexStore. Ordinary contacts use ez-vcard 0.12.2 (2.1, 3.0 and 4.0); OWD extensions are rejected and do not enter the address book. Multi-contact imports and selected-version exports are explicit user actions. Legacy versions may not represent every newer property. Imports are bounded to 8 MiB / 10000 cards, 256 KiB per canonical card.
- CardDAV: manually specify the HTTPS collection URL and credentials, or discover Nextcloud address-book collections using the existing configured account. Only read operations (PROPFIND / REPORT) are performed; origin/path restrictions, disabled redirects and XML entity restrictions apply. Successful downloads replace that source's local copy. No incremental ETag sync, server writes, conflict resolution or contact upload yet. Manual CardDAV credentials are not persisted.
- Search, recipient suggestions, group tags, sender capture, explicit local duplicate merge, selected Android email-contact import and Android insert editor, vCard QR display (subject to QR capacity), and local header-based correspondence history are connected. Remote contacts are not destructively merged or modified. Android integration is user-mediated, not full automatic synchronization.
- The composer supports To/CC/BCC; BCC recipients are included only in the SMTP envelope and never in the MIME headers. Reply-all excludes the configured own address and duplicate recipients; CC from previously indexed legacy messages may be incomplete until refreshed. Forwarding is text-only from the downloaded preview; attachments require separate selection. Local drafts include recipient fields, text and receipt options; draft attachments are not persisted.
- Explicit read/unread updates use the IMAP SEEN flag or local POP3 UIDL state. Background sync is opt-in, uses WorkManager periodic network-constrained work (15-minute requested interval; Android may delay), and checks the Inbox. Notification rules match exact address or exact @domain, not suffixes. Initial sync is silent; notification count is based on new unread headers and excludes subjects and sender details. Notification permissions remain controlled by Android.
- Tests use synthetic contacts and message metadata. Live interoperability, large address-book performance, remote contact writes, and background device behavior are not verified yet.
