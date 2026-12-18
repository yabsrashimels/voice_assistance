package com.example.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AssistantState
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.DeepCobalt
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ProcessingAmber
import com.example.ui.theme.SleepingSlate
import com.example.ui.theme.SpeakingViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisOrb(
    state: AssistantState,
    audioLevelRms: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentDesc = stringResource(R.string.cd_jarvis_orb)
    val transition = rememberInfiniteTransition(label = "jarvis_orb_transition")

    val primaryTargetColor = when (state) {
        AssistantState.LISTENING_FOR_WAKE -> ArcCyan
        AssistantState.WAKE_DETECTED -> ArcCyanSoft
        AssistantState.AWAITING_COMMAND -> ArcCyan
        AssistantState.SPEAKING -> SpeakingViolet
        AssistantState.PROCESSING,
        AssistantState.AWAITING_CONFIRMATION,
        -> ProcessingAmber
        AssistantState.SLEEPING -> SleepingSlate
        AssistantState.PAUSED -> SleepingSlate
        AssistantState.ERROR -> ErrorCoral
        AssistantState.INITIALIZING -> ElectricBlue
    }

    val coreColor by animateColorAsState(
        targetValue = primaryTargetColor,
        animationSpec = tween(durationMillis = 360),
        label = "orb_core_color",
    )

    val outerRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.PROCESSING -> 4000
                    AssistantState.AWAITING_COMMAND,
                    AssistantState.WAKE_DETECTED,
                    AssistantState.SPEAKING,
                    -> 8000
                    AssistantState.SLEEPING,
                    AssistantState.PAUSED,
                    -> 28000
                    else -> 14000
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "outer_rotation",
    )

    val innerRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "inner_rotation",
    )

    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantState.SPEAKING -> 460
                    AssistantState.WAKE_DETECTED -> 380
                    AssistantState.AWAITING_COMMAND -> 900
                    AssistantState.SLEEPING -> 2800
                    else -> 1900
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )

    val smoothedRms by animateFloatAsState(
        targetValue = when (state) {
            AssistantState.SPEAKING -> 0.5f + breath * 0.4f
            AssistantState.WAKE_DETECTED -> 0.78f
            AssistantState.SLEEPING, AssistantState.PAUSED -> 0.04f
            else -> audioLevelRms.coerceIn(0f, 1f)
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 260f),
        label = "smoothed_rms",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .sizeIn(minWidth = 180.dp, minHeight = 180.dp, maxWidth = 300.dp, maxHeight = 300.dp)
            .aspectRatio(1f)
            .testTag("jarvis_orb")
            .semantics { contentDescription = contentDesc }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, color = coreColor.copy(alpha = 0.35f)),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            // Ambient outer aura glow
            val auraScale = 0.88f + breath * 0.08f + smoothedRms * 0.06f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = if (state == AssistantState.SLEEPING) 0.16f else 0.34f),
                        ElectricBlue.copy(alpha = if (state == AssistantState.SLEEPING) 0.05f else 0.14f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxR * auraScale,
                ),
                radius = maxR * auraScale,
                center = center,
            )

            // Outer precision hairline track
            drawCircle(
                color = coreColor.copy(alpha = 0.2f),
                radius = maxR * 0.84f,
                center = center,
                style = Stroke(width = maxR * 0.012f),
            )

            // Rotating segmented outer arc ring
            rotate(degrees = outerRotation, pivot = center) {
                val arcRadius = maxR * 0.84f
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val stroke = Stroke(width = maxR * 0.032f, cap = StrokeCap.Round)
                drawArc(
                    color = coreColor.copy(alpha = 0.9f),
                    startAngle = 0f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = stroke,
                )
                drawArc(
                    color = ElectricBlue.copy(alpha = 0.85f),
                    startAngle = 120f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = stroke,
                )
                drawArc(
                    color = coreColor.copy(alpha = 0.65f),
                    startAngle = 230f,
                    sweepAngle = 82f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = stroke,
                )
            }

            // Audio-reactive radial equalizer ticks
            val tickCount = 48
            val baseTickRadius = maxR * 0.66f
            for (i in 0 until tickCount) {
                val angleRad = (i * (360f / tickCount) + innerRotation * 0.3f) * (PI / 180.0)
                val wave = ((sin(angleRad * 4 + outerRotation * 0.05) + 1.0) / 2.0).toFloat()
                val dynamicLen = if (state == AssistantState.PAUSED || state == AssistantState.SLEEPING) {
                    maxR * 0.025f
                } else {
                    maxR * (0.025f + (wave * 0.08f * (0.35f + smoothedRms)))
                }
                val start = Offset(
                    x = center.x + (cos(angleRad) * baseTickRadius).toFloat(),
                    y = center.y + (sin(angleRad) * baseTickRadius).toFloat(),
                )
                val end = Offset(
                    x = center.x + (cos(angleRad) * (baseTickRadius + dynamicLen)).toFloat(),
                    y = center.y + (sin(angleRad) * (baseTickRadius + dynamicLen)).toFloat(),
                )
                drawLine(
                    color = coreColor.copy(alpha = if (i % 4 == 0) 0.85f else 0.38f),
                    start = start,
                    end = end,
                    strokeWidth = if (i % 4 == 0) maxR * 0.016f else maxR * 0.009f,
                    cap = StrokeCap.Round,
                )
            }

            // Counter-rotating inner orbital ring
            rotate(degrees = innerRotation, pivot = center) {
                val innerR = maxR * 0.56f
                val innerTopLeft = Offset(center.x - innerR, center.y - innerR)
                val innerSize = Size(innerR * 2f, innerR * 2f)
                val stroke = Stroke(width = maxR * 0.022f, cap = StrokeCap.Round)
                drawArc(
                    color = coreColor.copy(alpha = 0.72f),
                    startAngle = 20f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = stroke,
                )
                drawArc(
                    color = ArcCyanSoft.copy(alpha = 0.55f),
                    startAngle = 200f,
                    sweepAngle = 95f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = stroke,
                )
            }

            // Glowing inner sphere core
            val coreRadius = maxR * (0.37f + breath * 0.03f + smoothedRms * 0.045f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (state == AssistantState.SLEEPING) 0.35f else 0.9f),
                        coreColor.copy(alpha = if (state == AssistantState.SLEEPING) 0.3f else 0.88f),
                        DeepCobalt.copy(alpha = 0.82f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = coreRadius * 1.25f,
                ),
                radius = coreRadius * 1.25f,
                center = center,
            )

            // Crisp specular core ring
            drawCircle(
                color = Color.White.copy(alpha = if (state == AssistantState.SLEEPING) 0.25f else 0.72f),
                radius = coreRadius * 0.68f,
                center = center,
                style = Stroke(width = maxR * 0.015f),
            )
        }
    }
}
