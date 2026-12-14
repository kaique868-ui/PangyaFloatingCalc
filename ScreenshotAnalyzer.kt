package com.pangyacalc.overlay

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.atan2
import kotlin.math.hypot

data class DetectedHudData(
    val windAngleDeg: Double,
    val windHorizontalSign: Int,
    val windVerticalSign: Int,
    val ballBreakSteps: Double,
    val ballBreakSign: Int,
    val estimatedLiePercent: Double
)

object ScreenshotAnalyzer {

    fun analyze(bitmap: Bitmap): DetectedHudData {
        val w = bitmap.width
        val h = bitmap.height

        val windDetection = detectWindArrow(
            bitmap = bitmap,
            centerX = (w * 0.750f).toInt(),
            centerY = (h * 0.862f).toInt(),
            radius = (minOf(w, h) * 0.085f).toInt()
        )

        val ballDetection = detectBallBreak(
            bitmap = bitmap,
            centerX = (w * 0.254f).toInt(),
            centerY = (h * 0.862f).toInt(),
            radius = (minOf(w, h) * 0.055f).toInt()
        )

        return DetectedHudData(
            windAngleDeg = windDetection.angleDeg,
            windHorizontalSign = windDetection.horizontalSign,
            windVerticalSign = windDetection.verticalSign,
            ballBreakSteps = ballDetection.steps,
            ballBreakSign = ballDetection.sign,
            estimatedLiePercent = 100.0
        )
    }

    private data class WindArrowResult(
        val angleDeg: Double,
        val horizontalSign: Int,
        val verticalSign: Int
    )

    private fun detectWindArrow(bitmap: Bitmap, centerX: Int, centerY: Int, radius: Int): WindArrowResult {
        val xStart = (centerX - radius).coerceAtLeast(0)
        val xEnd = (centerX + radius).coerceAtMost(bitmap.width - 1)
        val yStart = (centerY - radius).coerceAtLeast(0)
        val yEnd = (centerY + radius).coerceAtMost(bitmap.height - 1)

        var sumDx = 0.0
        var sumDy = 0.0
        var count = 0

        for (y in yStart..yEnd) {
            for (x in xStart..xEnd) {
                val px = bitmap.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)

                if (b > 130 && b > r + 35 && g > 50) {
                    val dx = (x - centerX).toDouble()
                    val dy = (y - centerY).toDouble()
                    if (hypot(dx, dy) > 4.0) {
                        sumDx += dx
                        sumDy += dy
                        count++
                    }
                }
            }
        }

        if (count == 0) {
            return WindArrowResult(angleDeg = 0.0, horizontalSign = 1, verticalSign = 1)
        }

        val avgDx = sumDx / count
        val avgDy = sumDy / count

        val rawDeg = Math.toDegrees(atan2(kotlin.math.abs(avgDy), kotlin.math.abs(avgDx).coerceAtLeast(0.001)))
        val lateralAngleDeg = (90.0 - rawDeg).coerceIn(0.0, 90.0)

        val hSign = if (avgDx >= 0.0) 1 else -1
        val vSign = if (avgDy <= 0.0) 1 else -1

        return WindArrowResult(
            angleDeg = lateralAngleDeg,
            horizontalSign = hSign,
            verticalSign = vSign
        )
    }

    private data class BallBreakResult(
        val steps: Double,
        val sign: Int
    )

    private fun detectBallBreak(bitmap: Bitmap, centerX: Int, centerY: Int, radius: Int): BallBreakResult {
        val xStart = (centerX - radius).coerceAtLeast(0)
        val xEnd = (centerX + radius).coerceAtMost(bitmap.width - 1)
        val yStart = (centerY - radius).coerceAtLeast(0)
        val yEnd = (centerY + radius).coerceAtMost(bitmap.height - 1)

        var leftWeightedY = 0.0
        var leftCount = 0
        var rightWeightedY = 0.0
        var rightCount = 0

        for (y in yStart..yEnd) {
            for (x in xStart..xEnd) {
                val px = bitmap.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)

                val isBlueLine = b > 140 && b > r + 40
                val isRedLine = r > 150 && r > b + 50 && r > g + 50

                if (isBlueLine || isRedLine) {
                    if (x < centerX) {
                        leftWeightedY += y.toDouble()
                        leftCount++
                    } else if (x > centerX) {
                        rightWeightedY += y.toDouble()
                        rightCount++
                    }
                }
            }
        }

        if (leftCount == 0 || rightCount == 0) {
            return BallBreakResult(steps = 0.0, sign = 1)
        }

        val leftAvgY = leftWeightedY / leftCount
        val rightAvgY = rightWeightedY / rightCount
        val deltaY = rightAvgY - leftAvgY

        val normalizedSteps = ((kotlin.math.abs(deltaY) / (radius * 0.6)) * 2.0)
        val roundedSteps = (kotlin.math.round(normalizedSteps * 2.0) / 2.0).coerceIn(0.0, 5.0)
        val sign = if (deltaY >= 0.0) 1 else -1

        return BallBreakResult(steps = roundedSteps, sign = sign)
    }
}
