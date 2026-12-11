package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salisalvia.salviabrowxer.ui.PageLoadError
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens

/** Browser-owned error page for failed main-frame loads and renderer crashes. */
@Composable
fun BrowserErrorPage(
    error: PageLoadError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(76.dp)
                    .clip(SalviaTokens.Shapes.Card)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f))
                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.24f), SalviaTokens.Shapes.Card),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (error.isRendererCrash) Icons.Default.ErrorOutline else Icons.Default.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (error.isRendererCrash) s.errorPageCrashTitle else s.errorPageTitle,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        if (error.url.isNotBlank()) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
            ) {
                Text(
                    text = error.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = error.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onRetry,
            shape = SalviaTokens.Shapes.Tile,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(s.errorPageRetry, fontSize = 14.sp)
        }
    }
}

/** What the user long-pressed in a page. */
data class PageContextTarget(
    val linkUrl: String?,
    val imageUrl: String?,
)

/** Long-press menu for links and images, like the context menu of mobile Chrome/Firefox. */
@Composable
fun PageContextMenuDialog(
    target: PageContextTarget,
    isIncognito: Boolean,
    onOpenInNewTab: (String) -> Unit,
    onOpenInIncognitoTab: (String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onDownload: (String) -> Unit,
    onDismiss: () -> Unit,
    canOpenInIncognito: Boolean = true,
) {
    val s = LocalAppStrings.current
    val link = target.linkUrl
    val image = target.imageUrl
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SalviaTokens.Shapes.Card,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = link ?: image.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (link != null) {
                    if (!isIncognito) {
                        MenuAction(s.ctxOpenInNewTab) { onOpenInNewTab(link) }
                    }
                    if (canOpenInIncognito) {
                        MenuAction(s.ctxOpenInIncognitoTab) { onOpenInIncognitoTab(link) }
                    }
                    MenuAction(s.ctxCopyLink) { onCopy(link) }
                    MenuAction(s.ctxShareLink) { onShare(link) }
                    MenuAction(s.ctxDownloadLink) { onDownload(link) }
                }
                if (image != null) {
                    MenuAction(s.ctxOpenImage) {
                        if (isIncognito || !canOpenInIncognito) onOpenInNewTab(image) else onOpenInIncognitoTab(image)
                    }
                    MenuAction(s.ctxDownloadImage) { onDownload(image) }
                    MenuAction(s.ctxCopyImageLink) { onCopy(image) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.dialogCancel) } },
    )
}

@Composable
private fun MenuAction(
    label: String,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
    }
}

/** Confirmation before handing a navigation to another app (Chrome-style "Open in app?"). */
@Composable
fun ExternalAppDialog(
    targetLabel: String,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = SalviaTokens.Shapes.Card,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(s.externalAppTitle) },
        text = { Text(String.format(s.externalAppBodyFormat, targetLabel)) },
        confirmButton = { Button(onClick = onOpen) { Text(s.externalAppOpen) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.dialogCancel) } },
    )
}
