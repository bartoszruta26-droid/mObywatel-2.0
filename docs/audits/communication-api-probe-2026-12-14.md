<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: EUPL-1.2
-->

# Communication API checks — acceptance contract

This change builds on the token store and local configuration in PR #878.

## Supported scope
- Moodle: one read-only site-information operation against the explicitly saved HTTPS REST endpoint.
- Joomla: one bounded read-only content API request against the explicitly saved HTTPS endpoint.
- External AI: local configuration only. A provider-specific secure integration is required before network use.
- Independent HEAD checks remain unauthenticated.

## Security and verification requirements
- The user must initiate and confirm the API check; no background execution, endpoint discovery or automatic retry.
- Unsaved address or token changes disable the check. The saved service and exact endpoint must match.
- No redirect, cookie-based fallback or HTTP downgrade.
- Never record request headers, request bodies, tokens, response text or account identifiers.
- HTTP success alone does not establish authentication or unrestricted permissions.
- Distinguish application errors, HTTP refusals, permission errors, rate limits, protocol errors and transport failures.
- Limit the response size; discard response data after classification.
- Unit tests use only synthetic fixtures and the reserved example.invalid domain. They do not execute external requests.
- Android CI and a separately authorized device test are required before acceptance.

## Remaining work
- Confirm all checks on the final revision; do not infer success from an older revision.
- Verify with a dedicated limited-permission token on an authorized test instance.
- Design external AI transport and OAuth lifecycle independently; do not reuse tokens across providers.
