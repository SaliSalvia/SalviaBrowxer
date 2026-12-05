package com.salisalvia.salviabrowxer.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Design tokens shared by the SalviaBrowxer visual system. */
object SalviaTokens {
    object Colors {
        val Bg = Color(0xFF05070F)
        val Surface1 = Color(0xFF0A0F1E)
        val Surface2 = Color(0xFF101733)
        val Surface3 = Color(0xFF18213F)
        val TextPrimary = Color(0xFFF4F7FF)
        val TextSecondary = Color(0xFFA3AFCE)
        val TextTertiary = Color(0xFF6C7899)
        val Blue = Color(0xFF3B82F6)
        val Violet = Color(0xFF8B5CF6)
        val Cyan = Color(0xFF38BDF8)
        val Green = Color(0xFF34D399)
        val Amber = Color(0xFFFBBF24)
        val Rose = Color(0xFFFB7185)
        val Pink = Color(0xFFE879F9)
        val Scrim = Color(0xA802040A)
        val Hairline = Color(0x14FFFFFF)
        val HairlineSoft = Color(0x12FFFFFF)
    }

    fun tint14(color: Color) = color.copy(alpha = 0.14f)

    fun tint18(color: Color) = color.copy(alpha = 0.18f)

    val BrandGradient: Brush =
        Brush.linearGradient(
            colors = listOf(Colors.Blue, Colors.Violet),
            start = Offset.Zero,
            end = Offset.Infinite,
        )
    val ProgressGradient: Brush = Brush.horizontalGradient(listOf(Colors.Cyan, Colors.Blue))

    object Radius {
        val Chip = 14.dp
        val Tile = 20.dp
        val Card = 22.dp
        val Field = 26.dp
        val Search = 28.dp
        val Sheet = 28.dp
        val Pill = 32.dp
    }

    object Shapes {
        val Chip = RoundedCornerShape(Radius.Chip)
        val Tile = RoundedCornerShape(Radius.Tile)
        val Card = RoundedCornerShape(Radius.Card)
        val Field = RoundedCornerShape(Radius.Field)
        val Search = RoundedCornerShape(Radius.Search)
        val Sheet = RoundedCornerShape(topStart = Radius.Sheet, topEnd = Radius.Sheet)
        val Pill = RoundedCornerShape(Radius.Pill)
    }

    object Space {
        val Xs = 4.dp
        val Sm = 8.dp
        val Md = 12.dp
        val Lg = 16.dp
        val Xl = 20.dp
    }
}
