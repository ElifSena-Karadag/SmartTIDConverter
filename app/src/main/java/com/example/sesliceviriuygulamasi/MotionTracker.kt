package com.example.sesliceviriuygulamasi

import androidx.camera.core.ImageProxy
import kotlin.math.abs

/**
 * Basit bir hareket izleyici.
 * Kareyi küçültüp fark alarak toplam hareketi ve ağırlık merkezini hesaplar.
 * Bu, gerçek TİD modeli kadar güçlü değildir ama kamera modülünü ayağa kaldırır.
 */
class MotionTracker {

    private var previousGrid: FloatArray? = null
    private val gridWidth = 16
    private val gridHeight = 12

    fun analyze(imageProxy: ImageProxy): MotionFeatures {
        val yPlane = imageProxy.planes.firstOrNull() ?: return MotionFeatures.EMPTY
        val buffer = yPlane.buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        val width = imageProxy.width
        val height = imageProxy.height
        if (width <= 0 || height <= 0) return MotionFeatures.EMPTY

        val grid = FloatArray(gridWidth * gridHeight)
        for (gy in 0 until gridHeight) {
            for (gx in 0 until gridWidth) {
                val startX = gx * width / gridWidth
                val endX = ((gx + 1) * width / gridWidth).coerceAtMost(width)
                val startY = gy * height / gridHeight
                val endY = ((gy + 1) * height / gridHeight).coerceAtMost(height)

                var sum = 0L
                var count = 0
                var y = startY
                while (y < endY) {
                    var x = startX
                    while (x < endX) {
                        val index = y * width + x
                        if (index in bytes.indices) {
                            sum += (bytes[index].toInt() and 0xFF)
                            count++
                        }
                        x += 4
                    }
                    y += 4
                }
                grid[gy * gridWidth + gx] = if (count == 0) 0f else (sum.toFloat() / count) / 255f
            }
        }

        val prev = previousGrid
        previousGrid = grid
        if (prev == null) return MotionFeatures.EMPTY

        var totalMotion = 0f
        var weightedX = 0f
        var weightedY = 0f
        var changedCells = 0

        for (i in grid.indices) {
            val diff = abs(grid[i] - prev[i])
            if (diff > 0.06f) {
                val x = i % gridWidth
                val y = i / gridWidth
                totalMotion += diff
                weightedX += x * diff
                weightedY += y * diff
                changedCells++
            }
        }

        if (totalMotion == 0f || changedCells == 0) return MotionFeatures.EMPTY

        val centroidX = weightedX / totalMotion
        val centroidY = weightedY / totalMotion

        return MotionFeatures(
            motionAmount = totalMotion,
            centroidX = centroidX,
            centroidY = centroidY,
            changedCells = changedCells
        )
    }
}

data class MotionFeatures(
    val motionAmount: Float,
    val centroidX: Float,
    val centroidY: Float,
    val changedCells: Int
) {
    companion object {
        val EMPTY = MotionFeatures(0f, 0f, 0f, 0)
    }
}
