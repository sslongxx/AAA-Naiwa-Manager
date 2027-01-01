package com.lx.manager.core.files

/** arke-core 查询语法认识的条件键（`key:value`）。 */
private val FILTER_KEYS = setOf("ext", "size", "dm", "datemodified", "type", "file", "folder", "content")

/** 不带值的布尔条件键：`file:` / `folder:` 后面不吃下一个词。 */
private val FLAG_KEYS = setOf("file", "folder")

/** `size:` 的合法单位（与 arke-core 的 parse_size 一致）。 */
private val SIZE_UNITS = setOf("b", "k", "kb", "m", "mb", "g", "gb", "t", "tb")

private val OPERATOR_ONLY = Regex("^(>=|<=|>|<|=)$")
private val OPERATOR_THEN_VALUE = Regex("^(>=|<=|>|<|=)(.+)$")
private val SIZE_NUMBER = Regex("^(>=|<=|>|<|=)?(\\d+(?:\\.\\d+)?)$")

/** 搜索框输入按空白切词；双引号内的空白不切（与 arke-core 的 tokenizer 一致）。 */
private fun splitSearchTokens(text: String): List<String> {
    val out = ArrayList<String>()
    val current = StringBuilder()
    var quoted = false
    for (ch in text) {
        if (ch == '"') {
            quoted = !quoted
            current.append(ch)
        } else if (ch.isWhitespace() && !quoted) {
            if (current.isNotEmpty()) {
                out += current.toString()
                current.clear()
            }
        } else {
            current.append(ch)
        }
    }
    if (current.isNotEmpty()) out += current.toString()
    return out
}

private fun isFilterTokenRaw(token: String): Boolean {
    val colon = token.indexOf(':')
    if (colon <= 0) return false
    return token.substring(0, colon).lowercase() in FILTER_KEYS
}

/**
 * 规范化查询：容忍用户手写的空格与全角符号，把条件词重新粘成 arke-core 认识的 `key:value`。
 *
 * 处理的常见写法（输出都等于右侧）：
 * - `size: > 10mb` / `size:> 10mb` / `size: >10mb` / `size: > 10 mb` / `size > 10mb` → `size:>10mb`
 * - `type: image` → `type:image`，`ext: pdf;docx` → `ext:pdf;docx`
 * - `dm: today` / `dm: > 2026-01-01` → `dm:today` / `dm:>2026-01-01`
 * - `content: "hello world"` → `content:"hello world"`
 * - 全角冒号 `：` 与全角空格按半角处理
 *
 * 未知的 `foo:bar`（例如网址）与普通关键词保持原样；`file:` / `folder:` 不带值，不吃下一个词。
 */
fun normalizeSearchQuery(raw: String): String {
    if (raw.isBlank()) return ""
    val cleaned = raw
        .replace('\u3000', ' ')
        .replace('：', ':')
        .replace('＞', '>')
        .replace('＜', '<')
        .replace('＝', '=')
    val tokens = splitSearchTokens(cleaned)
    if (tokens.isEmpty()) return ""
    val out = ArrayList<String>(tokens.size)
    var i = 0
    while (i < tokens.size) {
        val token = tokens[i]
        val colon = token.indexOf(':')
        val key = if (colon > 0) token.substring(0, colon).lowercase() else ""
        if (key in FILTER_KEYS) {
            val originalValue = token.substring(colon + 1)
            val isFlag = key in FLAG_KEYS
            if (isFlag) {
                // file: / folder: 是布尔条件，原样输出（小写化键名），不吞后面的词
                out += "$key:"
                i++
                continue
            }
            var value = originalValue
            var next = i + 1
            var consumed = false
            if (value.isEmpty()) {
                if (next < tokens.size) {
                    val after = tokens[next]
                    if (OPERATOR_ONLY.matches(after)) {
                        value = after
                        next++
                        consumed = true
                        if (next < tokens.size && !isFilterTokenRaw(tokens[next])) {
                            value += tokens[next]
                            next++
                        }
                    } else if (!isFilterTokenRaw(after)) {
                        value = after
                        next++
                        consumed = true
                    }
                }
            } else if (OPERATOR_ONLY.matches(value)) {
                // `size:>` 后跟值：`size:> 10mb`
                if (next < tokens.size && !isFilterTokenRaw(tokens[next])) {
                    value += tokens[next]
                    next++
                    consumed = true
                }
            }
            // `size: > 10 mb`：数字与单位分开写时粘回去
            if (key == "size" && SIZE_NUMBER.matches(value) && next < tokens.size &&
                tokens[next].lowercase() in SIZE_UNITS
            ) {
                value += tokens[next]
                next++
                consumed = true
            }
            if (value.isNotEmpty()) {
                out += "$key:$value"
                i = if (consumed) next else i + 1
                continue
            }
            // 值不完整（例如刚敲了 `size:`）：原样保留，等用户继续输入
            out += token
            i++
            continue
        }
        // 没有冒号的写法：`size > 10mb`
        val bareKey = token.lowercase()
        if (bareKey in FILTER_KEYS && bareKey !in FLAG_KEYS && i + 1 < tokens.size) {
            val after = tokens[i + 1]
            val glued = OPERATOR_THEN_VALUE.matchEntire(after)
            if (glued != null) {
                var value = after
                var next = i + 2
                if (bareKey == "size" && SIZE_NUMBER.matches(glued.groupValues[2]) &&
                    next < tokens.size && tokens[next].lowercase() in SIZE_UNITS
                ) {
                    value += tokens[next]
                    next++
                }
                out += "$bareKey:$value"
                i = next
                continue
            }
            if (OPERATOR_ONLY.matches(after) && i + 2 < tokens.size) {
                var value = after + tokens[i + 2]
                var next = i + 3
                if (bareKey == "size" && SIZE_NUMBER.matches(tokens[i + 2]) &&
                    next < tokens.size && tokens[next].lowercase() in SIZE_UNITS
                ) {
                    value += tokens[next]
                    next++
                }
                out += "$bareKey:$value"
                i = next
                continue
            }
        }
        out += token
        i++
    }
    return out.joinToString(" ")
}

/** 搜索框输入按空白切词（先规范化，再切词）；`content:` / `ext:` 等条件词原样保留，交给 arke-core 的查询语法解析。 */
fun queryTokens(query: String): List<String> = splitSearchTokens(normalizeSearchQuery(query))

/** 查询里是否包含某个独立的条件词（大小写不敏感，如 `type:image`；`type: image` 也能认出来）。 */
fun hasQueryToken(query: String, token: String): Boolean =
    queryTokens(query).any { it.equals(token, ignoreCase = true) }

/** 查询里是否带 `content:` 内容搜索条件（只对当前目录 / 递归的本地文件生效，全盘索引不支持）。 */
fun hasContentTerm(query: String): Boolean =
    queryTokens(query).any { it.startsWith("content:", ignoreCase = true) }

/** 是否是 arke-core 认识的条件词（`ext:pdf`、`size:>10mb`、`file:` 等，值必须完整）。 */
fun isFilterToken(token: String): Boolean {
    val colon = token.indexOf(':')
    if (colon <= 0) return false
    val key = token.substring(0, colon).lowercase()
    if (key !in FILTER_KEYS) return false
    if (key in FLAG_KEYS) return true
    val value = token.substring(colon + 1)
    // 只有值、且不是只写了个比较符（`size:>` 这种没写完的不算完整条件）
    return value.isNotEmpty() && !OPERATOR_ONLY.matches(value)
}

/** 查询里识别出的条件词（去掉文件名关键词），用于空状态里逐个移除条件。 */
fun queryFilterTerms(query: String): List<String> =
    queryTokens(query).filter { isFilterToken(it) }

/**
 * 查询去掉条件词后剩下的名称关键词（可能为空：纯条件查询，例如 `size:>10mb`）。
 * 用于区分「没有这个名字」与「条件太严格」两种空结果。
 */
fun queryNameText(query: String): String =
    queryTokens(query).filterNot { isFilterToken(it) }.joinToString(" ")

/** 条件写到一半的词（如 `size:`、`size:>`）：还不算条件，但应该提示用户没写完。 */
fun queryPendingFilterTerms(query: String): List<String> =
    queryTokens(query).filter { token ->
        val colon = token.indexOf(':')
        if (colon <= 0) return@filter false
        val key = token.substring(0, colon).lowercase()
        key in FILTER_KEYS && key !in FLAG_KEYS && !isFilterToken(token)
    }

/** 是否只有条件、没有文件名关键词。 */
fun isFilterOnlyQuery(query: String): Boolean {
    val tokens = queryTokens(query)
    return tokens.isNotEmpty() && tokens.all { isFilterToken(it) }
}
