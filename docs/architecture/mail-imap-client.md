<!-- SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors -->
<!-- SPDX-License-Identifier: EUPL-1.2 -->

# Local IMAP mail client

The receiving client follows an offline-first design inspired by [Thunderbird for Android / K-9 Mail](https://github.com/thunderbird/thunderbird-android) and its [architecture documentation](https://thunderbird.github.io/thunderbird-android/docs/latest/architecture/index.html). No Thunderbird source files are copied. Protocol and MIME handling use Jakarta Mail 2.0.1 with the existing Jakarta Activation dependency; see [JavaMail Android documentation](https://javaee.github.io/javamail/Android).

## Setup

Enter the account address, login, IMAP hostname, TLS port (993 by default) and password or application-specific password in mail settings. Server identity and certificate validation remain enabled. Do not disable TLS. Credentials are bound to the account and endpoint and encrypted with Android Keystore.

## Synchronization and reading

- Discover selectable server folders using recursive IMAP LIST, preserving full paths and recognizing special-use attributes for Sent, Drafts, Archive, Spam and Trash.
- Open folders read-only; fetch UIDs and flags and only download envelopes missing from the current local index. UIDVALIDITY identifies a folder generation.
- Initial load fetches Inbox if no cached index exists. Other folders synchronize on first opening, or use explicit all-folder synchronization in a single connection.
- Cache headers and folder synchronization timestamps in an encrypted atomic file. Save after each completed folder so a later network failure does not erase earlier results.
- Search locally by subject, sender, recipient and folder. Opening a message retrieves a bounded text preview and caches it; HTML is converted to text without loading external images or executing scripts.
- Cache limits: up to 100 folders, 150 recent messages per synchronized folder, 4000 headers in total, 20 recent message previews, 128 KiB text preview per message. These are bounded caches, not a complete mailbox backup. Search is limited to downloaded headers.

## Scope and verification

Receiving/reading uses IMAP only. POP3/SMTP settings remain for compatibility; sending, OAuth sign-in, attachment download, server-side modifications, push notifications and full-history pagination require separate work. The initial implementation is deliberately read-only on the server. No production mail account was contacted during development. Verify with a disposable IMAPS test account before claiming live interoperability. Review dependencies and CI before deployment.
