// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.compose.runtime.Composable

/** No MCP listener in release builds until the Android security gate is met. */
@Composable
internal fun MobywatelMcpServerEntry() = Unit
