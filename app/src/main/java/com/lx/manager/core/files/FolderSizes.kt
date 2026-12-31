package com.lx.manager.core.files

import com.lx.manager.core.storage.Entry
import com.lx.manager.core.storage.RemoteNode
import com.lx.manager.core.storage.StorageNode
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * 文件夹总大小（默认关闭，由设置里的「显示文件夹大小」开启）。
 * 只在列表 / 网格可见条目需要时按需计算：限制并发、递归遍历后缓存，键包含目录修改时间，
 * 目录内容变化后会重新统计。网络位置跳过，避免逐层远程列目录。
 */
object FolderSizes {
    private const val MAX_ENTRIES = 200_000
    private const val MAX_CACHE = 4000
    private val cache = ConcurrentHashMap<String, Long>()
    private val gate = Semaphore(2)

    private fun key(entry: Entry): String = "${entry.node.key}:${entry.modifiedAt ?: 0L}"

    /** 已缓存的大小；未计算或正在计算返回 null。 */
    fun peek(entry: Entry): Long? = cache[key(entry)]

    suspend fun sizeOf(entry: Entry): Long? {
        if (!entry.isDirectory) return entry.sizeBytes
        if (entry.node is RemoteNode) return null
        val k = key(entry)
        cache[k]?.let { return it }
        return gate.withPermit {
            cache[k]?.let { return@withPermit it }
            val size = withContext(Dispatchers.IO) { measure(entry.node) } ?: return@withPermit null
            if (cache.size > MAX_CACHE) cache.clear()
            cache[k] = size
            size
        }
    }

    private suspend fun measure(root: StorageNode): Long? {
        var total = 0L
        var visited = 0
        val stack = ArrayDeque<StorageNode>()
        val seen = HashSet<String>()
        stack.add(root)
        try {
            while (stack.isNotEmpty()) {
                coroutineContext.ensureActive()
                val node = stack.removeLast()
                if (++visited > MAX_ENTRIES) break
                if (node.isDirectory) {
                    if (!seen.add(node.key)) continue
                    val children = node.list(showHidden = true)
                    for (child in children) stack.add(child)
                } else {
                    total += node.sizeBytes ?: 0L
                }
            }
            return total
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return null
        }
    }
}
