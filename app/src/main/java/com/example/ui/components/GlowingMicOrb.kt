package com.example.ui.components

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.OrbMode
import com.example.ui.theme.AmberListening
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanSpeaking
import com.example.ui.theme.EmeraldDim
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.MintNeon
import com.example.ui.theme.ObsidianVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GlowingMicOrb(
    mode: OrbMode,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val infinite = rememberInfiniteTransition(label = "orb_transition")

    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    val secondaryPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, delayMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "secondary_pulse"
    )

    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )

    val breathe by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.72f),
        label = "rms"
    )

    val accentColor by animateColorAsState(
        targetValue = when (mode) {
            OrbMode.IDLE -> EmeraldGlow
            OrbMode.LISTENING -> MintNeon
            OrbMode.THINKING -> CyanSpeaking
            OrbMode.SPEAKING -> EmeraldGlow
            OrbMode.AWAITING_CONFIRM -> AmberListening
            OrbMode.ERROR -> CoralAlert
        },
        animationSpec = tween(300),
        label = "accent"
    )

    val buttonScale = when (mode) {
        OrbMode.LISTENING -> 1f + smoothRms * 0.14f
        OrbMode.SPEAKING -> breathe
        OrbMode.THINKING -> 0.98f
        else -> 1f
    }

    val cdText = when (mode) {
        OrbMode.IDLE -> "Start voice listening"
        OrbMode.LISTENING -> "Stop listening"
        OrbMode.THINKING -> "Cancel AI response"
        OrbMode.SPEAKING -> "Stop speaking"
        OrbMode.AWAITING_CONFIRM -> "Speak Haan or Nahi to confirm call"
        OrbMode.ERROR -> "Retry voice command"
    }

    Box(
        modifier = modifier
            .size(236.dp)
            .semantics { contentDescription = cdText },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(236.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.255f

            // Ambient radial halo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (mode == OrbMode.LISTENING) 0.36f else 0.22f),
                        accentColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.50f
                ),
                radius = size.minDimension * 0.50f,
                center = center
            )

            // Concentric animated rings
            when (mode) {
                OrbMode.LISTENING -> {
                    val r1 = baseRadius + (size.minDimension * 0.22f) * pulse + smoothRms * 16f
                    val r2 = baseRadius + (size.minDimension * 0.22f) * secondaryPulse + smoothRms * 12f
                    drawCircle(
                        color = accentColor.copy(alpha = (1f - pulse) * 0.55f),
                        radius = r1,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = (1f - secondaryPulse) * 0.45f),
                        radius = r2,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    // Radial voice energy ticks
                    val barCount = 24
                    for (i in 0 until barCount) {
                        val angleRad = ((i * (360f / barCount)) + orbitAngle * 0.2f) * (PI / 180.0)
                        val wave = (0.3f + 0.7f * kotlin.math.abs(sin(angleRad * 3 + pulse * PI * 2))).toFloat()
                        val barLen = (8.dp.toPx() + smoothRms * 22.dp.toPx()) * wave
                        val startR = baseRadius + 14.dp.toPx()
                        val sx = center.x + (startR * cos(angleRad)).toFloat()
                        val sy = center.y + (startR * sin(angleRad)).toFloat()
                        val ex = center.x + ((startR + barLen) * cos(angleRad)).toFloat()
                        val ey = center.y + ((startR + barLen) * sin(angleRad)).toFloat()
                        drawLine(
                            color = accentColor.copy(alpha = 0.65f),
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                OrbMode.THINKING -> {
                    val arcRadius = baseRadius + 20.dp.toPx()
                    drawCircle(
                        color = accentColor.copy(alpha = 0.16f),
                        radius = arcRadius,
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = orbitAngle,
                        sweepAngle = 105f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = EmeraldGlow.copy(alpha = 0.7f),
                        startAngle = orbitAngle + 180f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                        size = Size(arcRadius * 2f, arcRadius * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                OrbMode.SPEAKING -> {
                    val r1 = baseRadius + 14.dp.toPx() + pulse * 26.dp.toPx()
                    val r2 = baseRadius + 12.dp.toPx() + secondaryPulse * 24.dp.toPx()
                    drawCircle(
                        color = CyanSpeaking.copy(alpha = (1f - pulse) * 0.55f),
                        radius = r1,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        color = EmeraldGlow.copy(alpha = (1f - secondaryPulse) * 0.5f),
                        radius = r2,
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
                OrbMode.AWAITING_CONFIRM -> {
                    val r = baseRadius + 16.dp.toPx() + pulse * 20.dp.toPx()
                    drawCircle(
                        color = AmberListening.copy(alpha = (1f - pulse) * 0.65f),
                        radius = r,
                        center = center,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
                else -> {
                    // Calm breathing precision ring
                    drawCircle(
                        color = accentColor.copy(alpha = 0.25f),
                        radius = baseRadius + 14.dp.toPx() * breathe,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.12f),
                        radius = baseRadius + 30.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }

        // Main interactive glowing core button
        Box(
            modifier = Modifier
                .scale(buttonScale)
                .size(116.dp)
                .clip(CircleShape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.92f),
                            EmeraldDim.copy(alpha = 0.96f),
                            ObsidianVoid
                        ),
                        radius = 190f
                    )
                )
                .border(
                    width = 2.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accentColor,
                            accentColor.copy(alpha = 0.4f),
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    ),
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = MintNeon),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    }
                )
                .testTag("mic_orb_button"),
            contentAlignment = Alignment.Center
        ) {
            // Subtle inner dark glass disc
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ObsidianVoid.copy(alpha = 0.55f),
                                EmeraldDim.copy(alpha = 0.85f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                val icon = when (mode) {
                    OrbMode.LISTENING -> Icons.Rounded.GraphicEq
                    OrbMode.SPEAKING -> Icons.Rounded.Stop
                    OrbMode.THINKING -> Icons.Rounded.GraphicEq
                    OrbMode.AWAITING_CONFIRM -> Icons.Rounded.PhoneInTalk
                    OrbMode.IDLE, OrbMode.ERROR -> Icons.Rounded.Mic
                }
                Icon(
                    imageVector = icon,
                    contentDescription = cdText,
                    tint = if (mode == OrbMode.AWAITING_CONFIRM) AmberListening
                    else if (mode == OrbMode.ERROR) CoralAlert
                    else MintNeon,
                    modifier = Modifier.size(42.dp)
                )
            }
        }
    }
}
