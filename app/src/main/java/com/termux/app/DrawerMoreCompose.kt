package com.termux.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.app.terminal.TerminalContextMenu

private val MENU_ICONS: Map<Int, ImageVector> = mapOf(
    TerminalContextMenu.ID_SELECT_URL to Icons.Filled.Link,
    TerminalContextMenu.ID_SHARE_TRANSCRIPT to Icons.Filled.Share,
    TerminalContextMenu.ID_SHARE_SELECTED to Icons.Filled.Share,
    TerminalContextMenu.ID_AUTOFILL_USER to Icons.Filled.Person,
    TerminalContextMenu.ID_AUTOFILL_PW to Icons.Filled.VpnKey,
    TerminalContextMenu.ID_RESET to Icons.Filled.Refresh,
    TerminalContextMenu.ID_KILL to Icons.Filled.Clear,
    TerminalContextMenu.ID_TOGGLE_EXTRA_KEYS to Icons.Filled.Keyboard,
    TerminalContextMenu.ID_TOGGLE_TAB_BAR to Icons.AutoMirrored.Filled.ViewList,
    TerminalContextMenu.ID_STYLING to Icons.Filled.Palette,
    TerminalContextMenu.ID_KEEP_SCREEN to Icons.Filled.ScreenLockPortrait,
    TerminalContextMenu.ID_HELP to Icons.AutoMirrored.Filled.Help,
    TerminalContextMenu.ID_SETTINGS to Icons.Filled.Settings,
    TerminalContextMenu.ID_REPORT to Icons.Filled.BugReport
)

@Composable
fun DrawerMoreComposeContent(
    menu: TerminalContextMenu,
    onAction: () -> Unit,
    onRefresh: () -> Unit,
    sessionVersion: Int = 0,
    selectionVersion: Int = 0
) {
    key(sessionVersion to selectionVersion) {
        DrawerMoreComposeContentInternal(
            menu = menu,
            onAction = onAction,
            onRefresh = onRefresh
        )
    }
}

@Composable
private fun DrawerMoreComposeContentInternal(
    menu: TerminalContextMenu,
    onAction: () -> Unit,
    onRefresh: () -> Unit
) {
    // ★ 每次重组都重新调，不缓存
    val items = menu.getVisibleItems()
    val actionItems = items.filter { !it.checkable }
    val configItems = items.filter { it.checkable }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        if (actionItems.isNotEmpty()) {
            ActionItemsGrid(
                items = actionItems,
                onItemClick = { item ->
                    if (!item.enabled) return@ActionItemsGrid
                    menu.dispatchById(item.id)
                    onRefresh()
                    onAction()
                }
            )
        }

        if (configItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "偏好设置",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(10.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 0.dp)) {
                    configItems.forEachIndexed { index, item ->
                        key(item.id) {
                            DrawerMoreMenuItemRow(
                                item = item,
                                onClick = {
                                    menu.dispatchById(item.id)
                                    onRefresh()
                                    onAction()
                                }
                            )
                        }
                        if (index < configItems.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 16.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ActionItemsGrid(
    items: List<TerminalContextMenu.Item>,
    onItemClick: (TerminalContextMenu.Item) -> Unit
) {
    val chunkedItems = items.chunked(3)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        chunkedItems.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowItems.forEach { item ->
                    key(item.id) {
                        ActionIconBlock(
                            item = item,
                            modifier = Modifier.weight(1f),
                            onClick = { onItemClick(item) }
                        )
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActionIconBlock(
    item: TerminalContextMenu.Item,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val icon = MENU_ICONS[item.id]
    val isEnabled = item.enabled  // ★

    Surface(
        onClick = onClick,
        enabled = isEnabled,  // ★ Compose 原生 enabled 支持
        modifier = modifier.height(60.dp),
        shape = RoundedCornerShape(10.dp),
        color = when {
            !isEnabled -> scheme.surfaceVariant.copy(alpha = 0.2f)
            item.checked -> scheme.primaryContainer.copy(alpha = 0.3f)
            else -> scheme.surfaceVariant.copy(alpha = 0.4f)
        },
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = item.title,
                    tint = if (!isEnabled) scheme.onSurface.copy(alpha = 0.38f)
                           else if (item.checked) scheme.primary
                           else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (item.checked) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (!isEnabled) scheme.onSurface.copy(alpha = 0.38f)
                         else if (item.checked) scheme.primary
                         else scheme.onSurface,
                maxLines = 2,
                minLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DrawerMoreMenuItemRow(
    item: TerminalContextMenu.Item,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val icon: ImageVector? = MENU_ICONS[item.id]

    Surface(
        onClick = onClick,
        enabled = item.enabled,  // ★ 开关项默认 enabled=true，不影响
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = item.title,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    color = scheme.onSurface
                ),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Switch(
                checked = item.checked,
                onCheckedChange = { onClick() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = scheme.background,
                    checkedTrackColor = scheme.primary,
                    uncheckedThumbColor = scheme.onSurface.copy(alpha = 0.8f),
                    uncheckedTrackColor = scheme.onSurface.copy(alpha = 0.3f)
                )
            )
        }
    }
}
