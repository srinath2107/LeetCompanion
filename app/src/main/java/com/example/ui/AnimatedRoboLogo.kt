package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.sin

@Composable
fun AnimatedRoboLogo(
    modifier: Modifier = Modifier,
    primaryColor: Color = Color(0xFFFFA116), // LeetCode Gold
    secondaryColor: Color = Color(0xFF1E293B) // Dark Slate
) {
    val infiniteTransition = rememberInfiniteTransition(label = "RoboLogoTransition")

    // Subtle floating up and down
    val floatY by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FloatY"
    )

    // Wobbling antenna
    val antennaWobble by infiniteTransition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AntennaWobble"
    )

    // Periodic blinking eyes (mostly open, brief close)
    val eyeScaleY by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3500
                1f at 0
                1f at 3200
                0.1f at 3300
                1f at 3400
                1f at 3500
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "EyeBlink"
    )

    // Speech wave animation
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "WavePhase"
    )

    // Pulse glow for status light
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "GlowPulse"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
    ) {
        val width = size.width
        val height = size.height

        val cx = width / 2f
        val cy = height / 2f + floatY // Head center floats

        // Draw metallic neck
        drawRoundRect(
            color = Color(0xFF64748B),
            topLeft = Offset(cx - 15f, cy + 40f),
            size = Size(30f, 25f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Neck rings
        drawRect(
            color = Color(0xFF475569),
            topLeft = Offset(cx - 12f, cy + 46f),
            size = Size(24f, 4f)
        )
        drawRect(
            color = Color(0xFF475569),
            topLeft = Offset(cx - 12f, cy + 54f),
            size = Size(24f, 4f)
        )

        // Draw side bolts (ears)
        // Left ear
        drawRoundRect(
            color = Color(0xFF94A3B8),
            topLeft = Offset(cx - 62f, cy - 10f),
            size = Size(12f, 20f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Right ear
        drawRoundRect(
            color = Color(0xFF94A3B8),
            topLeft = Offset(cx + 50f, cy - 10f),
            size = Size(12f, 20f),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // Draw Antenna with wobble
        withTransform({
            rotate(degrees = antennaWobble, pivot = Offset(cx, cy - 40f))
        }) {
            // Antenna stem
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(cx, cy - 40f),
                end = Offset(cx, cy - 75f),
                strokeWidth = 5f
            )
            // Golden tip bulb
            drawCircle(
                color = primaryColor.copy(alpha = glowAlpha),
                radius = 12f,
                center = Offset(cx, cy - 83f)
            )
            drawCircle(
                color = Color.White,
                radius = 5f,
                center = Offset(cx, cy - 83f)
            )
        }

        // Draw main robot head frame
        val headGradient = Brush.verticalGradient(
            colors = listOf(Color(0xFF334155), Color(0xFF0F172A))
        )
        drawRoundRect(
            brush = headGradient,
            topLeft = Offset(cx - 50f, cy - 40f),
            size = Size(100f, 80f),
            cornerRadius = CornerRadius(16f, 16f)
        )

        // Head highlight / gold bezel
        drawRoundRect(
            color = primaryColor.copy(alpha = 0.5f),
            topLeft = Offset(cx - 50f, cy - 40f),
            size = Size(100f, 80f),
            style = Stroke(width = 3f),
            cornerRadius = CornerRadius(16f, 16f)
        )

        // Draw digital face screen
        drawRoundRect(
            color = Color(0xFF020617),
            topLeft = Offset(cx - 40f, cy - 30f),
            size = Size(80f, 60f),
            cornerRadius = CornerRadius(10f, 10f)
        )

        // Draw eyes
        val eyeY = cy - 10f
        val eyeWidth = 14f
        val eyeHeight = 14f

        // Left eye
        withTransform({
            scale(scaleX = 1f, scaleY = eyeScaleY, pivot = Offset(cx - 20f, eyeY))
        }) {
            // Glow
            drawCircle(
                color = primaryColor.copy(alpha = 0.4f),
                radius = 10f,
                center = Offset(cx - 20f, eyeY)
            )
            drawCircle(
                color = primaryColor,
                radius = 6f,
                center = Offset(cx - 20f, eyeY)
            )
            drawCircle(
                color = Color.White,
                radius = 2.5f,
                center = Offset(cx - 20f - 1.5f, eyeY - 1.5f)
            )
        }

        // Right eye
        withTransform({
            scale(scaleX = 1f, scaleY = eyeScaleY, pivot = Offset(cx + 20f, eyeY))
        }) {
            // Glow
            drawCircle(
                color = primaryColor.copy(alpha = 0.4f),
                radius = 10f,
                center = Offset(cx + 20f, eyeY)
            )
            drawCircle(
                color = primaryColor,
                radius = 6f,
                center = Offset(cx + 20f, eyeY)
            )
            drawCircle(
                color = Color.White,
                radius = 2.5f,
                center = Offset(cx + 20f - 1.5f, eyeY - 1.5f)
            )
        }

        // Draw speech/oscilloscope line
        val path = Path()
        val startX = cx - 30f
        val endX = cx + 30f
        val mouthY = cy + 18f
        path.moveTo(startX, mouthY)

        val steps = 20
        val stepSize = (endX - startX) / steps
        for (i in 0..steps) {
            val x = startX + i * stepSize
            // Sine wave mouth
            val normalizedX = (i.toFloat() / steps) * 3f * Math.PI.toFloat()
            val yOffset = sin(normalizedX + wavePhase) * 4f
            path.lineTo(x, mouthY + yOffset)
        }

        drawPath(
            path = path,
            color = primaryColor,
            style = Stroke(width = 3.5f)
        )
    }
}
