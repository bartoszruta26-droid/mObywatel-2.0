// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/** An expandable row, not a navigation route. Content is created only on expansion. */
@Composable
internal fun InlineMenuEntry(
    title: String, description: String, tag: String,
    expandedState: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable (collapse: () -> Unit) -> Unit
) {
    var localExpanded by rememberSaveable(tag) { mutableStateOf(false) }
    val expanded = expandedState ?: localExpanded
    fun changeExpanded(value: Boolean) {
        if (!enabled) return
        if (expandedState == null) localExpanded = value
        onExpandedChange?.invoke(value)
    }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .testTag(tag)
            .semantics { stateDescription = if (expanded) "Rozwinięta" else "Zwinięta" }
            .clickable(enabled = enabled, role = Role.Button) { changeExpanded(!expanded) }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(description, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (expanded) "Zwiń ⌃" else "Rozwiń ⌄", color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium)
        }
        if (expanded) Column(Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) { content { changeExpanded(false) } }
    }
}

/** Existing standalone forms retain a bounded viewport during gradual migration. */
@Composable
internal fun InlineMenuViewport(content: @Composable () -> Unit) {
    val height = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    Box(Modifier.fillMaxWidth().height((height * 0.65f).coerceIn(260f, 640f).dp)) { content() }
}
