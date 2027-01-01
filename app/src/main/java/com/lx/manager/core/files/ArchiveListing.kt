package com.lx.manager.core.files

import com.lx.manager.nativebridge.NativeArchiveItem

/** 压缩包内当前层级的一项（由扁平条目列表按前缀归并出直接子项）。 */
data class ArchiveChild(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val encrypted: Boolean = false,
)

/**
 * 把压缩包的扁平条目列表归并成 `prefix` 这一层的直接子项：
 * 目录排在前、同级按名称忽略大小写排序；隐式目录（只有文件路径、没有目录条目）也会补出来。
 * `prefix` 为空表示根层，否则应以 `/` 结尾。
 */
fun archiveChildren(items: List<NativeArchiveItem>, prefix: String): List<ArchiveChild> {
    val map = LinkedHashMap<String, ArchiveChild>()
    for (item in items) {
        if (prefix.isNotEmpty() && !item.path.startsWith(prefix)) continue
        val rest = item.path.removePrefix(prefix)
        if (rest.isEmpty()) continue
        val slash = rest.indexOf('/')
        if (slash < 0) {
            if (item.isDir) {
                map.putIfAbsent(
                    rest,
                    ArchiveChild(name = rest, path = item.path, isDir = true, size = 0),
                )
            } else {
                map[rest] = ArchiveChild(
                    name = rest,
                    path = item.path,
                    isDir = false,
                    size = item.size,
                    encrypted = item.encrypted,
                )
            }
        } else {
            val dirName = rest.substring(0, slash)
            val dirPath = prefix + dirName
            map.putIfAbsent(
                dirName,
                ArchiveChild(name = dirName, path = dirPath, isDir = true, size = 0),
            )
        }
    }
    return map.values.sortedWith(
        compareBy<ArchiveChild> { if (it.isDir) 0 else 1 }
            .thenBy { it.name.lowercase() },
    )
}

/** 包内搜索：在全包已读条目里按文件名过滤（忽略大小写），最多返回 [limit] 条。 */
fun searchArchiveItems(items: List<NativeArchiveItem>, query: String, limit: Int = 200): List<NativeArchiveItem> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    return items.asSequence()
        .filter { it.path.substringAfterLast('/').contains(q, ignoreCase = true) }
        .take(limit)
        .toList()
}

/**
 * 把用户勾选的条目（文件或目录）展开为实际要解出的清单：
 * 目录展开为其下全部已读子文件，目录本身也保留（先建目录）；文件按原路径保留。
 * 结果顺序：目录按路径深度、再按路径排序；文件按路径排序。
 */
fun expandArchiveSelection(items: List<NativeArchiveItem>, selected: Set<String>): List<ArchiveChild> {
    if (selected.isEmpty()) return emptyList()
    val dirs = LinkedHashMap<String, ArchiveChild>()
    val files = LinkedHashMap<String, ArchiveChild>()
    for (raw in selected) {
        val path = raw.trimEnd('/')
        if (path.isEmpty()) continue
        val explicitFile = items.firstOrNull { it.path.trimEnd('/') == path && !it.isDir }
        val subItems = items.filter { it.path.startsWith("$path/") }
        val isDir = explicitFile == null && (items.any { it.path.trimEnd('/') == path && it.isDir } || subItems.isNotEmpty())
        if (isDir) {
            dirs[path] = ArchiveChild(name = path.substringAfterLast('/'), path = path, isDir = true, size = 0)
            for (item in subItems) {
                if (!item.isDir) {
                    files.putIfAbsent(
                        item.path,
                        ArchiveChild(
                            name = item.path.substringAfterLast('/'),
                            path = item.path,
                            isDir = false,
                            size = item.size,
                            encrypted = item.encrypted,
                        ),
                    )
                }
            }
        } else if (explicitFile != null) {
            files[explicitFile.path] = ArchiveChild(
                name = explicitFile.path.substringAfterLast('/'),
                path = explicitFile.path,
                isDir = false,
                size = explicitFile.size,
                encrypted = explicitFile.encrypted,
            )
        }
    }
    val dirList = dirs.values.sortedWith(compareBy({ it.path.count { ch -> ch == '/' } }, { it.path }))
    return dirList + files.values.sortedBy { it.path }
}
