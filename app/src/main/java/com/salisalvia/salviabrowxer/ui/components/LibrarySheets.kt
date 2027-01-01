package com.salisalvia.salviabrowxer.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.salisalvia.salviabrowxer.data.local.AdBlockRuleEntity
import com.salisalvia.salviabrowxer.data.local.AppLanguage
import com.salisalvia.salviabrowxer.data.local.BookmarkEntity
import com.salisalvia.salviabrowxer.data.local.BrowserSettings
import com.salisalvia.salviabrowxer.data.local.DohProvider
import com.salisalvia.salviabrowxer.data.local.DownloadEntity
import com.salisalvia.salviabrowxer.data.local.HistoryEntity
import com.salisalvia.salviabrowxer.data.local.SearchEngine
import com.salisalvia.salviabrowxer.data.local.StartupBehavior
import com.salisalvia.salviabrowxer.data.local.ThemePreference
import com.salisalvia.salviabrowxer.engine.BookmarkFolders
import com.salisalvia.salviabrowxer.engine.BookmarkSearch
import com.salisalvia.salviabrowxer.engine.DownloadListFilter
import com.salisalvia.salviabrowxer.engine.DownloadStatusFilter
import com.salisalvia.salviabrowxer.engine.HistoryGrouping
import com.salisalvia.salviabrowxer.engine.LocaleFormatting
import com.salisalvia.salviabrowxer.ui.BrowserTab
import com.salisalvia.salviabrowxer.ui.SslCertSummary
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.i18n.UpgradeStrings
import com.salisalvia.salviabrowxer.ui.i18n.ViewerStrings
import com.salisalvia.salviabrowxer.ui.theme.ElectricCyan
import com.salisalvia.salviabrowxer.ui.theme.EmeraldShield
import com.salisalvia.salviabrowxer.ui.theme.JetBrainsMonoFontFamily
import com.salisalvia.salviabrowxer.ui.theme.RoseDanger
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens

@Composable
fun DownloadsSheet(
    downloads: List<DownloadEntity>,
    onPause: (DownloadEntity) -> Unit,
    onResume: (DownloadEntity) -> Unit,
    onStopAndSave: (DownloadEntity) -> Unit,
    onCancel: (DownloadEntity) -> Unit,
    onDelete: (DownloadEntity) -> Unit,
    onRename: (DownloadEntity, String) -> Unit,
    onClearFinished: () -> Unit,
    onDismiss: () -> Unit,
    backgroundPlaybackEnabled: Boolean = false,
    onRecordMediaPosition: (title: String, uri: String, mimeType: String, positionMs: Long) -> Unit = { _, _, _, _ -> },
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(DownloadStatusFilter.ALL) }
    var renameTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var viewerTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    // Last playback position per download id, so re-opening the viewer continues where
    // the user left off without touching the database.
    val playbackPositions = remember { mutableStateMapOf<Long, Int>() }
    val visibleDownloads = DownloadListFilter.apply(downloads, statusFilter, searchQuery)

    FullSheetScaffold(
        // Locale.US keeps the count in Latin digits, matching formatBytes on the same screen
        // (a fa default locale would render "دانلودها (۳)" next to "12.5 MB").
        title = String.format(java.util.Locale.US, s.downloadsTitleFormat, visibleDownloads.size),
        icon = Icons.Default.Download,
        onDismiss = onDismiss,
        trailingAction = {
            if (downloads.isNotEmpty()) {
                TextButton(onClick = onClearFinished) { Text(s.clearAction) }
            }
        },
    ) {
        if (downloads.isEmpty()) {
            EmptyStateBox(
                icon = Icons.Default.Download,
                title = s.downloadsEmptyTitle,
                subtitle = s.downloadsEmptySubtitle,
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "downloads_toolbar") {
                    DownloadsToolbar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        filter = statusFilter,
                        onFilterChange = { statusFilter = it },
                    )
                }
                if (visibleDownloads.isEmpty()) {
                    item(key = "downloads_no_results") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = s.downloadsEmptyFilteredTitle,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = s.downloadsEmptyFilteredSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(visibleDownloads, key = { it.id }) { dl ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .then(glassCardModifier(cornerRadius = 18.dp, isActive = dl.status == "DOWNLOADING")),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dl.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val speedStr =
                                        if (dl.status == "DOWNLOADING" && dl.speedBytesPerSec > 0) {
                                            " • ${formatBytes(dl.speedBytesPerSec, s.unknownSize)}/s"
                                        } else {
                                            ""
                                        }
                                    Text(
                                        text =
                                            "${dl.qualityLabel} • ${formatBytes(dl.downloadedBytes, s.unknownSize)}" +
                                                (if (dl.totalBytes > 0) " / ${formatBytes(dl.totalBytes, s.unknownSize)}" else "") +
                                                speedStr,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                when (dl.status) {
                                    "DOWNLOADING", "QUEUED" -> {
                                        Row {
                                            if (dl.supportsResume) {
                                                IconButton(onClick = { onPause(dl) }) {
                                                    Icon(Icons.Default.Pause, contentDescription = s.pauseDesc, tint = ElectricCyan)
                                                }
                                            }
                                            if (dl.isLiveStream) {
                                                IconButton(onClick = { onStopAndSave(dl) }) {
                                                    Icon(
                                                        Icons.Default.FileDownload,
                                                        contentDescription = s.stopAndSaveDesc,
                                                        tint = EmeraldShield,
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { onCancel(dl) }) {
                                                Icon(Icons.Default.Cancel, contentDescription = s.cancelDownloadDesc, tint = RoseDanger)
                                            }
                                        }
                                    }

                                    "PAUSED" -> {
                                        Row {
                                            IconButton(onClick = { onResume(dl) }) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = s.resumeDesc, tint = EmeraldShield)
                                            }
                                            if (dl.isLiveStream) {
                                                IconButton(onClick = { onStopAndSave(dl) }) {
                                                    Icon(
                                                        Icons.Default.FileDownload,
                                                        contentDescription = s.stopAndSaveDesc,
                                                        tint = EmeraldShield,
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { onCancel(dl) }) {
                                                Icon(Icons.Default.Cancel, contentDescription = s.cancelDownloadDesc, tint = RoseDanger)
                                            }
                                        }
                                    }

                                    "COMPLETED" -> {
                                        Row {
                                            if (dl.localUri.isNotBlank() &&
                                                com.salisalvia.salviabrowxer.engine.DownloadFilePolicy
                                                    .isPreviewableMediaFile(dl.mimeType, dl.fileName)
                                            ) {
                                                IconButton(
                                                    onClick = { viewerTarget = dl },
                                                    modifier = Modifier.testTag("play_download_button"),
                                                ) {
                                                    Icon(
                                                        Icons.Default.PlayCircle,
                                                        contentDescription = ViewerStrings.playInApp(s.isPersian),
                                                        tint = EmeraldShield,
                                                    )
                                                }
                                            }
                                            if (dl.localUri.isNotBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        // FileProvider/MediaStore URI only; raw file:// would crash on API 24+.
                                                        val intent =
                                                            com.salisalvia.salviabrowxer.engine.DownloadFileAccess.openIntent(
                                                                context,
                                                                dl.localUri,
                                                                dl.mimeType,
                                                                dl.fileName,
                                                            )
                                                        val opened =
                                                            intent != null && runCatching { context.startActivity(intent) }.isSuccess
                                                        if (!opened) {
                                                            android.widget.Toast
                                                                .makeText(
                                                                    context,
                                                                    s.toastOpenFileFailed,
                                                                    android.widget.Toast.LENGTH_SHORT,
                                                                ).show()
                                                        }
                                                    },
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.OpenInNew,
                                                        contentDescription = s.openFileDesc,
                                                        tint = EmeraldShield,
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        com.salisalvia.salviabrowxer.engine.DownloadFileAccess
                                                            .shareIntent(
                                                                context,
                                                                dl.localUri,
                                                                dl.mimeType,
                                                                dl.fileName,
                                                            )?.let { share -> runCatching { context.startActivity(share) } }
                                                    },
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = s.ctxShareLink, tint = ElectricCyan)
                                                }
                                            }
                                            IconButton(
                                                onClick = { renameTarget = dl },
                                                modifier = Modifier.testTag("rename_download_button"),
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = s.renameDownloadDesc)
                                            }
                                            IconButton(onClick = { onDelete(dl) }) {
                                                Icon(Icons.Default.Delete, contentDescription = s.deleteButton)
                                            }
                                        }
                                    }

                                    else -> {
                                        Row {
                                            IconButton(onClick = { onResume(dl) }) {
                                                Icon(Icons.Default.Refresh, contentDescription = s.retryDesc, tint = ElectricCyan)
                                            }
                                            IconButton(onClick = { onDelete(dl) }) {
                                                Icon(Icons.Default.Delete, contentDescription = s.deleteButton)
                                            }
                                        }
                                    }
                                }
                            }

                            if (dl.status == "DOWNLOADING" || dl.status == "QUEUED" || dl.status == "PAUSED") {
                                val progress =
                                    if (dl.totalBytes > 0L) {
                                        (dl.downloadedBytes.toFloat() / dl.totalBytes.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        null
                                    }
                                if (progress != null) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    )
                                }
                                if (dl.status == "PAUSED") {
                                    Text(s.pausedResumeHint, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                                }
                            } else {
                                val statusColor =
                                    when (dl.status) {
                                        "COMPLETED" -> EmeraldShield
                                        "FAILED" -> RoseDanger
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                val statusText =
                                    when (dl.status) {
                                        "COMPLETED" -> s.downloadCompletedText
                                        "FAILED" -> s.downloadFailedText
                                        else -> s.downloadCancelledText
                                    }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = if (dl.status == "COMPLETED") Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        RenameDownloadDialog(
            currentName = target.fileName,
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                onRename(target, name)
                renameTarget = null
            },
        )
    }

    // In-app viewer for finished media: video/audio through the platform player and images
    // through a zoomable viewer, with the real file deletable straight from playback. The
    // position callback fires from the player's own disposal, so it always carries the
    // latest position even when the viewer closes from the back gesture or the scrim.
    viewerTarget?.let { target ->
        SalviaMediaViewerDialog(
            uri = target.localUri,
            fileName = target.fileName,
            mimeType = target.mimeType,
            onDismiss = { viewerTarget = null },
            onPlaybackPosition = { position ->
                playbackPositions[target.id] = position
                onRecordMediaPosition(target.fileName, target.localUri, target.mimeType, position.toLong())
            },
            startPositionMs = playbackPositions[target.id] ?: 0,
            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
            onDelete = {
                onDelete(target)
                viewerTarget = null
            },
            onShare = {
                com.salisalvia.salviabrowxer.engine.DownloadFileAccess
                    .shareIntent(context, target.localUri, target.mimeType, target.fileName)
                    ?.let { share -> runCatching { context.startActivity(share) } }
            },
            onOpenExternal = {
                val intent =
                    com.salisalvia.salviabrowxer.engine.DownloadFileAccess.openIntent(
                        context,
                        target.localUri,
                        target.mimeType,
                        target.fileName,
                    )
                val opened = intent != null && runCatching { context.startActivity(intent) }.isSuccess
                if (!opened) {
                    android.widget.Toast
                        .makeText(context, s.toastOpenFileFailed, android.widget.Toast.LENGTH_SHORT)
                        .show()
                }
            },
        )
    }
}

@Composable
private fun DownloadsToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: DownloadStatusFilter,
    onFilterChange: (DownloadStatusFilter) -> Unit,
) {
    val s = LocalAppStrings.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text(s.downloadsSearchHint) },
            shape = RoundedCornerShape(14.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("downloads_search_field"),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
        ) {
            DownloadStatusFilter.entries.forEach { entry ->
                val label =
                    when (entry) {
                        DownloadStatusFilter.ALL -> s.downloadsFilterAll
                        DownloadStatusFilter.ACTIVE -> s.downloadsFilterActive
                        DownloadStatusFilter.PAUSED -> s.downloadsFilterPaused
                        DownloadStatusFilter.COMPLETED -> s.downloadsFilterCompleted
                        DownloadStatusFilter.FAILED -> s.downloadsFilterFailed
                    }
                FilterChip(
                    selected = filter == entry,
                    onClick = { onFilterChange(entry) },
                    label = { Text(label) },
                    modifier =
                        Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("downloads_filter_${entry.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
private fun RenameDownloadDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val s = LocalAppStrings.current
    var draft by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = cosmicCardSurfaceColor(elevated = true),
        title = { Text(s.renameDownloadTitle) },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                label = { Text(s.renameDownloadLabel) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("rename_download_field"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(draft) },
                enabled = draft.isNotBlank(),
                modifier = Modifier.testTag("rename_download_confirm"),
            ) { Text(s.renameDownloadSave) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.dialogCancel) } },
    )
}

@Suppress("CyclomaticComplexMethod", "FunctionNaming", "LongMethod")
@Composable
fun BookmarksSheet(
    bookmarks: List<BookmarkEntity>,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (String, String, Boolean) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onExportBookmarks: () -> Unit = {},
    onImportBookmarks: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val s = LocalAppStrings.current
    var showAddDialog by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var folderId by remember { mutableStateOf<Long?>(null) }
    val path = remember(bookmarks, folderId) { BookmarkFolders.folderPath(bookmarks, folderId) }
    // Search is pure and offline (BookmarkSearch: title/URL/category, Locale.ROOT);
    // it filters the loaded list only and always covers every folder.
    val searchResults = remember(bookmarks, query) { BookmarkSearch.apply(bookmarks, query) }
    val isSearching = query.trim().isNotEmpty()
    val visibleItems = if (isSearching) searchResults else BookmarkFolders.childrenOf(bookmarks, folderId)
    BackHandler {
        if (folderId != null) {
            folderId = path.getOrNull(path.size - 2)?.id
        } else {
            onDismiss()
        }
    }

    FullSheetScaffold(
        title = String.format(s.bookmarksTitleFormat, bookmarks.size),
        icon = Icons.Default.Bookmark,
        onDismiss = onDismiss,
        trailingAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onImportBookmarks) {
                    Icon(Icons.Default.FileDownload, contentDescription = s.bookmarksImportAction)
                }
                IconButton(onClick = onExportBookmarks) {
                    Icon(Icons.Default.FileUpload, contentDescription = s.bookmarksExportAction)
                }
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = s.addBookmarkDesc)
                }
            }
        },
    ) {
        if (bookmarks.isEmpty()) {
            EmptyStateBox(
                icon = Icons.Default.Bookmark,
                title = s.bookmarksEmptyTitle,
                subtitle = s.bookmarksEmptySubtitle,
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(s.bookmarksSearchPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = s.clearUrlDesc)
                            }
                        }
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("bookmarks_search_field"),
                )

                if (path.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = { folderId = path.getOrNull(path.size - 2)?.id }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = s.bookmarksFolderBackAction,
                            )
                        }
                        Text(
                            text = path.joinToString(" / ") { it.title },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (visibleItems.isEmpty()) {
                    if (isSearching) {
                        Text(
                            text = s.bookmarksNoMatchTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
                        )
                    } else {
                        EmptyStateBox(
                            icon = Icons.Default.Bookmark,
                            title = s.bookmarksEmptyTitle,
                            subtitle = s.bookmarksEmptySubtitle,
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(visibleItems, key = { it.id }) { bm ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .then(glassCardModifier(cornerRadius = 16.dp))
                                        .clickable {
                                            if (bm.isFolder) {
                                                query = ""
                                                folderId = bm.id
                                            } else {
                                                onOpenUrl(bm.url)
                                                onDismiss()
                                            }
                                        },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    if (bm.isFolder) {
                                        Icon(
                                            Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            bm.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (bm.isFolder) {
                                            Text(
                                                text =
                                                    String.format(
                                                        s.bookmarksFolderItemsFormat,
                                                        BookmarkFolders.bookmarkCount(bookmarks, bm.id),
                                                    ),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        } else {
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = bm.url,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    if (bm.isFolder) {
                                        Text(
                                            "\u203a",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = s.removeBookmarkDesc)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var pinned by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = cosmicCardSurfaceColor(elevated = true),
            title = { Text(s.newBookmarkDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(s.bookmarkTitleLabel) },
                        singleLine = true,
                    )
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(s.bookmarkUrlLabel) }, singleLine = true)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(s.pinStartPageLabel)
                        SalviaSwitch(checked = pinned, onCheckedChange = { pinned = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddBookmark(title, url, pinned)
                        showAddDialog = false
                    },
                    enabled = url.isNotBlank(),
                ) { Text(s.saveButton) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(s.cancelButton) }
            },
        )
    }
}

@Composable
fun HistorySheet(
    history: List<HistoryEntity>,
    onOpenUrl: (String) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
    useJalaliDates: Boolean = true,
    usePersianDigits: Boolean = false,
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    // Grouping and search are pure and offline: the sheet never queries a network or a server.
    val entries =
        remember(history) {
            history.map {
                HistoryGrouping.Entry(id = it.id, title = it.title, url = it.url, visitedAt = it.visitedAt)
            }
        }
    val visibleEntries = remember(entries, query) { HistoryGrouping.search(entries, query, limit = 1_000) }
    val sections = remember(visibleEntries) { HistoryGrouping.groupByDay(visibleEntries) }

    FullSheetScaffold(
        title = String.format(s.historyTitleFormat, history.size),
        icon = Icons.Default.History,
        onDismiss = onDismiss,
        trailingAction = {
            if (history.isNotEmpty()) {
                IconButton(onClick = onClearAll) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = s.clearHistoryDesc, tint = RoseDanger)
                }
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (history.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(s.historySearchPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = s.clearUrlDesc)
                            }
                        }
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("history_search_field"),
                )
            }

            if (visibleEntries.isEmpty()) {
                EmptyStateBox(
                    icon = Icons.Default.History,
                    title = s.historyEmptyTitle,
                    subtitle = s.historyEmptySubtitle,
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    sections.forEach { section ->
                        item(key = "history_day_${section.dayStartMillis}") {
                            Text(
                                text =
                                    when {
                                        section.isToday -> {
                                            s.historyTodayLabel
                                        }

                                        section.isYesterday -> {
                                            s.historyYesterdayLabel
                                        }

                                        else -> {
                                            LocaleFormatting.formatDate(
                                                section.dayStartMillis,
                                                useJalali = useJalaliDates,
                                                usePersianDigits = usePersianDigits,
                                            )
                                        }
                                    },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ElectricCyan,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            )
                        }
                        items(section.entries, key = { it.id }) { item ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .then(glassCardModifier(cornerRadius = 16.dp))
                                        .clickable {
                                            onOpenUrl(item.url)
                                            onDismiss()
                                        },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                            Text(
                                                item.url,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteItem(item.id) }) {
                                        Icon(Icons.Default.Close, contentDescription = s.deleteButton)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteInfoSheet(
    tab: BrowserTab,
    adBlockEnabled: Boolean,
    isSiteWhitelisted: Boolean,
    onToggleSiteAdBlock: (String) -> Unit,
    onToggleDesktopMode: () -> Unit,
    onDismiss: () -> Unit,
    sslCert: SslCertSummary? = null,
    siteTotalBlocked: Int = 0,
    usePersianDigits: Boolean = false,
    passkeyStatus: com.salisalvia.salviabrowxer.engine.PasskeyTabSnapshot? = null,
    onRequestIncognitoPasskey: () -> Unit = {},
    onRevokeIncognitoPasskey: () -> Unit = {},
    onOpenPasskeySettings: () -> Unit = {},
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    val host = remember(tab.url) { runCatching { Uri.parse(tab.url).host.orEmpty() }.getOrDefault("") }
    val shieldActiveForSite = adBlockEnabled && !isSiteWhitelisted

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = true),
        shape = SalviaTokens.Shapes.Sheet,
        scrimColor = SalviaTokens.Colors.Scrim,
        dragHandle = { SalviaSheetDragHandle() },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    imageVector = if (tab.isSecureHttps || tab.isStartPage) Icons.Default.Lock else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (tab.isSecureHttps || tab.isStartPage) EmeraldShield else MaterialTheme.colorScheme.tertiary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =
                            if (tab.isStartPage) {
                                if (tab.isIncognito) s.incognitoStartTitle else s.startPageTitle
                            } else {
                                tab.title
                            },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            if (tab.isStartPage) {
                                s.secureEnvLabel
                            } else if (tab.isSecureHttps) {
                                s.httpsValidLabel
                            } else {
                                s.httpUnencryptedLabel
                            },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (tab.isSecureHttps || tab.isStartPage) EmeraldShield else MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            Surface(
                shape = SalviaTokens.Shapes.Card,
                color = cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = false),
                border = BorderStroke(1.dp, cosmicHairlineColor(tab.isIncognito)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tab.blockedAdsCount.toString(), style = MaterialTheme.typography.titleLarge, color = EmeraldShield)
                        Text(s.statAdsBlocked, style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tab.blockedTrackersCount.toString(), style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        Text(s.statTrackersBlocked, style = MaterialTheme.typography.labelSmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text =
                                if (shieldActiveForSite) {
                                    s.statusActive
                                } else if (isSiteWhitelisted) {
                                    s.statusPaused
                                } else {
                                    s.statusOff
                                },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (shieldActiveForSite) EmeraldShield else MaterialTheme.colorScheme.tertiary,
                        )
                        Text(s.adBlockerLabel, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (!tab.isStartPage && host.isNotBlank()) {
                Surface(
                    shape = SalviaTokens.Shapes.Tile,
                    color = cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = false),
                    border = BorderStroke(1.dp, cosmicHairlineColor(tab.isIncognito)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = s.siteAdBlockerTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text =
                                    if (isSiteWhitelisted) {
                                        String.format(
                                            s.siteAdBlockerPausedFormat,
                                            host,
                                        )
                                    } else {
                                        String.format(s.siteAdBlockerActiveFormat, host)
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SalviaSwitch(
                            checked = shieldActiveForSite,
                            onCheckedChange = {
                                onToggleSiteAdBlock(host)
                                onDismiss()
                            },
                            modifier = Modifier.testTag("site_adblock_shield_switch"),
                        )
                    }
                }
            }

            if (sslCert != null && !tab.isStartPage) {
                Surface(
                    shape = SalviaTokens.Shapes.Tile,
                    color = cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = false),
                    border = BorderStroke(1.dp, cosmicHairlineColor(tab.isIncognito)),
                    modifier = Modifier.fillMaxWidth().testTag("site_ssl_cert_card"),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            u.sslCertSection,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldShield,
                        )
                        if (sslCert.issuedTo.isNotBlank()) {
                            Text("${u.sslIssuedTo}: ${sslCert.issuedTo}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (sslCert.issuedBy.isNotBlank()) {
                            Text("${u.sslIssuedBy}: ${sslCert.issuedBy}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (sslCert.validFrom.isNotBlank() || sslCert.validTo.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "${u.sslValidRange}: ${sslCert.validFrom} → ${sslCert.validTo}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (siteTotalBlocked > 0 && !tab.isStartPage) {
                Text(
                    text = "${u.siteBlockedLabel}: ${LocaleFormatting.formatNumber(siteTotalBlocked, usePersianDigits)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                )
            }

            if (passkeyStatus != null && !tab.isStartPage) {
                val pkColor =
                    when (passkeyStatus.status) {
                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.READY,
                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.INCOGNITO_ALLOWED_SESSION,
                        -> EmeraldShield

                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.INCOGNITO_APPROVAL_REQUIRED,
                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.BLOCKED_INSECURE_HTTP,
                        -> MaterialTheme.colorScheme.tertiary

                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                val pkTitle =
                    if (s.isPersian) "کلید عبور (Passkey / WebAuthn)" else "Passkeys (WebAuthn)"
                val pkSubtitle =
                    when (passkeyStatus.status) {
                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.READY -> {
                            val modeLabel = passkeyStatus.effectiveMode?.name ?: "BROWSER"
                            if (s.isPersian) {
                                "فعال روی HTTPS • حالت WebView: $modeLabel"
                            } else {
                                "Ready on HTTPS • WebView mode: $modeLabel"
                            }
                        }

                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.INCOGNITO_ALLOWED_SESSION -> {
                            if (s.isPersian) {
                                "مجاز فقط برای همین تب ناشناس و این دامنه (موقت)"
                            } else {
                                "Allowed for this Incognito tab & origin only (ephemeral)"
                            }
                        }

                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.INCOGNITO_APPROVAL_REQUIRED -> {
                            if (s.isPersian) {
                                "در تب ناشناس مسدود است — نیازمند تایید صریح شما"
                            } else {
                                "Blocked in Incognito until you explicitly approve"
                            }
                        }

                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.BLOCKED_INSECURE_HTTP -> {
                            if (s.isPersian) {
                                "مسدود به‌دلیل اتصال ناامن HTTP (فقط HTTPS)"
                            } else {
                                "Blocked on insecure HTTP (HTTPS required)"
                            }
                        }

                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.DISABLED_BY_USER -> {
                            if (s.isPersian) {
                                "در تنظیمات مرورگر غیرفعال شده است"
                            } else {
                                "Disabled in browser settings"
                            }
                        }

                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.WEBVIEW_UNSUPPORTED -> {
                            if (s.isPersian) {
                                "نسخه WebView دستگاه از WebAuthn پشتیبانی نمی‌کند"
                            } else {
                                "Device WebView does not support WebAuthn"
                            }
                        }

                        com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.START_PAGE -> {
                            ""
                        }
                    }
                Surface(
                    shape = SalviaTokens.Shapes.Tile,
                    color = cosmicCardSurfaceColor(isIncognito = tab.isIncognito, elevated = false),
                    border = BorderStroke(1.dp, cosmicHairlineColor(tab.isIncognito)),
                    modifier = Modifier.fillMaxWidth().testTag("site_passkey_card"),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = pkTitle,
                                tint = pkColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pkTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    text = pkSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pkColor,
                                )
                            }
                        }
                        when (passkeyStatus.status) {
                            com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.INCOGNITO_APPROVAL_REQUIRED -> {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onRequestIncognitoPasskey()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("site_passkey_enable_incognito"),
                                ) {
                                    Text(if (s.isPersian) "فعال‌سازی موقت در این تب" else "Enable for This Session")
                                }
                            }

                            com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.INCOGNITO_ALLOWED_SESSION -> {
                                OutlinedButton(
                                    onClick = {
                                        onRevokeIncognitoPasskey()
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("site_passkey_revoke_incognito"),
                                ) {
                                    Text(if (s.isPersian) "لغو دسترسی این نشست" else "Revoke Session Access")
                                }
                            }

                            com.salisalvia.salviabrowxer.engine.PasskeyTabStatus.DISABLED_BY_USER -> {
                                TextButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenPasskeySettings()
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(if (s.isPersian) "مدیریت در تنظیمات" else "Open Settings")
                                }
                            }

                            else -> {
                                Unit
                            }
                        }
                    }
                }
            }

            if (!tab.isStartPage && host.isNotBlank() && shieldActiveForSite) {
                OutlinedButton(
                    onClick = {
                        onToggleSiteAdBlock(host)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("site_broken_pause_button"),
                ) {
                    Text(u.siteBrokenPause)
                }
            }

            OutlinedButton(
                onClick = {
                    onToggleDesktopMode()
                    onDismiss()
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("site_toggle_desktop_button"),
            ) {
                Text(if (tab.isDesktopMode) s.switchToMobileView else s.switchToDesktopView)
            }
        }
    }
}

@Composable
fun SettingsSheet(
    settings: BrowserSettings,
    customAdRules: List<AdBlockRuleEntity>,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleTrackerBlock: (Boolean) -> Unit,
    onToggleHttpsUpgrade: (Boolean) -> Unit,
    onToggleIncognito3pCookies: (Boolean) -> Unit,
    onToggleJavaScript: (Boolean) -> Unit,
    onToggleDoNotTrack: (Boolean) -> Unit,
    onToggleCookieBanner: (Boolean) -> Unit,
    onToggleMediaDetection: (Boolean) -> Unit,
    onTogglePullToRefresh: (Boolean) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onSelectStartupBehavior: (StartupBehavior) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onAddAdRule: (String, Boolean) -> Unit,
    onDeleteAdRule: (Long) -> Unit,
    onSaveHomepage: (String) -> Unit,
    onToggleIncognitoSecureScreen: (Boolean) -> Unit,
    onToggleIncognitoHideFromRecents: (Boolean) -> Unit,
    onSetTextZoomPercent: (Int) -> Unit,
    onRequestDefaultBrowser: () -> Unit,
    isDefaultBrowser: Boolean,
    onClearAllBrowsingData: () -> Unit,
    onDismiss: () -> Unit,
    onToggleBottomAddressBar: (Boolean) -> Unit = {},
    onToggleHttpsOnly: (Boolean) -> Unit = {},
    onToggleAntiFingerprint: (Boolean) -> Unit = {},
    onTogglePersianDigits: (Boolean) -> Unit = {},
    onToggleJalaliDates: (Boolean) -> Unit = {},
    onToggleBackgroundMedia: (Boolean) -> Unit = {},
    onToggleVaultBiometric: (Boolean) -> Unit = {},
    onSelectDohProvider: (DohProvider) -> Unit = {},
    onOpenPasswordVault: () -> Unit = {},
    onOpenEncryptedBackup: () -> Unit = {},
    onOpenFilterSubscriptions: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onTogglePasskeys: (Boolean) -> Unit = {},
    passkeysSupported: Boolean = false,
) {
    BackHandler(onBack = onDismiss)
    val s = LocalAppStrings.current
    val u = remember(s.isPersian) { UpgradeStrings(s.isPersian) }
    var searchQuery by remember { mutableStateOf("") }
    var showNetworkCallsDialog by remember { mutableStateOf(false) }
    var newRuleText by remember { mutableStateOf("") }
    var newRuleIsWhitelist by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    fun matches(vararg keywords: String): Boolean {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) return true
        return keywords.any { it.lowercase().contains(q) }
    }

    FullSheetScaffold(
        title = s.settingsTitle,
        icon = Icons.Default.Settings,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(u.settingsSearchHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = s.clearUrlDesc)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("settings_search_input"),
            )

            val showUpgrades =
                matches(
                    u.sectionUpgradesTitle,
                    u.vaultTitle,
                    u.backupTitle,
                    u.filtersTitle,
                    u.settingBottomBar,
                    u.settingHttpsOnly,
                    u.settingAntiFp,
                    u.vaultBiometricToggle,
                    u.settingPersianDigits,
                    u.settingJalaliDates,
                    u.settingBgMedia,
                    u.settingDoh,
                    u.onboardReplay,
                    u.networkCallsTitle,
                    "password",
                    "vault",
                    "backup",
                    "filter",
                    "dns",
                    "doh",
                    "jalali",
                    "persian",
                    "bottom",
                    "biometric",
                    "passkey",
                    "webauthn",
                    "کلید عبور",
                    "پسکی",
                )
            val showLanguage =
                matches(
                    s.settingsLanguageSection,
                    "language",
                    "english",
                    "persian",
                    "farsi",
                    "زبان",
                    "فارسی",
                )
            val showPrivacy =
                matches(
                    s.settingsPrivacySection,
                    s.settingAdBlockTitle,
                    s.settingTrackerTitle,
                    s.settingHttpsTitle,
                    s.settingIncognitoCookieTitle,
                    s.settingDntTitle,
                    s.settingCookieBannerTitle,
                    s.settingMediaDetectionTitle,
                    s.settingJsTitle,
                    s.settingPullToRefreshTitle,
                    "privacy",
                    "adblock",
                    "tracker",
                    "cookie",
                    "javascript",
                    "media",
                    "https",
                )
            val showIncognito =
                matches(
                    s.settingsIncognitoSection,
                    s.settingSecureScreenTitle,
                    s.settingHideRecentsTitle,
                    "incognito",
                    "private",
                    "screenshot",
                    "recents",
                    "ناشناس",
                )
            val showSearchEngine =
                matches(
                    s.settingsSearchEngineSection,
                    "search",
                    "engine",
                    "google",
                    "duckduckgo",
                    "bing",
                    "brave",
                    "جستجو",
                )
            val showStartup =
                matches(
                    s.settingsStartupSection,
                    settings.homepageUrl,
                    "startup",
                    "home",
                    "homepage",
                    "شروع",
                    "خانه",
                )
            val showTheme =
                matches(
                    s.settingsThemeSection,
                    "theme",
                    "dark",
                    "light",
                    "amoled",
                    "material",
                    "zoom",
                    "font",
                    "تم",
                    "تاریک",
                    "روشن",
                )
            val showCustomRules =
                matches(
                    s.settingsCustomRulesSection,
                    s.customRuleHint,
                    "rule",
                    "filter",
                    "whitelist",
                    "block",
                    "قانون",
                )
            val showDefaultBrowser =
                matches(
                    s.settingsDefaultBrowserTitle,
                    s.settingsDefaultBrowserSub,
                    "default",
                    "browser",
                    "پیش‌فرض",
                )
            val showClearAll =
                matches(
                    s.clearAllDataButton,
                    "clear",
                    "delete",
                    "wipe",
                    "cache",
                    "history",
                    "پاک",
                    "حذف",
                )
            val anyMatched =
                showUpgrades || showLanguage || showPrivacy || showIncognito ||
                    showSearchEngine || showStartup || showTheme || showCustomRules ||
                    showDefaultBrowser || showClearAll

            if (!anyMatched && searchQuery.isNotBlank()) {
                Text(
                    text = if (s.isPersian) "تنظیمی مطابق جستجوی شما پیدا نشد." else "No settings match your search.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                )
            }

            if (showUpgrades) {
                SectionTitle(u.sectionUpgradesTitle)
                OutlinedButton(
                    onClick = onOpenPasswordVault,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_open_vault_button"),
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(u.vaultTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenEncryptedBackup,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_open_backup_button"),
                ) {
                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(u.backupTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenFilterSubscriptions,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_open_filters_button"),
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(u.filtersTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SettingsSwitchRow(
                    u.settingBottomBar,
                    if (u.isFa) "قرارگیری نوار آدرس برای استفاده یک‌دستی" else "Move address bar for one-handed reach",
                    settings.bottomAddressBar,
                    onToggleBottomAddressBar,
                )
                SettingsSwitchRow(
                    u.settingHttpsOnly,
                    if (u.isFa) "مسدودسازی بازگشت بی‌صدا به HTTP ناامن" else "Block silent fallback to unencrypted HTTP",
                    settings.httpsOnlyMode,
                    onToggleHttpsOnly,
                )
                SettingsSwitchRow(
                    u.settingAntiFp,
                    if (u.isFa) "افزودن نویز کنترل‌شده به Canvas/Audio و نرمال‌سازی navigator" else "Per-session Canvas/Audio farbling & navigator normalization",
                    settings.antiFingerprintEnabled,
                    onToggleAntiFingerprint,
                )
                SettingsSwitchRow(
                    u.vaultBiometricToggle,
                    if (u.isFa) "درخواست رمز دستگاه پیش از نمایش خزانه" else "Require device lock before opening vault",
                    settings.vaultBiometricEnabled,
                    onToggleVaultBiometric,
                )
                SettingsSwitchRow(
                    title = if (u.isFa) "پشتیبانی از کلید عبور (Passkeys)" else "Passkeys (WebAuthn)",
                    subtitle =
                        when {
                            !settings.passkeysEnabled -> {
                                if (u.isFa) "غیرفعال — درخواست‌های ورود بدون رمز مسدود می‌شوند" else "Disabled — WebAuthn requests are blocked"
                            }

                            passkeysSupported -> {
                                if (u.isFa) "آماده روی HTTPS (در تب ناشناس فقط با تایید صریح)" else "Ready on HTTPS (Incognito requires consent)"
                            }

                            else -> {
                                if (u.isFa) "نیازمند به‌روزرسانی Android System WebView" else "Requires an updated Android System WebView"
                            }
                        },
                    checked = settings.passkeysEnabled,
                    onCheckedChange = onTogglePasskeys,
                    switchTestTag = "settings_passkeys_switch",
                )
                SettingsSwitchRow(
                    u.settingBgMedia,
                    if (u.isFa) "ادامه پخش صدا/ویدیو پس از خروج از صفحه" else "Keep audio/video playing when app stops",
                    settings.mediaBackgroundPlayback,
                    onToggleBackgroundMedia,
                )
                SettingsSwitchRow(
                    u.settingPersianDigits,
                    if (u.isFa) "نمایش اعداد ۰ تا ۹ به‌صورت فارسی" else "Render counters and dates with Persian digits",
                    settings.persianDigitsEnabled,
                    onTogglePersianDigits,
                )
                SettingsSwitchRow(
                    u.settingJalaliDates,
                    if (u.isFa) "نمایش تاریخ شمسی در تاریخچه و فهرست مطالعه" else "Use Jalali calendar in history & reading list",
                    settings.jalaliDatesEnabled,
                    onToggleJalaliDates,
                )
                Text(u.settingDoh, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                DohProvider.entries.forEach { provider ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectDohProvider(provider) }
                                .padding(vertical = 2.dp),
                    ) {
                        RadioButton(selected = settings.dohProvider == provider, onClick = { onSelectDohProvider(provider) })
                        Text(provider.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onReplayOnboarding,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_replay_onboarding"),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(u.onboardReplay, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showNetworkCallsDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_network_calls_button"),
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(u.networkCallsTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showLanguage) {
                SectionTitle(s.settingsLanguageSection)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = settings.appLanguage == lang
                        if (selected) {
                            Button(
                                onClick = { onSelectLanguage(lang) },
                                shape = RoundedCornerShape(14.dp),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("language_option_${lang.code}"),
                            ) {
                                Text(lang.nativeLabel, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onSelectLanguage(lang) },
                                shape = RoundedCornerShape(14.dp),
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("language_option_${lang.code}"),
                            ) {
                                Text(lang.nativeLabel)
                            }
                        }
                    }
                }
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showPrivacy) {
                SectionTitle(s.settingsPrivacySection)
                SettingsSwitchRow(s.settingAdBlockTitle, s.settingAdBlockSub, settings.adBlockEnabled, onToggleAdBlock)
                SettingsSwitchRow(s.settingTrackerTitle, s.settingTrackerSub, settings.trackerBlockEnabled, onToggleTrackerBlock)
                SettingsSwitchRow(s.settingHttpsTitle, s.settingHttpsSub, settings.httpsUpgradeEnabled, onToggleHttpsUpgrade)
                SettingsSwitchRow(
                    s.settingIncognitoCookieTitle,
                    s.settingIncognitoCookieSub,
                    settings.blockThirdPartyCookiesIncognito,
                    onToggleIncognito3pCookies,
                )
                SettingsSwitchRow(s.settingDntTitle, s.settingDntSub, settings.doNotTrackEnabled, onToggleDoNotTrack)
                SettingsSwitchRow(
                    s.settingCookieBannerTitle,
                    s.settingCookieBannerSub,
                    settings.cookieBannerAutoReject,
                    onToggleCookieBanner,
                )
                SettingsSwitchRow(
                    s.settingMediaDetectionTitle,
                    s.settingMediaDetectionSub,
                    settings.mediaDetectionEnabled,
                    onToggleMediaDetection,
                )
                SettingsSwitchRow(s.settingJsTitle, s.settingJsSub, settings.javaScriptEnabled, onToggleJavaScript)
                SettingsSwitchRow(
                    s.settingPullToRefreshTitle,
                    s.settingPullToRefreshSub,
                    settings.pullToRefreshEnabled,
                    onTogglePullToRefresh,
                )
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showIncognito) {
                SectionTitle(s.settingsIncognitoSection)
                SettingsSwitchRow(
                    s.settingSecureScreenTitle,
                    s.settingSecureScreenSub,
                    settings.incognitoSecureScreen,
                    onToggleIncognitoSecureScreen,
                )
                SettingsSwitchRow(
                    s.settingHideRecentsTitle,
                    s.settingHideRecentsSub,
                    settings.incognitoHideFromRecents,
                    onToggleIncognitoHideFromRecents,
                )
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showSearchEngine) {
                SectionTitle(s.settingsSearchEngineSection)
                SearchEngine.entries.forEach { engine ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectSearchEngine(engine) }
                                .padding(vertical = 4.dp),
                    ) {
                        RadioButton(selected = settings.searchEngine == engine, onClick = { onSelectSearchEngine(engine) })
                        Text(s.searchEngineLabel(engine), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showStartup) {
                SectionTitle(s.settingsStartupSection)
                StartupBehavior.entries.forEach { behavior ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectStartupBehavior(behavior) }
                                .padding(vertical = 4.dp),
                    ) {
                        RadioButton(
                            selected = settings.startupBehavior == behavior,
                            onClick = { onSelectStartupBehavior(behavior) },
                        )
                        Text(s.startupLabel(behavior), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                HomepageEditor(currentUrl = settings.homepageUrl, onSave = onSaveHomepage)
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showTheme) {
                SectionTitle(s.settingsThemeSection)
                ThemePreference.entries.forEach { theme ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectTheme(theme) }
                                .padding(vertical = 4.dp),
                    ) {
                        RadioButton(
                            selected = settings.themePreference == theme,
                            onClick = { onSelectTheme(theme) },
                        )
                        Text(s.themeLabel(theme), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                TextZoomSetting(percent = settings.textZoomPercent, onPercentChange = onSetTextZoomPercent)
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showCustomRules) {
                SectionTitle(s.settingsCustomRulesSection)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newRuleText,
                        onValueChange = { newRuleText = it },
                        label = { Text(s.customRuleHint) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("custom_adrule_input"),
                    )
                    Button(
                        onClick = {
                            onAddAdRule(newRuleText, newRuleIsWhitelist)
                            newRuleText = ""
                        },
                        enabled = newRuleText.isNotBlank(),
                        modifier = Modifier.height(48.dp).testTag("add_adrule_button"),
                    ) {
                        Text(s.addButton)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(s.whitelistModeLabel, style = MaterialTheme.typography.bodySmall)
                    SalviaSwitch(checked = newRuleIsWhitelist, onCheckedChange = { newRuleIsWhitelist = it })
                }
                customAdRules.forEach { rule ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(cosmicCardSurfaceColor(elevated = false))
                                .border(0.8.dp, cosmicHairlineColor(), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val ruleTag = if (rule.isWhitelist) s.ruleWhitelistTag else s.ruleBlockTag
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "$ruleTag · ${rule.pattern}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        IconButton(onClick = { onDeleteAdRule(rule.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = s.deleteRuleDesc)
                        }
                    }
                }
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showDefaultBrowser) {
                SectionTitle(s.settingsDefaultBrowserTitle)
                Text(
                    s.settingsDefaultBrowserSub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onRequestDefaultBrowser,
                    enabled = !isDefaultBrowser,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("set_default_browser_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isDefaultBrowser) s.settingsDefaultBrowserActive else s.settingsDefaultBrowserButton)
                }
                PrismHairline(height = 1.dp, alpha = 0.35f)
            }

            if (showClearAll) {
                Button(
                    // Destructive and irreversible: always ask before wiping cookies, history and
                    // cache instead of clearing everything on a single accidental tap.
                    onClick = { showClearAllConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
                    shape = RoundedCornerShape(14.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_all_browsing_data_button"),
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.clearAllDataButton)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(glassCardModifier(cornerRadius = 18.dp, isActive = false))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                SalviaBrandLockup(
                    emblemSize = 48.dp,
                    wordmarkHeight = 30.dp,
                    subtitle = if (s.isPersian) "نسخه ۲.۵.۱ • بدون تلمتری" else "v2.5.1 • Zero Telemetry",
                )
            }
        }
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = cosmicCardSurfaceColor(elevated = true),
            title = { Text(s.clearAllDataConfirmTitle) },
            text = { Text(s.clearAllDataConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAllBrowsingData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
                    modifier = Modifier.testTag("clear_all_browsing_data_confirm"),
                ) { Text(s.clearAllDataConfirmAction) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearAllConfirm = false },
                    modifier = Modifier.testTag("clear_all_browsing_data_cancel"),
                ) { Text(s.dialogCancel) }
            },
        )
    }

    if (showNetworkCallsDialog) {
        AlertDialog(
            onDismissRequest = { showNetworkCallsDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = cosmicCardSurfaceColor(elevated = true),
            title = { Text(u.networkCallsTitle) },
            text = { Text(u.networkCallsBody) },
            confirmButton = {
                TextButton(onClick = { showNetworkCallsDialog = false }) { Text(u.close) }
            },
        )
    }
}

@Composable
private fun FullSheetScaffold(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onDismiss: () -> Unit,
    trailingAction: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val s = LocalAppStrings.current
    CosmicSpaceBackdrop {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Transparent,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(40.dp)
                                    .clip(SalviaTokens.Shapes.Chip)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    .border(1.dp, cosmicHairlineColor(), SalviaTokens.Shapes.Chip),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        trailingAction()
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = s.closeDesc)
                        }
                    }
                }
                PrismHairline(height = 1.dp, alpha = 0.50f)
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun EmptyStateBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(76.dp)
                        .clip(SalviaTokens.Shapes.Card)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .border(1.dp, SalviaTokens.Colors.HairlineSoft, SalviaTokens.Shapes.Card),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SalviaSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
        )
    }
}
