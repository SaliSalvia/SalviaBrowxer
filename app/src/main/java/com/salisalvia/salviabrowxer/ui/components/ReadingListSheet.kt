package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.data.local.ReadingListEntity
import com.salisalvia.salviabrowxer.engine.LocaleFormatting
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingListSheet(
    items: List<ReadingListEntity>,
    useJalali: Boolean,
    usePersianDigits: Boolean,
    onOpenUrl: (String) -> Unit,
    onToggleRead: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val appStrings = LocalAppStrings.current
    val u = remember(appStrings.isPersian) { UpgradeStrings(appStrings.isPersian) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showUnreadOnly by remember { mutableStateOf(false) }

    val filtered =
        remember(items, showUnreadOnly) {
            if (showUnreadOnly) items.filter { !it.isRead } else items
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cosmicCardSurfaceColor(elevated = true),
        shape = SalviaTokens.Shapes.Sheet,
        scrimColor = SalviaTokens.Colors.Scrim,
        dragHandle = { SalviaSheetDragHandle() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = u.readingTitle, tint = MaterialTheme.colorScheme.primary)
                Text(u.readingTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showUnreadOnly,
                    onClick = { showUnreadOnly = false },
                    label = { Text(u.readingAll) },
                    modifier = Modifier.testTag("reading_filter_all"),
                )
                FilterChip(
                    selected = showUnreadOnly,
                    onClick = { showUnreadOnly = true },
                    label = { Text(u.readingUnread) },
                    modifier = Modifier.testTag("reading_filter_unread"),
                )
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    Text(u.readingEmpty, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val hasOffline = item.archivePath?.let { File(it).exists() } == true
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cosmicCardSurfaceColor(elevated = false),
                            border = BorderStroke(1.dp, cosmicHairlineColor()),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onOpenUrl(if (hasOffline) "file://${item.archivePath}" else item.url)
                                        onDismiss()
                                    },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { onToggleRead(item.id, !item.isRead) }) {
                                    Icon(
                                        imageVector = if (item.isRead) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                                        contentDescription = if (item.isRead) u.readingMarkUnread else u.readingMarkRead,
                                        tint = if (item.isRead) SalviaTokens.Colors.Green else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = item.title.ifBlank { item.url },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = item.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = LocaleFormatting.formatDate(item.addedAt, useJalali, usePersianDigits),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (hasOffline) {
                                            Icon(
                                                imageVector = Icons.Default.OfflinePin,
                                                contentDescription = u.readingOfflineBadge,
                                                tint = SalviaTokens.Colors.Green,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = u.readingOfflineBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SalviaTokens.Colors.Green,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { onDelete(item.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = u.vaultDelete, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
