package com.lx.manager.core.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveCreatorTest {

    @Test
    fun cleanBaseNameStripsMatchingExtension() {
        assertEquals("photos", ArchiveCreator.cleanBaseName("photos.zip", CompressFormat.ZIP))
        assertEquals("photos", ArchiveCreator.cleanBaseName("  photos.ZIP  ", CompressFormat.ZIP))
        assertEquals("backup", ArchiveCreator.cleanBaseName("backup.tar.gz", CompressFormat.TAR_GZ))
        assertEquals("压缩包", ArchiveCreator.cleanBaseName("   ", CompressFormat.SEVEN_ZIP))
        assertEquals("a.b", ArchiveCreator.cleanBaseName("a.b.tar.xz", CompressFormat.TAR_XZ))
    }

    @Test
    fun formatCapabilitiesMatchImplementation() {
        assertTrue(CompressFormat.ZIP.supportsPassword)
        assertTrue(CompressFormat.ZIP.supportsSplit)
        assertTrue(CompressFormat.SEVEN_ZIP.supportsSplit)
        assertFalse(CompressFormat.SEVEN_ZIP.supportsPassword)
        for (format in listOf(
            CompressFormat.TAR,
            CompressFormat.TAR_GZ,
            CompressFormat.TAR_XZ,
            CompressFormat.TAR_BZ2,
        )) {
            assertFalse(format.supportsPassword)
            assertFalse(format.supportsSplit)
        }
    }
}
