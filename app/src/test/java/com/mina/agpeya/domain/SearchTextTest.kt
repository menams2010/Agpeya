package com.mina.agpeya.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextTest {
    @Test
    fun foldsArabicForms() {
        assertEquals("ارحمني يا الله", normalizeSearch("ارْحَمْنِي يا أَلله"))
        assertTrue(normalizeSearch("صلاة الساعة التاسعة").contains(normalizeSearch("الساعه التاسعه")))
        assertEquals("psalm 50", normalizeSearch("  Psalm   50 "))
    }
}
