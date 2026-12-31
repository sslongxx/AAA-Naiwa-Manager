package com.lx.manager.core.i18n

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class UiTextTest {

    @After
    fun reset() {
        UiLang.english = false
    }

    @Test
    fun translatesKnownStringsAndFallsBack() {
        UiLang.english = false
        assertEquals("设置", tr("设置"))
        UiLang.english = true
        assertEquals("Settings", tr("设置"))
        assertEquals("未收录的文案", tr("未收录的文案"))
        UiLang.english = false
        assertEquals("设置", tr("设置"))
    }
}
