package com.genehub.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.genehub.app.ui.theme.LocalSemanticColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val HELIX_RUNGS = 16

@Composable
fun DnaHelixHero(
    modifier: Modifier = Modifier,
    height: Dp = 172.dp
) {
    val context = LocalContext.current
    val semantic = LocalSemanticColors.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }

    val phase = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "helix")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "helixPhase"
        )
        animated
    }

    val primary = MaterialTheme.colorScheme.primary
    val cyan = semantic.accentCyan
    val bgTop = if (semantic.isDark) Color(0xFF0E1513) else Color(0xFFEAF7F2)
    val bgBottom = if (semantic.isDark) Color(0xFF0A0F14) else Color(0xFFEAF4FB)

    // Pre-allocate buffers & paths to eliminate per-frame allocations at 60/120fps.
    val strand1X = remember { FloatArray(HELIX_RUNGS) }
    val strand1Y = remember { FloatArray(HELIX_RUNGS) }
    val strand2Y = remember { FloatArray(HELIX_RUNGS) }
    val depths1 = remember { FloatArray(HELIX_RUNGS) }
    val backbone1 = remember { Path() }
    val backbone2 = remember { Path() }
    val backboneStroke = remember { Stroke(width = 3.2f, cap = StrokeCap.Round) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
            .border(1.dp, semantic.hairlineBorder, RoundedCornerShape(24.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cy = h / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(w * 0.28f, h * 0.45f),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.28f, h * 0.45f),
                radius = w * 0.42f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cyan.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(w * 0.72f, h * 0.55f),
                    radius = w * 0.40f
                ),
                center = Offset(w * 0.72f, h * 0.55f),
                radius = w * 0.40f
            )

            val paddingX = w * 0.08f
            val amp = h * 0.28f
            for (i in 0 until HELIX_RUNGS) {
                val fraction = i.toFloat() / (HELIX_RUNGS - 1)
                val x = paddingX + (w - paddingX * 2f) * fraction
                val angle = fraction * (2f * PI.toFloat()) * 1.6f - phase
                val s = sin(angle)
                strand1X[i] = x
                strand1Y[i] = cy + amp * s
                strand2Y[i] = cy - amp * s
                depths1[i] = (s + 1f) * 0.5f
            }

            // Smooth cubic Bezier backbone curves.
            backbone1.reset()
            backbone2.reset()
            backbone1.moveTo(strand1X[0], strand1Y[0])
            backbone2.moveTo(strand1X[0], strand2Y[0])
            for (i in 0 until HELIX_RUNGS - 1) {
                val cx = (strand1X[i] + strand1X[i + 1]) * 0.5f
                backbone1.cubicTo(cx, strand1Y[i], cx, strand1Y[i + 1], strand1X[i + 1], strand1Y[i + 1])
                backbone2.cubicTo(cx, strand2Y[i], cx, strand2Y[i + 1], strand1X[i + 1], strand2Y[i + 1])
            }
            drawPath(backbone1, color = primary.copy(alpha = 0.32f), style = backboneStroke)
            drawPath(backbone2, color = cyan.copy(alpha = 0.32f), style = backboneStroke)

            for (i in 0 until HELIX_RUNGS) {
                val x = strand1X[i]
                val y1 = strand1Y[i]
                val y2 = strand2Y[i]
                val d1 = depths1[i]
                val d2 = 1f - d1
                val rungAlpha = 0.16f + 0.26f * abs(d1 - d2)
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(primary.copy(alpha = rungAlpha), cyan.copy(alpha = rungAlpha)),
                        startY = minOf(y1, y2),
                        endY = maxOf(y1, y2)
                    ),
                    start = Offset(x, y1),
                    end = Offset(x, y2),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )

                fun drawNode(px: Float, py: Float, col: Color, d: Float) {
                    val r = 4.5f + 6.5f * d
                    val center = Offset(px, py)
                    drawCircle(color = col.copy(alpha = 0.16f + 0.22f * d), radius = r * 2.1f, center = center)
                    drawCircle(color = col.copy(alpha = 0.55f + 0.45f * d), radius = r, center = center)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.35f + 0.45f * d),
                        radius = r * 0.36f,
                        center = Offset(px - r * 0.22f, py - r * 0.22f)
                    )
                }

                if (d1 < d2) {
                    drawNode(x, y1, primary, d1)
                    drawNode(x, y2, cyan, d2)
                } else {
                    drawNode(x, y2, cyan, d2)
                    drawNode(x, y1, primary, d1)
                }
            }
        }
    }
}
