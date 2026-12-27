package com.genehub.app

import com.genehub.app.ui.components.TrendMath
import org.junit.Assert.assertEquals
import org.junit.Test

class TrendMathTest {

    @Test
    fun formatsCompactCounts() {
        assertEquals("420", TrendMath.formatCompactCount(420.0))
        assertEquals("1.5K", TrendMath.formatCompactCount(1500.0))
        assertEquals("2.4M", TrendMath.formatCompactCount(2_400_000.0))
        assertEquals("1.2B", TrendMath.formatCompactCount(1_200_000_000.0))
    }

    @Test
    fun formatsFileSizes() {
        assertEquals("—", TrendMath.formatFileSize(null))
        assertEquals("512 B", TrendMath.formatFileSize(512L))
        assertEquals("2.0 KB", TrendMath.formatFileSize(2048L))
        assertEquals("1.5 MB", TrendMath.formatFileSize(1_572_864L))
    }

    @Test
    fun normalizesSeriesSafely() {
        val norm = TrendMath.normalizeSeries(listOf(0.0, 50.0, 100.0))
        assertEquals(listOf(0f, 0.5f, 1f), norm)
        assertEquals(emptyList<Float>(), TrendMath.normalizeSeries(emptyList()))
    }
}
