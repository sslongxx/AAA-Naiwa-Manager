package com.lx.manager.core.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecksumMatchTest {
    private val sums = FileInspect.Checksums(
        md5 = "d41d8cd98f00b204e9800998ecf8427e",
        sha1 = "da39a3ee5e6b4b0d3255bfef95601890afd80709",
        sha256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    )

    @Test
    fun matchesMd5IgnoringCaseAndWhitespace() {
        val v = ChecksumMatch.compare(" D41D8CD98F00B204E9800998ECF8427E ", sums)!!
        assertEquals("MD5", v.algorithm)
        assertTrue(v.matches)
    }

    @Test
    fun matchesSha1AndSha256() {
        val sha1 = ChecksumMatch.compare(sums.sha1, sums)!!
        assertEquals("SHA-1", sha1.algorithm)
        assertTrue(sha1.matches)
        val sha256 = ChecksumMatch.compare(sums.sha256.uppercase(), sums)!!
        assertEquals("SHA-256", sha256.algorithm)
        assertTrue(sha256.matches)
    }

    @Test
    fun reportsMismatchForRightLengthWrongValue() {
        val v = ChecksumMatch.compare("0".repeat(64), sums)!!
        assertEquals("SHA-256", v.algorithm)
        assertFalse(v.matches)
    }

    @Test
    fun rejectsEmptyWrongLengthAndNonHex() {
        assertNull(ChecksumMatch.compare("", sums))
        assertNull(ChecksumMatch.compare("abc123", sums))
        assertNull(ChecksumMatch.compare("z".repeat(32), sums))
    }
}
