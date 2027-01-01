package com.lx.manager.core.intent

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContentPathTest {
    private val primary = File("/storage/emulated/0")
    private val volumes: (String) -> File = { v -> File("/storage", v) }

    @Test
    fun resolvesExternalStorageDocumentIds() {
        assertEquals(
            File("/storage/emulated/0/Download/a.zip"),
            ContentPath.resolveDocumentId("primary:Download/a.zip", primary, volumes),
        )
        assertEquals(
            File("/storage/1234-ABCD/DCIM/b.jpg"),
            ContentPath.resolveDocumentId("1234-ABCD:DCIM/b.jpg", primary, volumes),
        )
        // 整卷（冒号后为空）就是卷根目录
        assertEquals(primary, ContentPath.resolveDocumentId("primary:", primary, volumes))
    }

    @Test
    fun resolvesRawAndHomeIds() {
        assertEquals(
            File("/storage/emulated/0/x.txt"),
            ContentPath.resolveDocumentId("raw:/storage/emulated/0/x.txt", primary, volumes),
        )
        assertEquals(
            File("/storage/emulated/0/Documents/notes/a.txt"),
            ContentPath.resolveDocumentId("home:notes/a.txt", primary, volumes),
        )
    }

    @Test
    fun rejectsMalformedIdsAndTraversal() {
        assertNull(ContentPath.resolveDocumentId("", primary, volumes))
        assertNull(ContentPath.resolveDocumentId("no-colon", primary, volumes))
        assertNull(ContentPath.resolveDocumentId("raw:relative/path", primary, volumes))
        assertNull(ContentPath.resolveDocumentId("primary:../etc/passwd", primary, volumes))
        assertNull(ContentPath.resolveDocumentId("raw:/storage/../etc/passwd", primary, volumes))
    }
}
