package com.mina.agpeya.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStyleTest {
    @Test
    fun autoPicksByShape() {
        assertEquals(WidgetStyle.REMINDER, WidgetStyle.AUTO.resolve(DpSize(300.dp, 60.dp)))
        assertEquals(WidgetStyle.HOUR, WidgetStyle.AUTO.resolve(DpSize(150.dp, 150.dp)))
        assertEquals(WidgetStyle.DAY, WidgetStyle.AUTO.resolve(DpSize(320.dp, 150.dp)))
    }

    @Test
    fun aChosenStyleIgnoresTheSize() {
        assertEquals(WidgetStyle.VERSE, WidgetStyle.VERSE.resolve(DpSize(150.dp, 60.dp)))
    }

    @Test
    fun unknownOrMissingStyleFallsBackToAuto() {
        assertEquals(WidgetStyle.AUTO, widgetStyle(null))
        assertEquals(WidgetStyle.AUTO, widgetStyle("SOMETHING_ELSE"))
        assertEquals(WidgetStyle.DAY, widgetStyle("DAY"))
    }
}
