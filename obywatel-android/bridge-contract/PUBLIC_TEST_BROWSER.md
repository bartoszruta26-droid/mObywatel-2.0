<!-- SPDX-FileCopyrightText: 2026 bartoszruta26-droid -->
<!-- SPDX-License-Identifier: CC0-1.0 -->

# AB-26/28 — public test browser prototype

Separate non-exported Activity, own process and WebView data-directory suffix on API 28+, with fallback on API 26/27. The existing public-service catalog and external browser authentication routes are unchanged. No new Android permissions and no imported Via/Lightning code. The process shares the app UID; do not treat it as full isolation.

Only explicit button clicks request example.com or example.org HTTPS roots. No redirects, cookies, HTTP authentication, background fetching, arbitrary addresses, file downloads, private forms or remote automation. Existing OkHttp dependency enforces the request, TLS defaults and timeout; decoded HTML is capped at 256 KiB. WebView receives only the downloaded HTML, blocks its own network loads, JS, file/content access, permission requests, chooser and links. Cancel invalidates pending callbacks; session history is memory-only and bounded.

## Required validation (not yet executed on Android)
- Build and install debug APK on API 28/34/35 and verify two explicit public page requests; API 26/27 shows unavailable instead.
- Inspect actual network traffic for only the two allowed HTTPS roots, no subresource requests or redirects, no cookies; inject test HTML with links/forms/JS/file/content and verify no network or data access.
- Verify controls, TalkBack, rotation, background cancellation, process death, WebView renderer failure and stale callbacks.
- No claims of complete AB-26/28/33 or real-device operation until these tests pass; no actual browser.openPublicUrl remote capability yet. Keep authenticated government services external.
