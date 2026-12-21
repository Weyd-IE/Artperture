package com.artperture.app.io

import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryAppPreferenceTest {

    @Test
    fun chooseStrategy_selectsExpectedStrategyAndFallbacks() {
        assertEquals(
            ResolvedPickerStrategy.SYSTEM_DEFAULT,
            GalleryAppPreference.chooseStrategy(
                selectedPackage = null,
                hasAnyPickHandler = true,
                packageSupportsPick = false,
                packageSupportsGetContent = false,
            ),
        )
        assertEquals(
            ResolvedPickerStrategy.ALWAYS_ASK_PICK,
            GalleryAppPreference.chooseStrategy(
                selectedPackage = GalleryAppPreference.ALWAYS_ASK_SENTINEL,
                hasAnyPickHandler = true,
                packageSupportsPick = false,
                packageSupportsGetContent = false,
            ),
        )
        assertEquals(
            ResolvedPickerStrategy.ALWAYS_ASK_GET_CONTENT,
            GalleryAppPreference.chooseStrategy(
                selectedPackage = GalleryAppPreference.ALWAYS_ASK_SENTINEL,
                hasAnyPickHandler = false,
                packageSupportsPick = false,
                packageSupportsGetContent = false,
            ),
        )
        assertEquals(
            ResolvedPickerStrategy.PACKAGE_PICK,
            GalleryAppPreference.chooseStrategy(
                selectedPackage = "com.example.gallery",
                hasAnyPickHandler = true,
                packageSupportsPick = true,
                packageSupportsGetContent = true,
            ),
        )
        assertEquals(
            ResolvedPickerStrategy.PACKAGE_GET_CONTENT,
            GalleryAppPreference.chooseStrategy(
                selectedPackage = "com.example.files",
                hasAnyPickHandler = true,
                packageSupportsPick = false,
                packageSupportsGetContent = true,
            ),
        )
        assertEquals(
            ResolvedPickerStrategy.SYSTEM_DEFAULT,
            GalleryAppPreference.chooseStrategy(
                selectedPackage = "com.example.uninstalled",
                hasAnyPickHandler = true,
                packageSupportsPick = false,
                packageSupportsGetContent = false,
            ),
        )
    }

    @Test
    fun getDisplayName_formatsKnownAndMissingSelections() {
        val installed = listOf(
            GalleryAppOption("com.google.android.apps.photos", "Photos"),
            GalleryAppOption("org.fossify.gallery", "Fossify Gallery"),
        )
        assertEquals("System Default", GalleryAppPreference.getDisplayName(null, installed))
        assertEquals(
            "Always Ask",
            GalleryAppPreference.getDisplayName(GalleryAppPreference.ALWAYS_ASK_SENTINEL, installed),
        )
        assertEquals(
            "Fossify Gallery",
            GalleryAppPreference.getDisplayName("org.fossify.gallery", installed),
        )
        assertEquals(
            "com.removed.app (Not installed)",
            GalleryAppPreference.getDisplayName("com.removed.app", installed),
        )
    }
}
