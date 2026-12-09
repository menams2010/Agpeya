package com.mina.agpeya.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStyleTest {
    private val cream = 0xFFF7F1E3.toInt()
    private val brown = 0xFF2A1C12.toInt()
    private val light = 0xFFEDE6D6.toInt()
    private val night = 0xFF101020.toInt()
    private val sky = 0xFFDDE6F5.toInt()

    @Test
    fun solidCardKeepsItsText() {
        assertEquals(brown, readableText(brown, cream, 1f, night, light, brown))
    }

    @Test
    fun clearCardOverDarkWallpaperTurnsTextLight() {
        assertEquals(light, readableText(brown, cream, 0f, night, light, brown))
        assertEquals(light, readableText(brown, cream, 0.1f, null, light, brown))
    }

    @Test
    fun clearCardOverLightWallpaperKeepsDarkText() {
        assertEquals(brown, readableText(brown, cream, 0f, sky, light, brown))
    }

    @Test
    fun halfClearCardKeepsTextWhileItStillReads() {
        assertEquals(brown, readableText(brown, cream, 0.7f, night, light, brown))
    }

    @Test
    fun blendMixesChannels() {
        assertEquals(0xFF808080.toInt(), blend(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0.5f + 1f / 510))
        assertEquals(21.0, contrast(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01)
    }
}
