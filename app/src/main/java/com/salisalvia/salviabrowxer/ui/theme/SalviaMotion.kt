package com.salisalvia.salviabrowxer.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object SalviaMotion {
    object Duration {
        const val Micro = 100
        const val Short = 180
        const val Medium = 280
        const val Long = 400
        const val Counter = 160
        const val CounterExit = 120
        const val SegmentSlide = 220
        const val MenuEnter = 180
        const val MenuStaggerStart = 40
        const val MenuStaggerStep = 20
        const val DetectionFlash = 600
        const val Quality = 160
        const val Progress = 160
    }

    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    fun <T> enter(ms: Int = Duration.Medium) = tween<T>(ms, easing = EmphasizedDecelerate)

    fun <T> exit(ms: Int = Duration.Short) = tween<T>(ms, easing = EmphasizedAccelerate)

    fun <T> move(ms: Int = Duration.Medium) = tween<T>(ms, easing = Standard)

    fun <T> settle() = spring<T>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    fun <T> playful() = spring<T>(dampingRatio = 0.60f, stiffness = Spring.StiffnessMedium)

    fun <T> press() = spring<T>(dampingRatio = 0.70f, stiffness = Spring.StiffnessHigh)
}

@Composable
fun rememberReduceMotion(): Boolean {
    val appContext = LocalContext.current.applicationContext
    val reduceMotion by produceState(
        initialValue = isSystemReduceMotionEnabled(appContext),
        key1 = appContext,
    ) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    value = isSystemReduceMotionEnabled(appContext)
                }
            }
        val settingUri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        appContext.contentResolver.registerContentObserver(settingUri, false, observer)

        // Re-read after registration so a change between initialisation and observation is not lost.
        value = isSystemReduceMotionEnabled(appContext)

        awaitDispose {
            appContext.contentResolver.unregisterContentObserver(observer)
        }
    }
    return reduceMotion
}

private fun isSystemReduceMotionEnabled(context: Context): Boolean =
    runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

fun Modifier.pressScale(
    source: MutableInteractionSource,
    pressed: Float = 0.96f,
): Modifier =
    composed {
        val isPressed by source.collectIsPressedAsState()
        val reduceMotion = rememberReduceMotion()
        val scale by animateFloatAsState(
            targetValue = if (isPressed && !reduceMotion) pressed else 1f,
            animationSpec = SalviaMotion.press(),
            label = "salvia_press_scale",
        )
        val pressedAlpha by animateFloatAsState(
            targetValue = if (isPressed && reduceMotion) 0.82f else 1f,
            animationSpec = tween(SalviaMotion.Duration.Micro),
            label = "salvia_press_alpha",
        )
        graphicsLayer {
            scaleX = if (reduceMotion) 1f else scale
            scaleY = if (reduceMotion) 1f else scale
            alpha = if (reduceMotion) pressedAlpha else 1f
        }
    }

fun Modifier.aura(
    color: Color = SalviaTokens.Colors.Blue,
    spread: Dp = 28.dp,
    alpha: Float = 0.45f,
): Modifier =
    drawBehind {
        val radius = size.maxDimension / 2f + spread.toPx()
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
            radius = radius,
        )
    }

class SalviaHaptics(
    private val feedback: HapticFeedback,
) {
    fun tick() = feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)

    fun strong() = feedback.performHapticFeedback(HapticFeedbackType.LongPress)
}

@Composable
fun rememberSalviaHaptics(): SalviaHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { SalviaHaptics(feedback) }
}
