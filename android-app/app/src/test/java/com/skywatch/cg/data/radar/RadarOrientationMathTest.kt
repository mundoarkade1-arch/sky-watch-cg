package com.skywatch.cg.data.radar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarOrientationMathTest {
    @Test fun normalizesNorthAndEast() {
        assertEquals(0f, normalizeAzimuthDegrees(0f), 0.001f)
        assertEquals(90f, normalizeAzimuthDegrees(90f), 0.001f)
    }

    @Test fun crossesZeroUsingShortestPath() {
        assertEquals(2f, shortestAzimuthDeltaDegrees(359f, 1f), 0.001f)
        assertEquals(0f, normalizeAzimuthDegrees(smoothAzimuthDegrees(359f, 1f, 0.5f)), 0.001f)
    }

    @Test fun smoothsWithoutJumping() {
        assertEquals(10f, smoothAzimuthDegrees(0f, 50f, 0.2f), 0.001f)
        assertTrue(smoothAzimuthDegrees(null, 370f) == 10f)
    }

    // Matrizes de rotação: linhas leste/norte/cima, colunas eixos X/Y/Z do celular.
    @Test fun lookAzimuthFlatPhoneUsesTopEdge() {
        val flatTopNorth = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        assertEquals(0f, lookAzimuthDegrees(flatTopNorth, 0), 0.01f)
    }

    @Test fun lookAzimuthUprightPhoneUsesBack() {
        val uprightFacingNorth = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 1f, 0f)
        val uprightFacingEast = floatArrayOf(0f, 0f, -1f, -1f, 0f, 0f, 0f, 1f, 0f)
        assertEquals(0f, lookAzimuthDegrees(uprightFacingNorth, 0), 0.01f)
        assertEquals(90f, lookAzimuthDegrees(uprightFacingEast, 0), 0.01f)
        assertEquals(90f, lookAzimuthDegrees(uprightFacingEast, 1), 0.01f)
    }

    @Test fun absentSensorIsSupported() {
        assertEquals(false, hasRotationVectorSensor(false))
        assertEquals(true, hasRotationVectorSensor(true))
    }
}
