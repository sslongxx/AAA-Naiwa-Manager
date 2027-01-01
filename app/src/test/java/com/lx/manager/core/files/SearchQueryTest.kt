package com.lx.manager.core.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {
    @Test
    fun splitsQueryOnWhitespace() {
        assertEquals(listOf("report", "ext:pdf"), queryTokens("  report   ext:pdf  "))
        assertTrue(queryTokens("   ").isEmpty())
    }

    @Test
    fun matchesConditionTokenExactlyAndCaseInsensitively() {
        assertTrue(hasQueryToken("a TYPE:image b", "type:image"))
        assertFalse(hasQueryToken("type:imagefoo", "type:image"))
        assertFalse(hasQueryToken("", "type:image"))
    }

    @Test
    fun detectsContentTerm() {
        assertTrue(hasContentTerm("notes Content:budget"))
        assertTrue(hasContentTerm("content:"))
        assertFalse(hasContentTerm("notes type:image"))
        assertFalse(hasContentTerm(""))
    }

    @Test
    fun gluesSpacesInsideFilterTerms() {
        // 截图里的写法：冒号后、操作符后、数字与单位之间带空格
        assertEquals("size:>10mb", normalizeSearchQuery("size: > 10mb"))
        assertEquals("size:>10mb", normalizeSearchQuery("size:> 10mb"))
        assertEquals("size:>10mb", normalizeSearchQuery("size: >10mb"))
        assertEquals("size:>10mb", normalizeSearchQuery("size: > 10 mb"))
        assertEquals("size:>10mb", normalizeSearchQuery("size > 10mb"))
        assertEquals("size:>10mb", normalizeSearchQuery("size >10 mb"))
        assertEquals("size:>=1gb", normalizeSearchQuery("size: >= 1 gb"))
        assertEquals("type:image", normalizeSearchQuery("type: image"))
        assertEquals("ext:pdf,docx", normalizeSearchQuery("ext: pdf,docx"))
        assertEquals("dm:today", normalizeSearchQuery("dm: today"))
        assertEquals("dm:>2026-01-01", normalizeSearchQuery("dm: > 2026-01-01"))
        assertEquals("content:\"hello world\"", normalizeSearchQuery("content: \"hello world\""))
        // 条件与关键词混写：只粘条件，关键词保持原样
        assertEquals("report size:>10mb dm:today", normalizeSearchQuery("report size: > 10mb dm: today"))
        assertEquals("type:image size:>10mb", normalizeSearchQuery("type:image size: >10 mb"))
        // 输出可直接作为查询使用：规范化结果里的条件词能被识别
        assertEquals(listOf("size:>10mb"), queryFilterTerms("size: > 10mb"))
        assertTrue(isFilterOnlyQuery("size: > 10mb"))
        assertEquals("", queryNameText("size: > 10mb"))
    }

    @Test
    fun normalizesFullWidthPunctuation() {
        assertEquals("size:>10mb", normalizeSearchQuery("size： ＞ 10mb"))
        assertEquals("type:image report", normalizeSearchQuery("type：image　report"))
    }

    @Test
    fun keepsUnknownTokensAndFlagsIntact() {
        // 网址类 token 不是条件词，不能被改写
        assertEquals("http://example.com size:>10mb", normalizeSearchQuery("http://example.com size: > 10mb"))
        // file: / folder: 是布尔条件，不吃后面的词
        assertEquals("file: report", normalizeSearchQuery("file: report"))
        assertEquals("folder: logs", normalizeSearchQuery("folder: logs"))
        assertEquals("file: folder: report", normalizeSearchQuery("file: folder: report"))
        // 条件后面紧跟另一个条件时，不把后者当值吞掉
        assertEquals("size: type:image", normalizeSearchQuery("size: type:image"))
        // 刚敲到一半的条件原样保留
        assertEquals("size:", normalizeSearchQuery("size:"))
        assertEquals("size:>", normalizeSearchQuery("size:>"))
    }

    @Test
    fun exposesFilterTermsAndNameText() {
        assertEquals(listOf("ext:pdf", "size:>10mb"), queryFilterTerms("report ext:pdf size: > 10 mb"))
        assertEquals("report", queryNameText("report ext:pdf size: > 10 mb"))
        assertFalse(isFilterOnlyQuery("report ext:pdf"))
        assertFalse(isFilterOnlyQuery(""))
        assertTrue(queryFilterTerms("report").isEmpty())
        // 高亮只看关键词，不会把条件词也算进去
        assertEquals(listOf("report"), highlightLikeTokens("report ext:pdf size: > 10mb"))
    }

    private fun highlightLikeTokens(query: String): List<String> =
        queryTokens(query).filter { !it.contains(':') }

    @Test
    fun detectsHalfTypedFilters() {
        assertEquals(listOf("size:"), queryPendingFilterTerms("size:"))
        assertEquals(listOf("size:>"), queryPendingFilterTerms("report size:>"))
        assertTrue(queryPendingFilterTerms("size:>10mb").isEmpty())
        assertTrue(queryPendingFilterTerms("file: report").isEmpty())
        assertTrue(queryPendingFilterTerms("foo:bar report").isEmpty())
    }
}
