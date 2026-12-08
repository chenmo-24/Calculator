package com.example.myapplication.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.data.HistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface HistoryDeletion {
    data object All : HistoryDeletion
    data class Selected(val ids: List<Long>) : HistoryDeletion
}

@Composable
internal fun HistoryScreen(
    history: List<HistoryEntry>,
    onUse: (HistoryEntry) -> Unit,
    onDelete: (List<Long>?) -> Unit
) {
    var selection by rememberSaveable { mutableStateOf<LongArray?>(null) }
    var deletion by remember { mutableStateOf<HistoryDeletion?>(null) }
    val selecting = selection != null
    val selectedIds = selection?.toSet().orEmpty()
    val visibleSelection = history.map { it.id }.filter { it in selectedIds }
    BackHandler(enabled = selecting) { selection = null }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                Text("已选 ${visibleSelection.size} 条", modifier = Modifier.weight(1f))
                TextButton(onClick = { selection = null }) { Text("取消") }
                TextButton(
                    onClick = { deletion = HistoryDeletion.Selected(visibleSelection) },
                    enabled = visibleSelection.isNotEmpty(),
                    modifier = Modifier.testTag("delete_selected_history")
                ) { Text("删除所选") }
            } else {
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { selection = longArrayOf() },
                    enabled = history.isNotEmpty(),
                    modifier = Modifier.testTag("select_history")
                ) { Text("多选") }
                TextButton(
                    onClick = { deletion = HistoryDeletion.All },
                    enabled = history.isNotEmpty(),
                    modifier = Modifier.testTag("clear_history")
                ) { Text("清空记录") }
            }
        }
        if (history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "暂无计算记录",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("empty_history")
                )
            }
        } else {
            LazyColumn(Modifier.testTag("history_list"), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(history, key = { it.id }) { entry ->
                    HistoryRow(
                        entry = entry,
                        selecting = selecting,
                        selected = entry.id in selectedIds,
                        onToggle = { checked ->
                            selection = (if (checked) selectedIds + entry.id else selectedIds - entry.id)
                                .toLongArray()
                        },
                        onUse = { onUse(entry) },
                        onDelete = { deletion = HistoryDeletion.Selected(listOf(entry.id)) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    deletion?.let { request ->
        val ids = (request as? HistoryDeletion.Selected)?.ids
        AlertDialog(
            onDismissRequest = { deletion = null },
            title = { Text(if (ids == null) "清空计算历史？" else "删除 ${ids.size} 条记录？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(ids)
                        deletion = null
                        selection = null
                    },
                    modifier = Modifier.testTag(if (ids == null) "confirm_clear_history" else "confirm_delete_history")
                ) { Text(if (ids == null) "清空" else "删除") }
            },
            dismissButton = { TextButton(onClick = { deletion = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    selecting: Boolean,
    selected: Boolean,
    onToggle: (Boolean) -> Unit,
    onUse: () -> Unit,
    onDelete: () -> Unit
) {
    val action = if (selecting) {
        Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = onToggle)
    } else {
        Modifier.clickable(onClickLabel = "复用结果", onClick = onUse)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).testTag("history_${entry.id}").then(action).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selecting) {
                Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(end = 12.dp))
            }
            Column {
                Text(pretty(entry.expression), fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("= ${entry.result}", fontSize = 26.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary)
                Text(SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(entry.createdAt)),
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!selecting) {
            TextButton(onClick = onDelete, modifier = Modifier.testTag("delete_history_${entry.id}")) {
                Text("删除")
            }
        }
    }
}
