package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.sign

/**
 * Unified Braun / Dieter Rams Analog Mechanical Kinematics Engine.
 *
 * Centralizes spring physics, asymptotic rubber-band resistance, flywheel inertia projection,
 * and velocity-aware flick gesture thresholds so every tactile control across Zar shares
 * coherent physical mass and precision.
 */
object ZarKinematics {

    /** Crisp mechanical micro-detent (switches, keycaps, press scale). */
    fun <T> tactileDetent(): SpringSpec<T> = spring(
        dampingRatio = 0.76f,
        stiffness = Spring.StiffnessHigh
    )

    /** Critically-damped oiled flywheel glide (sliding selector band, PiP glide, camera pan). */
    fun <T> oiledFlywheel(): SpringSpec<T> = spring(
        dampingRatio = 0.92f,
        stiffness = 520f
    )

    /** Weighted mechanical return spring (swipe-action snapback, PiP ballistic settle). */
    fun <T> weightedReturn(): SpringSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 440f
    )

    /** Elastic micro-pop for armed icons and jewel indicators. */
    fun <T> jewelPop(): SpringSpec<T> = spring(
        dampingRatio = 0.62f,
        stiffness = Spring.StiffnessMedium
    )

    /**
     * Hyperbolic rubber-band resistance (Apple / Braun mechanical stop feel):
     * - Linear 1:1 tracking inside `[-limit, +limit]`.
     * - Smooth asymptotic resistance past `limit` instead of a jarring brick-wall clamp.
     */
    fun rubberBand(
        rawValue: Float,
        limit: Float,
        overshootAllowance: Float = limit * 0.35f,
        resistanceFactor: Float = 0.55f
    ): Float {
        if (limit <= 0f) return 0f
        val absVal = abs(rawValue)
        if (absVal <= limit) return rawValue
        val excess = absVal - limit
        val maxExtra = overshootAllowance.coerceAtLeast(1f)
        val dampedExcess = (excess * resistanceFactor * maxExtra) / (excess * resistanceFactor + maxExtra)
        return rawValue.sign * (limit + dampedExcess)
    }

    /**
     * Asymmetric rubber-band helper for directional swipe controls with distinct min/max travel.
     */
    fun rubberBandRange(
        rawValue: Float,
        minLimit: Float,
        maxLimit: Float,
        overshootPx: Float = 42f
    ): Float {
        return when {
            rawValue > maxLimit -> {
                if (maxLimit <= 0f) {
                    rubberBand(rawValue, limit = 0.001f, overshootAllowance = overshootPx * 0.35f)
                } else {
                    val excess = rawValue - maxLimit
                    val damped = (excess * 0.45f * overshootPx) / (excess * 0.45f + overshootPx)
                    maxLimit + damped
                }
            }
            rawValue < minLimit -> {
                if (minLimit >= 0f) {
                    rubberBand(rawValue, limit = 0.001f, overshootAllowance = overshootPx * 0.35f)
                } else {
                    val excess = minLimit - rawValue
                    val damped = (excess * 0.45f * overshootPx) / (excess * 0.45f + overshootPx)
                    minLimit - damped
                }
            }
            else -> rawValue
        }
    }

    /**
     * Projects natural ballistic coasting endpoint given current [position], release [velocityPxPerSec],
     * and viscous [friction] (higher = heavier oil damping, shorter coast).
     * Derived from exponential decay integral: x_final = x_0 + v_0 / friction.
     */
    fun projectCoastPosition(
        position: Float,
        velocityPxPerSec: Float,
        friction: Float = 5.5f,
        maxThrowPx: Float = 480f
    ): Float {
        if (friction <= 0f || abs(velocityPxPerSec) < 40f) return position
        val delta = (velocityPxPerSec / friction).coerceIn(-maxThrowPx, maxThrowPx)
        return position + delta
    }

    /**
     * 2D ballistic coasting projection for zoomed image/PDF pan & floating PiP throw.
     */
    fun projectCoastOffset(
        position: Offset,
        velocityPxPerSec: Offset,
        friction: Float = 5.2f,
        maxThrowPx: Float = 560f
    ): Offset {
        return Offset(
            x = projectCoastPosition(position.x, velocityPxPerSec.x, friction, maxThrowPx),
            y = projectCoastPosition(position.y, velocityPxPerSec.y, friction, maxThrowPx)
        )
    }

    /**
     * Velocity-aware flick trigger for sibling swipe, pull-to-dismiss, and PiP edge docking:
     * Triggers either when dragged past [distanceThresholdPx] OR on a brisk intentional flick
     * exceeding [velocityThresholdPxPerSec] with at least [minFlickDistancePx] travel.
     */
    fun shouldTriggerDirectionalFlick(
        displacementPx: Float,
        velocityPxPerSec: Float,
        direction: Int,
        distanceThresholdPx: Float,
        velocityThresholdPxPerSec: Float,
        minFlickDistancePx: Float = distanceThresholdPx * 0.28f
    ): Boolean {
        val dir = direction.sign
        if (dir == 0) return false
        val signedDist = displacementPx * dir
        val signedVel = velocityPxPerSec * dir
        if (signedDist >= distanceThresholdPx) return true
        return signedDist >= minFlickDistancePx && signedVel >= velocityThresholdPxPerSec
    }

    /**
     * Computes how many discrete detent steps a radio flywheel should coast after thumb lift.
     */
    fun computeFlywheelCoastDistancePx(
        velocityPxPerSec: Float,
        friction: Float = 4.2f,
        minVelocityPxPerSec: Float = 140f,
        maxCoastPx: Float = 520f
    ): Float {
        if (abs(velocityPxPerSec) < minVelocityPxPerSec || friction <= 0f) return 0f
        return (velocityPxPerSec / friction).coerceIn(-maxCoastPx, maxCoastPx)
    }
}
