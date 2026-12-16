package com.artperture.app.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafStorageManagerTest {

    @Test
    fun sanitizeBaseNameStripsIllegalFatCharsAndExtension() {
        assertEquals("IMG_2026_sunset", SafStorageManager.sanitizeBaseName("IMG_2026_sunset.jpg"))
        assertEquals("_MG_1234", SafStorageManager.sanitizeBaseName("_MG_1234.JPG"))
        assertEquals("bad_name_1_2", SafStorageManager.sanitizeBaseName("bad:name*1?2.heic"))
        assertEquals("photo", SafStorageManager.sanitizeBaseName("...///..."))
        assertEquals("photo", SafStorageManager.sanitizeBaseName("   .jpg"))
    }

    @Test
    fun buildOutputFileNameMatchesTimestampedJpegPattern() {
        val name = SafStorageManager.buildOutputFileName(
            originalDisplayName = "PXL_20261216_120000.PORTRAIT.jpg",
            epochMillis = 1_765_886_400_000L,
        )
        assertTrue(name.startsWith("PXL_20261216_120000.PORTRAIT_artperture_"))
        assertTrue(name.endsWith(".jpg"))
        assertTrue(
            "Unexpected filename format: $name",
            Regex(".*_artperture_\\d{8}_\\d{6}\\.jpg$").matches(name),
        )
    }

    @Test
    fun treeUriValidationRejectsMissingOrRevokedPermissions() {
        val granted = setOf(
            "content://com.android.externalstorage.documents/tree/ABCD-1234%3APictures%2FArtperture"
        )
        assertTrue(
            SafStorageManager.isTreeUriValid(
                "content://com.android.externalstorage.documents/tree/ABCD-1234%3APictures%2FArtperture",
                granted,
            )
        )
        assertFalse(SafStorageManager.isTreeUriValid(null, granted))
        assertFalse(SafStorageManager.isTreeUriValid("", granted))
        assertFalse(
            SafStorageManager.isTreeUriValid(
                "content://com.android.externalstorage.documents/tree/REVOKED",
                granted,
            )
        )
    }
}
