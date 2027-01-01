package com.lx.manager.core

import com.lx.manager.core.i18n.UiLang

/** 奶蛙版品牌差异：奶蛙形象、内置默认背景，保留原包名。 */
object Branding {
    const val APP_NAME = "AAA奶蛙管理器"
    const val APP_NAME_EN = "AAA Naiwa Manager"
    const val EDITION_KEY = "naiwa"
    const val EDITION_LABEL = "奶蛙版"
    const val HAS_DEFAULT_WALLPAPER = true

    /** 应用显示名：跟随界面语言（英文界面显示英文名，其余显示默认名）。 */
    fun appName(): String = if (UiLang.english) APP_NAME_EN else APP_NAME
}
