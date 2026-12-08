package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BrowserTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    activeTab: BrowserTab,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top quick action icon bar (Firefox style)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onBack(); onDismiss() },
                        enabled = activeTab.canGoBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_back")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                    IconButton(
                        onClick = { onForward(); onDismiss() },
                        enabled = activeTab.canGoForward,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_forward")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = stringResource(R.string.forward))
                    }
                    IconButton(
                        onClick = { onToggleBookmark(); onDismiss() },
                        enabled = !activeTab.isHomeScreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_bookmark")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(R.string.add_bookmark),
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { onShare(); onDismiss() },
                        enabled = !activeTab.isHomeScreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_share")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share))
                    }
                    IconButton(
                        onClick = { onReload(); onDismiss() },
                        enabled = !activeTab.isHomeScreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_reload")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.reload))
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            MenuActionItem(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.new_tab),
                tag = "menu_new_tab",
                onClick = onNewTab
            )
            MenuActionItem(
                icon = Icons.Rounded.VisibilityOff,
                label = stringResource(R.string.new_private_tab),
                tint = MaterialTheme.colorScheme.primary,
                tag = "menu_new_private_tab",
                onClick = onNewPrivateTab
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            MenuActionItem(
                icon = Icons.Rounded.Bookmarks,
                label = stringResource(R.string.bookmarks),
                tag = "menu_bookmarks",
                onClick = onOpenBookmarks
            )
            MenuActionItem(
                icon = Icons.Rounded.History,
                label = stringResource(R.string.history),
                tag = "menu_history",
                onClick = onOpenHistory
            )
            MenuActionItem(
                icon = Icons.Rounded.Download,
                label = stringResource(R.string.downloads),
                tag = "menu_downloads",
                onClick = onOpenDownloads
            )

            if (!activeTab.isHomeScreen) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                MenuActionItem(
                    icon = Icons.Rounded.FindInPage,
                    label = stringResource(R.string.find_in_page),
                    tag = "menu_find_in_page",
                    onClick = onFindInPage
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleDesktopMode() }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("menu_desktop_site"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DesktopWindows,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.desktop_site),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = activeTab.isDesktopMode,
                        onCheckedChange = { onToggleDesktopMode() }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            MenuActionItem(
                icon = Icons.Rounded.Settings,
                label = stringResource(R.string.settings),
                tag = "menu_settings",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun MenuActionItem(
    icon: ImageVector,
    label: String,
    tag: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 13.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}
