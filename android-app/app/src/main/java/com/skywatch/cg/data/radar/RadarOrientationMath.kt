package com.skywatch.cg.data.radar

import kotlin.math.atan2

fun normalizeAzimuthDegrees(value: Float): Float = ((value % 360f) + 360f) % 360f

fun shortestAzimuthDeltaDegrees(from: Float, to: Float): Float {
    val delta = normalizeAzimuthDegrees(to) - normalizeAzimuthDegrees(from)
    return when {
        delta > 180f -> delta - 360f
        delta < -180f -> delta + 360f
        else -> delta
    }
}

fun smoothAzimuthDegrees(previous: Float?, current: Float, factor: Float = 0.2f): Float {
    val normalized = normalizeAzimuthDegrees(current)
    if (previous == null || factor >= 1f) return normalized
    if (factor <= 0f) return normalizeAzimuthDegrees(previous)
    return normalizeAzimuthDegrees(previous + shortestAzimuthDeltaDegrees(previous, normalized) * factor)
}

fun hasRotationVectorSensor(sensorAvailable: Boolean): Boolean = sensorAvailable

/**
 * Para onde a pessoa olha, em graus magnéticos, a partir da matriz de rotação do sensor.
 * Em retrato soma o topo do celular e as costas: vale deitado ou em pé, sem salto.
 * shortcut: em paisagem só vale com o celular em pé; deitado em paisagem não é tratado.
 */
fun lookAzimuthDegrees(rotationMatrix: FloatArray, displayRotation: Int): Float {
    val portrait = displayRotation == 0
    val east = (if (portrait) rotationMatrix[1] else 0f) - rotationMatrix[2]
    val north = (if (portrait) rotationMatrix[4] else 0f) - rotationMatrix[5]
    return Math.toDegrees(atan2(east.toDouble(), north.toDouble())).toFloat()
}
