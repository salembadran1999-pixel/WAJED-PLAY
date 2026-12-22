package com.goldeniptv.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PlatformCatalogueTest {
    private fun movie(title: String = "Sample", category: String = "أفلام", hints: List<String> = emptyList()) =
        MediaItem("1", title, MediaKind.MOVIE, category = category, platformHints = hints)
    @Test fun explicitMetadataOverridesMisfiledCategory() {
        assertEquals(setOf("netflix"), PlatformCatalogue.keys(movie(category = "Shahid", hints = listOf("Netflix"))))
    }
    @Test fun titleMarkersAndSecondaryCategory() {
        assertEquals(setOf("prime"), PlatformCatalogue.keys(movie(title = "[Prime Video] Sample")))
        assertEquals(setOf("shahid"), PlatformCatalogue.keys(movie().copy(secondaryCategories = listOf("شاهد VIP"))))
    }
    @Test fun missingMetadataIsNotGuessed() {
        val unknown = movie("Love in Paris")
        assertEquals(emptySet<String>(), PlatformCatalogue.keys(unknown))
        assertEquals(listOf(unknown), PlatformCatalogue.group(listOf(unknown))["unknown"])
    }
    @Test fun allKindsExceptVodExcluded() {
        assertEquals(emptyMap<String, List<MediaItem>>(), PlatformCatalogue.group(listOf(movie().copy(kind = MediaKind.LIVE))))
    }
}
