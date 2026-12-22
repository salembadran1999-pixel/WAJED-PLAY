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
    @Test fun verifiedProvidersOverrideCategoryAndSupportNewServices() {
        val item = movie(category = "Shahid")
        val verified = mapOf(PlatformCatalogue.itemKey(item) to listOf("Netflix", "New Stream"))
        val groups = PlatformCatalogue.group(listOf(item), verified)
        assertEquals(listOf(item), groups["netflix"])
        assertEquals(listOf(item), groups["tmdb:new stream"])
        assertEquals(null, groups["shahid"])
        assertEquals("New Stream", PlatformCatalogue.verifiedPlatforms(verified).single().label)
    }
    @Test fun onlyKnownTitleMarkersAreRemoved() {
        assertEquals("Sample (2024)", PlatformCatalogue.cleanTitle("[Netflix] Sample (2024)"))
        assertEquals("[Unknown] Sample", PlatformCatalogue.cleanTitle("[Unknown] Sample"))
    }
    @Test fun allKindsExceptVodExcluded() {
        assertEquals(emptyMap<String, List<MediaItem>>(), PlatformCatalogue.group(listOf(movie().copy(kind = MediaKind.LIVE))))
    }
}
