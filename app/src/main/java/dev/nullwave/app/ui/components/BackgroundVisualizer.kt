package dev.nullwave.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.nullwave.app.ui.theme.NullwaveColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

enum class VisualizerMode {
    IDLE,
    STREAMING,
    SPEAKING,
    DRIFT
}

@Composable
fun BackgroundWaveVisualizer(
    mode: VisualizerMode,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "nullwaveHarmonics")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val targetEnergy = when (mode) {
        VisualizerMode.IDLE -> 0.24f
        VisualizerMode.DRIFT -> 0.56f
        VisualizerMode.STREAMING -> 0.78f
        VisualizerMode.SPEAKING -> 1.0f
    }

    val energy by animateFloatAsState(
        targetValue = targetEnergy,
        animationSpec = tween(durationMillis = 420),
        label = "energy"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val centerY = height * 0.52f
        val centerX = width * 0.5f

        // 1. Subtle radial indigo-violet aura bloom on pure AMOLED black
        val auraRadius = width * (0.42f + 0.14f * energy)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NullwaveColors.AccentIndigo.copy(alpha = 0.05f + 0.12f * energy),
                    NullwaveColors.AccentViolet.copy(alpha = 0.02f + 0.05f * energy),
                    Color.Transparent
                ),
                center = Offset(centerX, centerY),
                radius = auraRadius
            ),
            radius = auraRadius,
            center = Offset(centerX, centerY)
        )

        // 2. Four layered multi-harmonic ribbons
        val ribbons = listOf(
            RibbonLayer(NullwaveColors.AccentIndigo, 0.20f, 0.62f, 2.2f, 1.0f, 1.0f),
            RibbonLayer(NullwaveColors.AccentCyan, 0.13f, 0.44f, 1.6f, 1.55f, 1.45f),
            RibbonLayer(NullwaveColors.AccentViolet, 0.12f, 0.42f, 1.5f, 2.15f, 0.85f),
            RibbonLayer(Color.White, 0.07f, 0.28f, 1.0f, 2.85f, 1.85f)
        )

        ribbons.forEachIndexed { idx, layer ->
            val path = Path()
            val maxAmp = (20f + idx * 12f) * (0.35f + energy * 1.15f)
            val step = 10f
            var x = 0f
            while (x <= width) {
                val norm = x / width
                val envelope = sin(norm * PI).toFloat().coerceAtLeast(0f).pow(1.45f)
                val primary = sin((norm * 2f * PI * layer.freq) + phase * layer.speed + idx * 0.8f).toFloat()
                val harmonic = sin((norm * 4f * PI * layer.freq) - phase * (layer.speed * 0.7f)).toFloat() * 0.35f
                val y = centerY + (primary + harmonic) * maxAmp * envelope
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            val alpha = layer.idleAlpha + (layer.activeAlpha - layer.idleAlpha) * energy
            drawPath(
                path = path,
                color = layer.color.copy(alpha = alpha.coerceIn(0f, 1f)),
                style = Stroke(width = layer.strokeWidth, cap = StrokeCap.Round)
            )
        }

        // 3. Center vocal cadence micro-bars when speaking, streaming, or drifting
        if (energy > 0.34f) {
            val barCount = 15
            val barWidth = 3.2f
            val barGap = 7.5f
            val totalWidth = barCount * barWidth + (barCount - 1) * barGap
            val startX = centerX - totalWidth / 2f
            val barVisibility = ((energy - 0.34f) / 0.66f).coerceIn(0f, 1f)

            for (i in 0 until barCount) {
                val distFromCenter = abs(i - (barCount - 1) / 2f) / ((barCount - 1) / 2f)
                val bell = (1f - distFromCenter * distFromCenter).coerceAtLeast(0.15f)
                val wave = abs(sin(phase * 2.2f + i * 0.68f)).toFloat()
                val barHeight = (8f + 46f * bell * (0.28f + 0.72f * wave) * energy)
                val x = startX + i * (barWidth + barGap)
                drawRoundRect(
                    color = NullwaveColors.AccentIndigo.copy(alpha = 0.38f * barVisibility * bell),
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}

private data class RibbonLayer(
    val color: Color,
    val idleAlpha: Float,
    val activeAlpha: Float,
    val strokeWidth: Float,
    val freq: Float,
    val speed: Float
)
