package com.ais.vehiclediagnostics.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CarouselSettleTest {
    @Test
    fun slowReleaseUsesNearestCard() {
        assertEquals(1f, resolveCarouselSettleTarget(0.72f, 120f, 500f), 0.001f)
        assertEquals(0f, resolveCarouselSettleTarget(0.24f, -120f, 500f), 0.001f)
    }

    @Test
    fun mediumFlickAdvancesInFingerDirection() {
        assertEquals(1f, resolveCarouselSettleTarget(0.10f, -1_000f, 500f), 0.001f)
        assertEquals(-1f, resolveCarouselSettleTarget(-0.10f, 1_000f, 500f), 0.001f)
    }

    @Test
    fun fastFlickCanSkipCardsButIsCapped() {
        assertEquals(3f, resolveCarouselSettleTarget(0f, -3_000f, 100f), 0.001f)
        assertEquals(-3f, resolveCarouselSettleTarget(0f, 3_000f, 100f), 0.001f)
    }

    @Test
    fun invalidStepFallsBackToNearestCard() {
        assertEquals(2f, resolveCarouselSettleTarget(1.7f, -1_000f, 0f), 0.001f)
    }
}
