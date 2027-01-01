package com.lx.manager.core.intent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchShortcutTest {
    @Test
    fun normalizesShortcutQuery() {
        assertNull(SearchShortcut.normalizeShortcutQuery(null))
        assertNull(SearchShortcut.normalizeShortcutQuery("   "))
        assertEquals("size:>10mb", SearchShortcut.normalizeShortcutQuery(" size:>10mb "))
        assertEquals("报告 陈", SearchShortcut.normalizeShortcutQuery("报告 陈"))
    }

    @Test
    fun shortcutIdsAreStableAndDistinct() {
        val plain = SearchShortcut.shortcutId(null)
        assertEquals(plain, SearchShortcut.shortcutId("   "))
        val byQuery = SearchShortcut.shortcutId("size:>10mb")
        assertEquals(byQuery, SearchShortcut.shortcutId("size:>10mb"))
        assertNotEquals(plain, byQuery)
        assertNotEquals(byQuery, SearchShortcut.shortcutId("size:>1gb"))
    }
}
