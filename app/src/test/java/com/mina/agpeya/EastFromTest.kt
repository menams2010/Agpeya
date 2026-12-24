package com.mina.agpeya

import org.junit.Assert.assertEquals
import org.junit.Test

class EastFromTest {
    @Test
    fun eastIsOnTheRightWhenFacingNorthAndOnTheLeftWhenFacingSouth() {
        assertEquals(90f, eastFrom(0f), 0.01f)
        assertEquals(0f, eastFrom(90f), 0.01f)
        assertEquals(-90f, eastFrom(180f), 0.01f)
        assertEquals(100f, eastFrom(350f), 0.01f)
        assertEquals(-179f, eastFrom(269f), 0.01f)
    }

    @Test
    fun smoothingCrossesNorthTheShortWay() {
        assertEquals(50f, smoothHeading(null, 50f), 0.01f)
        assertEquals(12f, smoothHeading(10f, 20f), 0.01f)
        assertEquals(359.4f, smoothHeading(359f, 1f), 0.01f)
        assertEquals(0.6f, smoothHeading(1f, 359f), 0.01f)
    }
}
