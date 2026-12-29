package com.salisalvia.salviabrowxer.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salisalvia.salviabrowxer.ui.i18n.LocalAppStrings
import com.salisalvia.salviabrowxer.ui.theme.SalviaMotion
import com.salisalvia.salviabrowxer.ui.theme.SalviaTokens
import com.salisalvia.salviabrowxer.ui.theme.pressScale
import com.salisalvia.salviabrowxer.ui.theme.rememberReduceMotion
import com.salisalvia.salviabrowxer.ui.theme.rememberSalviaHaptics

@Composable
fun SalviaIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Int = 44,
) {
    val source = remember { MutableInteractionSource() }
    val bgColor = cosmicCardSurfaceColor(elevated = true)
    val borderColor = cosmicHairlineColor()
    Box(
        modifier =
            modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .pressScale(source, 0.92f)
                .clickable(
                    interactionSource = source,
                    indication = ripple(bounded = true, radius = 24.dp),
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(size.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun SalviaTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val bgColor = cosmicCardSurfaceColor()
    val borderColor = cosmicHairlineColor()
    Column(
        modifier =
            modifier
                .clip(SalviaTokens.Shapes.Tile)
                .background(bgColor)
                .border(1.dp, borderColor, SalviaTokens.Shapes.Tile)
                .pressScale(source)
                .clickable(
                    interactionSource = source,
                    indication = ripple(bounded = true),
                    onClick = onClick,
                ).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SalviaTokens.tint14(accent)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SalviaChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val accent = MaterialTheme.colorScheme.primary
    val unselectedBg = cosmicCardSurfaceColor(elevated = true)
    val unselectedBorder = cosmicHairlineColor()
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(SalviaTokens.Shapes.Chip)
                .pressScale(source)
                .clickable(
                    interactionSource = source,
                    indication = ripple(bounded = true),
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .clip(SalviaTokens.Shapes.Chip)
                    .background(if (selected) accent.copy(alpha = 0.18f) else unselectedBg)
                    .border(
                        1.dp,
                        if (selected) accent.copy(alpha = 0.62f) else unselectedBorder,
                        SalviaTokens.Shapes.Chip,
                    ).padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

@Composable
fun SalviaCard(
    modifier: Modifier = Modifier,
    isIncognito: Boolean = false,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.border(1.dp, cosmicHairlineColor(isIncognito), SalviaTokens.Shapes.Card),
        shape = SalviaTokens.Shapes.Card,
        color = cosmicCardSurfaceColor(isIncognito),
        content = content,
    )
}

@Composable
fun SalviaFloatingBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val borderBrush =
        if (isDark) {
            Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.10f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f),
                ),
            )
        } else {
            Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                ),
            )
        }
    Row(
        modifier =
            modifier
                .height(64.dp)
                .clip(SalviaTokens.Shapes.Pill)
                .background(cosmicCardSurfaceColor(elevated = true).copy(alpha = if (isDark) 0.94f else 0.98f))
                .border(1.dp, borderBrush, SalviaTokens.Shapes.Pill)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) { content() }
}

@Composable
fun SalviaSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val direction = LocalLayoutDirection.current
    val reduceMotion = rememberReduceMotion()
    val haptics = rememberSalviaHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val offTrackColor = if (isDark) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val onGradient =
        Brush.horizontalGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary),
        )
    val position by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reduceMotion) tween(SalviaMotion.Duration.Micro) else SalviaMotion.playful(),
        label = "salvia_switch_thumb",
    )
    val trackAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(if (reduceMotion) SalviaMotion.Duration.Micro else SalviaMotion.Duration.Short),
        label = "salvia_switch_track",
    )

    Box(
        modifier =
            modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .alpha(if (enabled) 1f else 0.45f)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    interactionSource = interactionSource,
                    indication = null,
                    onValueChange = {
                        haptics.tick()
                        onCheckedChange(it)
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 48.dp, height = 28.dp)
                    .drawBehind {
                        val trackRadius = CornerRadius(size.height / 2f)
                        drawRoundRect(
                            color = offTrackColor,
                            cornerRadius = trackRadius,
                        )
                        if (trackAlpha > 0f) {
                            drawRoundRect(
                                brush = onGradient,
                                cornerRadius = trackRadius,
                                alpha = trackAlpha,
                            )
                        }

                        val thumbHeight = 22.dp.toPx()
                        val thumbWidth = if (pressed && !reduceMotion) 28.dp.toPx() else thumbHeight
                        val logicalPosition = if (direction == LayoutDirection.Ltr) position else 1f - position
                        val startX = size.height / 2f
                        val endX = size.width - size.height / 2f
                        val centerX = startX + (endX - startX) * logicalPosition
                        drawRoundRect(
                            color = Color.White,
                            topLeft =
                                Offset(
                                    x = centerX - thumbWidth / 2f,
                                    y = (size.height - thumbHeight) / 2f,
                                ),
                            size = Size(thumbWidth, thumbHeight),
                            cornerRadius = CornerRadius(thumbHeight / 2f),
                        )
                    },
        )
    }
}

@Composable
fun SalviaSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .padding(vertical = 12.dp)
                .size(width = 42.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)),
    )
}

@Composable
fun SalviaSheetHeader(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SalviaIconButton(
            icon = Icons.Default.Close,
            contentDescription = strings.closeDesc,
            onClick = onClose,
        )
    }
}

@Composable
fun SalviaProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
    progressColor: Color = MaterialTheme.colorScheme.primary,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier = modifier.height(6.dp).fillMaxWidth()) {
        val stroke = size.height
        drawLine(
            color = trackColor,
            start = Offset(0f, stroke / 2f),
            end = Offset(size.width, stroke / 2f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val filledWidth = size.width * progress.coerceIn(0f, 1f)
        if (filledWidth > 0f) {
            val startX = if (isRtl) size.width else 0f
            val endX = if (isRtl) size.width - filledWidth else filledWidth
            drawLine(
                color = progressColor,
                start = Offset(startX, stroke / 2f),
                end = Offset(endX, stroke / 2f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun SalviaSegmented(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?> = emptyList(),
    itemTestTags: List<String?> = emptyList(),
) {
    val reduceMotion = rememberReduceMotion()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val safeIndex = selectedIndex.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
    val haptics = rememberSalviaHaptics()
    val containerBg = cosmicCardSurfaceColor()
    val containerBorder = cosmicHairlineColor()
    val indicatorFill = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f)
    val indicatorStroke = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val indicatorPosition by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = if (reduceMotion) tween(SalviaMotion.Duration.Micro) else SalviaMotion.move(SalviaMotion.Duration.SegmentSlide),
        label = "salvia_segment_indicator",
    )

    Row(
        modifier =
            modifier
                .selectableGroup()
                .clip(RoundedCornerShape(20.dp))
                .background(containerBg)
                .border(1.dp, containerBorder, RoundedCornerShape(20.dp))
                .padding(4.dp)
                .drawBehind {
                    if (labels.isNotEmpty()) {
                        val gap = 4.dp.toPx()
                        val segmentWidth = (size.width - gap * (labels.size - 1)) / labels.size
                        val logicalIndex = indicatorPosition.coerceIn(0f, (labels.size - 1).toFloat())
                        val left =
                            if (isRtl) {
                                size.width - segmentWidth - logicalIndex * (segmentWidth + gap)
                            } else {
                                logicalIndex * (segmentWidth + gap)
                            }
                        val topLeft = Offset(left, 0f)
                        val indicatorSize = Size(segmentWidth, size.height)
                        val radius = CornerRadius(16.dp.toPx())
                        drawRoundRect(
                            color = indicatorFill,
                            topLeft = topLeft,
                            size = indicatorSize,
                            cornerRadius = radius,
                        )
                        drawRoundRect(
                            color = indicatorStroke,
                            topLeft = topLeft,
                            size = indicatorSize,
                            cornerRadius = radius,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == safeIndex
            val source = remember(index) { MutableInteractionSource() }
            val itemTag = itemTestTags.getOrNull(index)
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .pressScale(source)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            interactionSource = source,
                            indication = ripple(bounded = true),
                        ) {
                            if (index != safeIndex) haptics.tick()
                            onSelect(index)
                        }.then(if (itemTag != null) Modifier.testTag(itemTag) else Modifier)
                        .padding(horizontal = 8.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    icons.getOrNull(index)?.let { icon ->
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        label,
                        fontSize = 13.sp,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SalviaKitPreviewContent(layoutDirection: LayoutDirection) {
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SalviaTokens.Colors.Bg,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SalviaSheetHeader(
                        title = if (layoutDirection == LayoutDirection.Rtl) "تنظیمات مرورگر" else "Browser settings",
                        subtitle = "SalviaBrowxer",
                        onClose = {},
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SalviaIconButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Close",
                            onClick = {},
                        )
                        SalviaChip(
                            label = if (layoutDirection == LayoutDirection.Rtl) "محافظت فعال" else "Protection on",
                            selected = true,
                            onClick = {},
                        )
                        SalviaChip(
                            label = if (layoutDirection == LayoutDirection.Rtl) "ناشناس" else "Incognito",
                            selected = false,
                            onClick = {},
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SalviaTile(
                            icon = Icons.Default.Bookmark,
                            label = if (layoutDirection == LayoutDirection.Rtl) "نشانک‌ها" else "Bookmarks",
                            accent = SalviaTokens.Colors.Cyan,
                            onClick = {},
                            modifier = Modifier.weight(1f),
                        )
                        SalviaTile(
                            icon = Icons.Default.Shield,
                            label = if (layoutDirection == LayoutDirection.Rtl) "حفاظت" else "Protection",
                            accent = SalviaTokens.Colors.Green,
                            onClick = {},
                            modifier = Modifier.weight(1f),
                        )
                    }
                    SalviaSegmented(
                        labels =
                            if (layoutDirection == LayoutDirection.Rtl) {
                                listOf("عادی", "ناشناس")
                            } else {
                                listOf("Normal", "Incognito")
                            },
                        selectedIndex = 0,
                        onSelect = {},
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            if (layoutDirection == LayoutDirection.Rtl) "مسدودسازی تبلیغات" else "Ad blocking",
                            color = SalviaTokens.Colors.TextPrimary,
                        )
                        SalviaSwitch(checked = true, onCheckedChange = {})
                    }
                    SalviaProgressTrack(progress = 0.68f)
                    SalviaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (layoutDirection == LayoutDirection.Rtl) "اتصال امن" else "Secure connection",
                                color = SalviaTokens.Colors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                if (layoutDirection == LayoutDirection.Rtl) {
                                    "محافظت این صفحه فعال است"
                                } else {
                                    "Protection is active for this page"
                                },
                                color = SalviaTokens.Colors.TextSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    SalviaFloatingBar(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SalviaIconButton(Icons.Default.Bookmark, "Bookmarks", {}, size = 40)
                            SalviaIconButton(Icons.Default.Shield, "Protection", {}, size = 40)
                            SalviaIconButton(Icons.Default.Close, "Close", {}, size = 40)
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Salvia • FA RTL • Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun SalviaKitPersianPreview() {
    SalviaKitPreviewContent(LayoutDirection.Rtl)
}

@Preview(name = "Salvia • EN LTR • Dark", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun SalviaKitEnglishPreview() {
    SalviaKitPreviewContent(LayoutDirection.Ltr)
}
