package com.lx.manager.core.files

import com.lx.manager.core.storage.StorageNode
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import com.lx.manager.core.i18n.trF

/** 属性页用的只读检查：文件校验和、文件夹条目数与总大小。全部可取消。 */
object FileInspect {
    private const val BUFFER_SIZE = 64 * 1024
    private const val PROGRESS_STEP = 1024L * 1024L

    /** 一个文件同时算出的三种常用校验和（小写十六进制）。 */
    data class Checksums(val md5: String, val sha1: String, val sha256: String)

    /** 一次读取同时算出 MD5 / SHA-1 / SHA-256；[onProgress] 回调已读字节数（每约 1MB 一次），协程取消会立刻停下。 */
    suspend fun checksums(node: StorageNode, onProgress: (Long) -> Unit = {}): Checksums {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val input = node.openInput() ?: throw IOException(trF("无法读取：%1\$s", node.name))
        input.use { stream ->
            val buffer = ByteArray(BUFFER_SIZE)
            var total = 0L
            var reported = 0L
            while (true) {
                coroutineContext.ensureActive()
                val read = stream.read(buffer)
                if (read < 0) break
                md5.update(buffer, 0, read)
                sha1.update(buffer, 0, read)
                sha256.update(buffer, 0, read)
                total += read
                if (total - reported >= PROGRESS_STEP) {
                    reported = total
                    onProgress(total)
                }
            }
            onProgress(total)
        }
        return Checksums(hex(md5.digest()), hex(sha1.digest()), hex(sha256.digest()))
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    /** 递归统计文件夹里的条目数（含子目录与文件）与文件总字节数。 */
    suspend fun directorySummary(node: StorageNode, onProgress: (Long) -> Unit = {}): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        val queue = ArrayDeque<StorageNode>()
        queue.add(node)
        var scanned = 0
        while (queue.isNotEmpty()) {
            coroutineContext.ensureActive()
            val dir = queue.removeFirst()
            val children = runCatching { dir.list(showHidden = true) }.getOrElse { emptyList() }
            for (child in children) {
                count++
                if (child.isDirectory) {
                    queue.add(child)
                } else {
                    bytes += child.sizeBytes ?: 0L
                }
            }
            scanned++
            if (scanned % 20 == 0) onProgress(count.toLong())
        }
        onProgress(count.toLong())
        return count to bytes
    }
}
