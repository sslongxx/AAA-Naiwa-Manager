package com.lx.manager.core.intent

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.lx.manager.MainActivity
import com.lx.manager.R
import com.lx.manager.core.Branding
import com.lx.manager.core.files.FileNames

/**
 * 搜索快捷方式：
 * 1. 长按桌面图标出现的「全盘搜索」（动态快捷方式，标签跟随界面语言）；
 * 2. 在「更多」菜单里固定到桌面的搜索图标（可不带关键词，也可固定当前搜索词）。
 *
 * 快捷方式用自定义 action + `arke://search?query=…` 启动主界面：
 * - 不带 `query` 表示进入空白全盘搜索；
 * - 带 `query`（可能是 `size:>10mb` 这类条件写法）表示进入全盘搜索并直接搜该关键词。
 */
object SearchShortcut {
    const val ACTION_OPEN_SEARCH = "com.lx.manager.action.OPEN_SEARCH"
    const val HOST = "search"
    const val PARAM_QUERY = "query"

    private const val ID_PREFIX = "search:"
    private const val QUICK_ID = "search:quick"

    fun shortcutId(query: String?): String {
        val key = query?.trim().orEmpty()
        return if (key.isEmpty()) QUICK_ID else ID_PREFIX + Integer.toHexString(key.hashCode())
    }

    /** 把快捷方式上的 query 参数规整为「非空关键词或 null」。 */
    fun normalizeShortcutQuery(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

    /** 点击快捷方式时启动主界面的 Intent；data URI 因关键词不同而不同，便于系统区分与更新。 */
    fun launchIntent(context: Context, query: String? = null): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_SEARCH
            data = Uri.Builder()
                .scheme(FolderShortcut.SCHEME)
                .authority(HOST)
                .apply {
                    val q = normalizeShortcutQuery(query)
                    if (q != null) appendQueryParameter(PARAM_QUERY, q)
                }
                .build()
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }

    /** 把搜索固定到桌面；桌面（launcher）不支持或拒绝时返回 false。 */
    fun requestPin(context: Context, query: String?, label: String): Boolean {
        val app = context.applicationContext
        val q = normalizeShortcutQuery(query)
        val short = FileNames.shortcutLabel(label.ifBlank { labelFor(false) })
        val long = "${Branding.appName()} · " + FileNames.shortcutLabel(label.ifBlank { labelFor(false) }, 48)
        val info = ShortcutInfoCompat.Builder(app, shortcutId(q))
            .setShortLabel(short)
            .setLongLabel(long)
            .setIcon(IconCompat.createWithResource(app, R.mipmap.ic_launcher))
            .setIntent(launchIntent(app, q))
            .build()
        return runCatching { ShortcutManagerCompat.requestPinShortcut(app, info, null) }
            .getOrDefault(false)
    }

    /**
     * 同步长按图标菜单里的动态快捷方式（只有「全盘搜索」一个，保持简单）。
     * 在启动与切换界面语言时调用，保证菜单项文案跟当前语言一致。
     */
    fun syncDynamicShortcuts(context: Context, english: Boolean = false) {
        val app = context.applicationContext
        val label = labelFor(english)
        val info = ShortcutInfoCompat.Builder(app, QUICK_ID)
            .setShortLabel(label)
            .setLongLabel("${Branding.appName()} · $label")
            .setIcon(IconCompat.createWithResource(app, R.mipmap.ic_launcher))
            .setIntent(launchIntent(app, null))
            .build()
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(app, listOf(info)) }
    }

    private fun labelFor(english: Boolean): String = if (english) "Global search" else "全盘搜索"
}
