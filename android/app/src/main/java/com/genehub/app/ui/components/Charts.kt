package com.genehub.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.genehub.app.ui.theme.LocalSemanticColors

@Composable
fun SmoothTrendChart(
    values: List<Int>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = LocalSemanticColors.current.hairlineBorder
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val pointCenter = MaterialTheme.colorScheme.surfaceContainerLow

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("100", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = axisColor)
                Text("50", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = axisColor)
                Text("0", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = axisColor)
            }
            Spacer(Modifier.width(6.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(168.dp)
            ) {
            val padH = 12.dp.toPx()
            val padV = 14.dp.toPx()
            val plotW = (size.width - padH * 2).coerceAtLeast(1f)
            val plotH = (size.height - padV * 2).coerceAtLeast(1f)

            // Horizontal reference lines (0, 25, 50, 75, 100)
            for (i in 0..4) {
                val y = padV + plotH * (i / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(padH, y),
                    end = Offset(size.width - padH, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (values.isEmpty()) return@Canvas

            val points = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) padH + plotW / 2f
                else padH + plotW * (idx.toFloat() / (values.size - 1))
                val clamped = v.coerceIn(0, 100) / 100f
                val y = padV + plotH * (1f - clamped)
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, padV + plotH)
                lineTo(points.first().x, padV + plotH)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                    startY = padV,
                    endY = padV + plotH
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            points.forEach { pt ->
                drawCircle(color = lineColor.copy(alpha = 0.2f), radius = 7.dp.toPx(), center = pt)
                drawCircle(color = pointCenter, radius = 4.dp.toPx(), center = pt)
                drawCircle(
                    color = lineColor,
                    radius = 4.dp.toPx(),
                    center = pt,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun OutbreakForecastChart(
    historical: List<Double>,
    forecast: List<Double>,
    lowerBound: List<Double>,
    upperBound: List<Double>,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val histColor = MaterialTheme.colorScheme.primary
    val forecastColor = semantic.danger
    val gridColor = semantic.hairlineBorder
    val maxDisplay = (historical + forecast + lowerBound + upperBound)
        .filter { it.isFinite() && it >= 0.0 }
        .maxOrNull() ?: 0.0

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    TrendMath.formatCompactCount(maxDisplay),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    TrendMath.formatCompactCount(maxDisplay / 2.0),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "0",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(4.dp))
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(210.dp)
            ) {
            val allValues = buildList {
                addAll(historical)
                addAll(forecast)
                addAll(lowerBound)
                addAll(upperBound)
            }.filter { it.isFinite() && it >= 0.0 }

            val padH = 12.dp.toPx()
            val padV = 16.dp.toPx()
            val plotW = (size.width - padH * 2).coerceAtLeast(1f)
            val plotH = (size.height - padV * 2).coerceAtLeast(1f)

            for (i in 0..4) {
                val y = padV + plotH * (i / 4f)
                drawLine(
                    color = gridColor,
                    start = Offset(padH, y),
                    end = Offset(size.width - padH, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (allValues.isEmpty() || (historical.isEmpty() && forecast.isEmpty())) return@Canvas

            val maxVal = (allValues.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
            val totalCount = (historical.size + forecast.size).coerceAtLeast(2)

            fun xFor(idx: Int): Float = padH + plotW * (idx.toFloat() / (totalCount - 1))
            fun yFor(v: Double): Float {
                val safe = v.coerceIn(0.0, maxVal) / maxVal
                return padV + plotH * (1f - safe.toFloat())
            }

            // Historical line & area
            if (historical.isNotEmpty()) {
                val histPath = Path()
                historical.forEachIndexed { i, v ->
                    val x = xFor(i)
                    val y = yFor(v)
                    if (i == 0) histPath.moveTo(x, y) else histPath.lineTo(x, y)
                }
                val histFill = Path().apply {
                    addPath(histPath)
                    lineTo(xFor(historical.lastIndex), padV + plotH)
                    lineTo(xFor(0), padV + plotH)
                    close()
                }
                drawPath(
                    path = histFill,
                    brush = Brush.verticalGradient(
                        listOf(histColor.copy(alpha = 0.24f), Color.Transparent),
                        startY = padV,
                        endY = padV + plotH
                    )
                )
                drawPath(
                    path = histPath,
                    color = histColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Vertical divider between historical & forecast
            if (historical.isNotEmpty() && forecast.isNotEmpty()) {
                val divX = xFor(historical.lastIndex)
                drawLine(
                    color = forecastColor.copy(alpha = 0.45f),
                    start = Offset(divX, padV),
                    end = Offset(divX, padV + plotH),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
            }

            // Confidence interval band
            if (forecast.isNotEmpty() && lowerBound.size == forecast.size && upperBound.size == forecast.size) {
                val startIdx = historical.size
                val bandPath = Path()
                upperBound.forEachIndexed { i, v ->
                    val x = xFor(startIdx + i)
                    val y = yFor(v)
                    if (i == 0) bandPath.moveTo(x, y) else bandPath.lineTo(x, y)
                }
                for (i in lowerBound.lastIndex downTo 0) {
                    bandPath.lineTo(xFor(startIdx + i), yFor(lowerBound[i]))
                }
                bandPath.close()
                drawPath(path = bandPath, color = forecastColor.copy(alpha = 0.14f))
            }

            // Forecast dashed line
            if (forecast.isNotEmpty()) {
                val forecastPath = Path()
                val anchorX = if (historical.isNotEmpty()) xFor(historical.lastIndex) else xFor(0)
                val anchorY = if (historical.isNotEmpty()) yFor(historical.last()) else yFor(forecast.first())
                forecastPath.moveTo(anchorX, anchorY)
                forecast.forEachIndexed { i, v ->
                    val idx = historical.size + i
                    forecastPath.lineTo(xFor(idx), yFor(v))
                }
                drawPath(
                    path = forecastPath,
                    color = forecastColor,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    )
                )
            }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Historical (${historical.size} pts)",
                style = MaterialTheme.typography.labelSmall,
                color = histColor
            )
            Text(
                text = "Forecast (${forecast.size} pts)",
                style = MaterialTheme.typography.labelSmall,
                color = forecastColor
            )
        }
    }
}
