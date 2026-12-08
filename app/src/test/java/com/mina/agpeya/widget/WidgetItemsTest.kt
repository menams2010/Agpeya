package com.mina.agpeya.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetItemsTest {
    @Test
    fun theDefaultsAreTheCurrentHourAndTodaysHours() {
        assertEquals(listOf(WidgetItem.HOUR, WidgetItem.DAY), orderedItems(DEFAULT_WIDGET_ITEMS))
    }

    @Test
    fun chosenItemsAreAllKeptInTheirOrder() {
        assertEquals(WidgetItem.entries, orderedItems(setOf(WidgetItem.VERSE, WidgetItem.HOUR, WidgetItem.REMINDER, WidgetItem.DAY)))
        assertEquals(listOf(WidgetItem.DAY, WidgetItem.VERSE), orderedItems(setOf(WidgetItem.VERSE, WidgetItem.DAY)))
    }

    @Test
    fun aShortWidgetShrinksItsItemsAndLeavesOutOnlyWhatStillCannotFit() {
        val all = WidgetItem.entries
        // Items 226 + gaps 24 = 250, plus padding 24: exactly 274 is the natural size.
        assertEquals(StackLayout(all, 1f, compact = false), stackLayout(all, DpSize(320.dp, 274.dp)))
        // 4x2 (about 183 tall): compact items 198 + gaps 24 = 222 shrink to (183 - 24) / 222, all shown.
        val short = stackLayout(all, DpSize(320.dp, 183.dp))
        assertEquals(all, short.shown)
        assertTrue(short.compact)
        assertEquals(159f / 204f, short.scale, 0.001f)
        // 4x1 (about 86 tall): at the smallest size 62 holds the hour (36 x 0.65) and not the day after it.
        val tiny = stackLayout(all, DpSize(320.dp, 86.dp))
        assertEquals(listOf(WidgetItem.HOUR), tiny.shown)
        // The hour alone then has room to grow on a wide widget: 62 / 52.
        assertFalse(tiny.compact)
        assertEquals(62f / 52f, tiny.scale, 0.001f)
        // The first item is shown even when nothing fits.
        assertEquals(listOf(WidgetItem.DAY), stackLayout(listOf(WidgetItem.DAY, WidgetItem.VERSE), DpSize(320.dp, 30.dp)).shown)
        // Two items fit a 4x2 widget as they are.
        val two = listOf(WidgetItem.HOUR, WidgetItem.DAY)
        assertEquals(StackLayout(two, 1f, compact = false), stackLayout(two, DpSize(320.dp, 154.dp)))
    }

    @Test
    fun stackedItemsGrowWithATallerWidgetUpToTheCap() {
        val all = WidgetItem.entries
        assertEquals(1.25f, stackLayout(all, DpSize(320.dp, 24.dp + 312.5.dp)).scale, 0.001f)
        assertEquals(MAX_STACK_SCALE, stackLayout(all, DpSize(373.dp, 900.dp)).scale, 0.001f)
        // A narrow widget (2 columns) doesn't grow, however tall it is; 3 columns grow part way.
        assertEquals(1f, stackLayout(all, DpSize(180.dp, 900.dp)).scale, 0.001f)
        assertEquals(276f / 240f, stackLayout(all, DpSize(276.dp, 900.dp)).scale, 0.001f)
    }

    @Test
    fun aTallStackUsesItsSpareRoomForALargeCentredHourPicture() {
        val all = WidgetItem.entries
        // Natural size: no room to spare, so the hour keeps its small picture.
        assertNull(stackPictureSize(all, DpSize(320.dp, 274.dp), 1f))
        // 600 tall at the full 1.5 scale: 600 - 24 - 375 - 12 - 8 = 181 is all the picture's.
        assertEquals(181.dp, stackPictureSize(all, DpSize(320.dp, 600.dp), 1.5f))
        // Fewer items leave more room, so the picture grows, up to the widget's width less its padding.
        assertEquals(296.dp, stackPictureSize(listOf(WidgetItem.HOUR, WidgetItem.DAY), DpSize(320.dp, 600.dp), 1.5f))
        // Without the current hour there is no picture to show.
        assertNull(stackPictureSize(listOf(WidgetItem.DAY, WidgetItem.VERSE), DpSize(320.dp, 600.dp), 1.5f))
    }

    @Test
    fun unknownOrEmptyItemsMeanNothingChosen() {
        assertNull(widgetItems(null))
        assertNull(widgetItems(emptySet()))
        assertNull(widgetItems(setOf("SOMETHING_ELSE")))
        assertEquals(setOf(WidgetItem.VERSE), widgetItems(setOf("VERSE", "SOMETHING_ELSE")))
    }
}
