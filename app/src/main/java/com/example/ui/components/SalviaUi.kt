package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SalviaMotion
import com.example.ui.theme.SalviaTokens
import com.example.ui.theme.pressScale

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
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(SalviaTokens.Colors.Surface2)
            .border(1.dp, SalviaTokens.Colors.Hairline, CircleShape)
            .pressScale(source, 0.92f)
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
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
    Column(
        modifier = modifier
            .clip(SalviaTokens.Shapes.Tile)
            .background(SalviaTokens.Colors.Surface1)
            .border(1.dp, SalviaTokens.Colors.HairlineSoft, SalviaTokens.Shapes.Tile)
            .pressScale(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SalviaTokens.tint14(accent)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium)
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
    Box(
        modifier = modifier
            .clip(SalviaTokens.Shapes.Chip)
            .background(if (selected) SalviaTokens.tint18(accent) else SalviaTokens.Colors.Surface3)
            .border(
                1.dp,
                if (selected) accent.copy(alpha = 0.58f) else SalviaTokens.Colors.HairlineSoft,
                SalviaTokens.Shapes.Chip,
            )
            .pressScale(source)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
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

@Composable
fun SalviaCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.border(1.dp, SalviaTokens.Colors.HairlineSoft, SalviaTokens.Shapes.Card),
        shape = SalviaTokens.Shapes.Card,
        color = SalviaTokens.Colors.Surface1,
        content = content,
    )
}

@Composable
fun SalviaFloatingBar(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(SalviaTokens.Shapes.Pill)
            .background(SalviaTokens.Colors.Surface2.copy(alpha = 0.96f))
            .border(1.dp, Color.White.copy(alpha = 0.09f), SalviaTokens.Shapes.Pill)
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
    val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
    val target = if (checked) 1f else 0f
    val position by animateFloatAsState(
        targetValue = target,
        animationSpec = SalviaMotion.playful(),
        label = "salvia_switch_thumb",
    )
    val active = SalviaTokens.Colors.Blue
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .drawBehind {
                drawRoundRect(
                    color = if (checked) active.copy(alpha = 0.42f) else SalviaTokens.Colors.Surface3,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                )
                val travel = size.width - size.height
                val logicalPosition = if (direction == androidx.compose.ui.unit.LayoutDirection.Ltr) position else 1f - position
                val x = size.height / 2f + travel * logicalPosition
                drawCircle(
                    color = Color.White,
                    radius = size.height / 2f - 3.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(x, size.height / 2f),
                )
            }
            .then(if (enabled) Modifier else Modifier),
    )
}

@Composable
fun SalviaSheetHeader(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
) {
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
            icon = androidx.compose.material.icons.Icons.Default.Close,
            contentDescription = null,
            onClick = onClose,
        )
    }
}

@Composable
fun SalviaProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = Color.White.copy(alpha = 0.08f),
    progressColor: Color = SalviaTokens.Colors.Blue,
) {
    Canvas(modifier = modifier.height(6.dp).fillMaxWidth()) {
        val stroke = size.height
        drawLine(trackColor, start = androidx.compose.ui.geometry.Offset(0f, stroke / 2), end = androidx.compose.ui.geometry.Offset(size.width, stroke / 2), strokeWidth = stroke, cap = StrokeCap.Round)
        val end = size.width * progress.coerceIn(0f, 1f)
        if (end > 0f) {
            drawLine(progressColor, start = androidx.compose.ui.geometry.Offset(0f, stroke / 2), end = androidx.compose.ui.geometry.Offset(end, stroke / 2), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun SalviaSegmented(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SalviaTokens.Colors.Surface1)
            .border(1.dp, SalviaTokens.Colors.HairlineSoft, RoundedCornerShape(20.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val source = remember(index) { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) SalviaTokens.Colors.Surface3 else Color.Transparent)
                    .border(
                        if (selected) 1.dp else 0.dp,
                        if (selected) SalviaTokens.Colors.Blue.copy(alpha = 0.45f) else Color.Transparent,
                        RoundedCornerShape(16.dp),
                    )
                    .pressScale(source)
                    .clickable(interactionSource = source, indication = null) { onSelect(index) }
                    .padding(horizontal = 8.dp, vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 13.sp, color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
            }
        }
    }
}
