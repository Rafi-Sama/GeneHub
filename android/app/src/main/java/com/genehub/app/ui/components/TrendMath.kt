package com.genehub.app.ui.components

import java.util.Locale
import kotlin.math.abs

object TrendMath {
    fun formatCompactCount(value: Double): String {
        val absVal = abs(value)
        return when {
            absVal >= 1_000_000_000.0 -> String.format(Locale.US, "%.1fB", value / 1_000_000_000.0)
            absVal >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            absVal >= 1_000.0 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
            else -> String.format(Locale.US, "%.0f", value)
        }
    }

    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return "—"
        return when {
            bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
            else -> "$bytes B"
        }
    }

    fun normalizeSeries(values: List<Double>, maxOverride: Double? = null): List<Float> {
        if (values.isEmpty()) return emptyList()
        val maxVal = maxOverride ?: (values.maxOrNull() ?: 1.0)
        val minVal = values.minOrNull()?.coerceAtMost(0.0) ?: 0.0
        val span = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0
        return values.map { ((it - minVal) / span).toFloat().coerceIn(0f, 1f) }
    }

    fun formatShortDate(iso: String): String {
        if (iso.length < 10) return iso
        return iso.substring(0, 10)
    }
}
