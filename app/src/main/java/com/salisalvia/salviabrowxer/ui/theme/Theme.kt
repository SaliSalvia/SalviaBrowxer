package com.salisalvia.salviabrowxer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val SalviaDarkColorScheme =
    darkColorScheme(
        primary = SalviaTokens.Colors.Blue,
        onPrimary = Color.White,
        primaryContainer = SalviaTokens.Colors.Blue.copy(alpha = 0.22f),
        onPrimaryContainer = SalviaTokens.Colors.TextPrimary,
        secondary = SalviaTokens.Colors.Violet,
        onSecondary = Color.White,
        secondaryContainer = SalviaTokens.Colors.Violet.copy(alpha = 0.22f),
        onSecondaryContainer = Color(0xFFE9DFFF),
        tertiary = SalviaTokens.Colors.Cyan,
        onTertiary = Color(0xFF031524),
        background = SalviaTokens.Colors.Bg,
        onBackground = SalviaTokens.Colors.TextPrimary,
        surface = SalviaTokens.Colors.Surface1,
        onSurface = SalviaTokens.Colors.TextPrimary,
        surfaceVariant = SalviaTokens.Colors.Surface2,
        onSurfaceVariant = SalviaTokens.Colors.TextSecondary,
        outline = SalviaTokens.Colors.Hairline,
        error = SalviaTokens.Colors.Rose,
        onError = Color.White,
    )

private val SalviaIncognitoColorScheme =
    darkColorScheme(
        primary = StealthViolet,
        onPrimary = Color(0xFF1F083A),
        primaryContainer = StealthVioletContainer,
        onPrimaryContainer = Color(0xFFF3E8FF),
        secondary = NebulaMagenta,
        onSecondary = Color(0xFF2A072E),
        secondaryContainer = ElectricCyanContainer,
        onSecondaryContainer = Color(0xFFE0F2FE),
        tertiary = ChromeSilver,
        onTertiary = Color(0xFF0F172A),
        background = IncognitoBg,
        onBackground = TextLight,
        surface = IncognitoSurface,
        onSurface = TextLight,
        surfaceVariant = IncognitoElevated,
        onSurfaceVariant = Color(0xFFC2B2E8),
        outline = Color(0xFF432F75),
        error = RoseDanger,
        onError = Color.White,
    )

private val SalviaLightColorScheme =
    lightColorScheme(
        primary = DeepCosmicPrimary,
        onPrimary = Color.White,
        primaryContainer = DeepCosmicContainer,
        onPrimaryContainer = Color(0xFF2E1065),
        secondary = Color(0xFF0284C7),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE0F2FE),
        onSecondaryContainer = Color(0xFF0C4A6E),
        tertiary = Color(0xFFB45309),
        onTertiary = Color.White,
        background = CloudBg,
        onBackground = TextDark,
        surface = CloudSurface,
        onSurface = TextDark,
        surfaceVariant = CloudElevated,
        onSurfaceVariant = TextDarkSecondary,
        outline = Color(0xFFD0CEE6),
        error = RoseDanger,
        onError = Color.White,
    )

private val SalviaAmoledColorScheme =
    darkColorScheme(
        primary = SalviaTokens.Colors.Blue,
        onPrimary = Color.White,
        primaryContainer = SalviaTokens.Colors.Blue.copy(alpha = 0.24f),
        onPrimaryContainer = SalviaTokens.Colors.TextPrimary,
        secondary = SalviaTokens.Colors.Violet,
        onSecondary = Color.White,
        secondaryContainer = SalviaTokens.Colors.Violet.copy(alpha = 0.22f),
        onSecondaryContainer = Color(0xFFE9DFFF),
        tertiary = SalviaTokens.Colors.Cyan,
        onTertiary = Color(0xFF031524),
        background = AmoledBg,
        onBackground = SalviaTokens.Colors.TextPrimary,
        surface = AmoledSurface,
        onSurface = SalviaTokens.Colors.TextPrimary,
        surfaceVariant = AmoledElevated,
        onSurfaceVariant = SalviaTokens.Colors.TextSecondary,
        outline = AmoledOutline,
        error = SalviaTokens.Colors.Rose,
        onError = Color.White,
    )

val NavaShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(14.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

@Composable
fun NavaBrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isIncognito: Boolean = false,
    useAmoled: Boolean = false,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme =
        when {
            isIncognito -> {
                SalviaIncognitoColorScheme
            }

            useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            useAmoled && darkTheme -> {
                SalviaAmoledColorScheme
            }

            darkTheme -> {
                SalviaDarkColorScheme
            }

            else -> {
                SalviaLightColorScheme
            }
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NavaTypography,
        shapes = NavaShapes,
        content = content,
    )
}
