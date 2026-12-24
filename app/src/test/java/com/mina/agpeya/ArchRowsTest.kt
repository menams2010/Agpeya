package com.mina.agpeya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchRowsTest {
    @Test
    fun everyHourIsKeptInOrderAndOnlyTheTopRowsAreShort() {
        for (across in 3..4) for (n in 0..12) {
            val items = (1..n).toList()
            val rows = archRows(items, across)
            assertEquals(items, rows.flatten())
            assertTrue(rows.all { it.size in 1..across })
            assertEquals(rows.map { it.size }.sorted(), rows.map { it.size })
        }
        assertEquals(listOf(1, 3, 3, 3), archRows((1..10).toList()).map { it.size })
        assertEquals(listOf(2, 4, 4), archRows((1..10).toList(), 4).map { it.size })
        assertEquals(listOf(2, 3, 4), archRows((1..9).toList(), 4).map { it.size })
        assertEquals(listOf(1, 3, 4), archRows((1..8).toList(), 4).map { it.size })
    }
}
