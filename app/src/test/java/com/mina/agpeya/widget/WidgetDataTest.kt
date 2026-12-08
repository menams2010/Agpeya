package com.mina.agpeya.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetDataTest {
    private val hours = (0 until 10).toList()

    @Test
    fun windowKeepsShortDaysWhole() {
        assertEquals(listOf(0, 1, 2), WidgetData.window(listOf(0, 1, 2), 1))
    }

    @Test
    fun windowCentersTheCurrentHourAndStaysInsideTheDay() {
        assertEquals((0 until 7).toList(), WidgetData.window(hours, 0))
        assertEquals((2 until 9).toList(), WidgetData.window(hours, 5))
        assertEquals((3 until 10).toList(), WidgetData.window(hours, 9))
    }
}
