package com.pangyacalc.overlay

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class ShotType(val label: String, val vwiFactor: Double, val hwiHeightFactor: Double, val ballBreakFactor: Double) {
    TOMAHAWK("Tomahawk", vwiFactor = 0.65, hwiHeightFactor = 0.010, ballBreakFactor = 0.22),
    BACKSPIN("Backspin", vwiFactor = 1.00, hwiHeightFactor = 0.015, ballBreakFactor = 0.25),
    SPIKE("Spike", vwiFactor = 0.55, hwiHeightFactor = 0.008, ballBreakFactor = 0.20),
    COBRA("Cobra", vwiFactor = 0.85, hwiHeightFactor = 0.012, ballBreakFactor = 0.23)
}

data class ShotInput(
    val baseClubPowerY: Double,
    val clubRatio: Double = 1.0,
    val pinDistanceY: Double,
    val heightDiffM: Double,
    val windSpeed: Int,
    val windAngleDeg: Double,
    val windHorizontalSign: Int,
    val windVerticalSign: Int,
    val ballBreakSteps: Double,
    val ballBreakSign: Int,
    val greenBreakPb: Double = 0.0,
    val terrainLiePercent: Double = 100.0,
    val shotType: ShotType = ShotType.TOMAHAWK
)

data class ShotResult(
    val effectiveClubMaxY: Double,
    val adjustedDistanceY: Double,
    val powerPercent: Double,
    val finalHwi: Double,
    val aimPb: Double
)

object PangyaPbCalculator {

    fun baseHwiForDistance(distanceY: Double, maxClubY: Double): Double {
        val safeMax = if (maxClubY <= 1.0) 246.0 else maxClubY
        val powerRatio = (distanceY / safeMax).coerceIn(0.20, 1.15)
        return 0.14 + (powerRatio * 0.24)
    }

    fun calculate(input: ShotInput): ShotResult {
        val clampedWind = input.windSpeed.coerceIn(1, 15)
        val angleRad = Math.toRadians(input.windAngleDeg.coerceIn(0.0, 90.0))

        val effectiveClubMaxY = input.baseClubPowerY * input.clubRatio

        val lieLossY = ((100.0 - input.terrainLiePercent.coerceIn(50.0, 100.0)) / 100.0) * effectiveClubMaxY * 0.35

        val heightFactorY = if (input.heightDiffM >= 0.0) 1.05 else 0.80
        val heightAdjustY = input.heightDiffM * heightFactorY

        val verticalWindY = cos(angleRad) * clampedWind * input.shotType.vwiFactor * input.windVerticalSign

        val adjustedDistanceY = (input.pinDistanceY + lieLossY + heightAdjustY + verticalWindY).coerceAtLeast(1.0)
        val powerPercent = ((adjustedDistanceY / effectiveClubMaxY) * 100.0).coerceIn(1.0, 100.0)

        val rawHwi = baseHwiForDistance(adjustedDistanceY, effectiveClubMaxY)
        val finalHwi = (rawHwi - (input.heightDiffM * input.shotType.hwiHeightFactor)).coerceAtLeast(0.02)

        val windLateralPb = sin(angleRad) * clampedWind * finalHwi * input.windHorizontalSign

        val ballBreakPb = abs(input.ballBreakSteps) * input.shotType.ballBreakFactor * (finalHwi * 4.0) * input.ballBreakSign

        val greenPb = if (input.shotType == ShotType.TOMAHAWK) 0.0 else input.greenBreakPb

        val totalPb = windLateralPb + ballBreakPb + greenPb

        return ShotResult(
            effectiveClubMaxY = effectiveClubMaxY,
            adjustedDistanceY = adjustedDistanceY,
            powerPercent = powerPercent,
            finalHwi = finalHwi,
            aimPb = totalPb
        )
    }
}
