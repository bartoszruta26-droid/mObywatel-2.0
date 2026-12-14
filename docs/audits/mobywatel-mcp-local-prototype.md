<!--
SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
SPDX-License-Identifier: CC0-1.0
-->

# Android MCP local prototype

The debug variant provides a dedicated, non-exported MCP test activity from the assistant handoff panel. The release variant does not include a listener. The experimental HTTP transport uses Ktor CIO and binds only to IPv4 loopback; it is manually started and revoked when the activity stops. It requires a newly generated in-memory bearer token, rejects unexpected Host and all browser Origin headers, bounds request size and duration, and does not use a public network endpoint.

The JSON-only 2025-11-25 MCP profile supports initialize, ping, tools/list, tools/call, and accepted lifecycle notifications. Only get_app_version and get_capabilities are exposed. The latter describes the existing separately confirmed Android share-target actions, not remotely executable tools. No document, email, credential, filesystem, shell, or account operation is exposed. No data or token is persisted by the server.

This is an experimental partial protocol implementation, not a certified MCP SDK or a deployed ChatGPT connection. Before release, review the HTTP framework dependencies and security, verify on a supported Android device, and qualify protocol interoperability with an authorized local MCP client. ChatGPT remote connectivity requires a separately approved supported transport and authentication. Do not expose the Android port publicly or assume a tunnel or plugin is already connected. Never treat a local tool listing as proof of a remote command receipt.
