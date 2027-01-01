package com.lx.manager.core

import com.lx.manager.core.i18n.UiLang

/** 标准版（LX管理器）品牌差异：无默认背景、旧版橙红配色与红色文件夹图标，独立包名。 */
object Branding {
    const val APP_NAME = "LX管理器"
    const val APP_NAME_EN = "LX Manager"
    const val EDITION_KEY = "standard"
    const val EDITION_LABEL = "标准版"
    const val HAS_DEFAULT_WALLPAPER = false

    /** 应用显示名：跟随界面语言（英文界面显示英文名，其余显示默认名）。 */
    fun appName(): String = if (UiLang.english) APP_NAME_EN else APP_NAME
}
