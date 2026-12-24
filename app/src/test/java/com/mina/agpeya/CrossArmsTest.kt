package com.mina.agpeya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossArmsTest {
    @Test
    fun hoursStayInOrderAndAreSharedEvenly() {
        for (n in 0..12) {
            val items = (1..n).toList()
            val arms = crossArms(items)
            assertEquals(4, arms.size)
            assertEquals(items, arms.flatten())
            assertTrue(arms.maxOf { it.size } - arms.minOf { it.size } <= 1)
        }
        assertEquals(listOf(3, 2, 2, 2), crossArms((1..9).toList()).map { it.size })
    }
}
