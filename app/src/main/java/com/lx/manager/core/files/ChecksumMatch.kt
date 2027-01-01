package com.lx.manager.core.files

/**
 * 属性页的「校验和对比」：把用户粘贴的校验值（可带空格、换行或大写）与文件算出的
 * MD5 / SHA-1 / SHA-256 对应比较，按长度判断输入的是哪一种。
 */
object ChecksumMatch {
    /** [algorithm] 为 MD5 / SHA-1 / SHA-256 之一；[matches] 表示与文件的该值一致。 */
    data class Verdict(val algorithm: String, val matches: Boolean)

    /** 输入为空、含非十六进制字符或长度不是 32 / 40 / 64 时返回 null。 */
    fun compare(input: String, sums: FileInspect.Checksums): Verdict? {
        val text = input.filterNot { it.isWhitespace() }.lowercase()
        if (text.isEmpty() || !text.all { it in '0'..'9' || it in 'a'..'f' }) return null
        return when (text.length) {
            32 -> Verdict("MD5", text == sums.md5)
            40 -> Verdict("SHA-1", text == sums.sha1)
            64 -> Verdict("SHA-256", text == sums.sha256)
            else -> null
        }
    }
}
