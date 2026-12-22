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
    @Test fun strictModeDoesNotGuessFromWrongCategory() {
        val item = movie(category = "Netflix")
        assertEquals(listOf(item),PlatformCatalogue.group(listOf(item),strict=true)["unknown"])
        assertEquals(null,PlatformCatalogue.group(listOf(item),strict=true)["netflix"])
        assertEquals(listOf(item),PlatformCatalogue.group(listOf(item),mapOf(PlatformCatalogue.itemKey(item) to emptyList()))["unknown"])
    }
    @Test fun identityPreservesYearAndProviderIds() {
        val item=movie("[Netflix] Sample (2024) [4K]").copy(details=MediaDetails(tmdbId=123,imdbId="tt1234567",originalTitle="Sample"))
        assertEquals(PlatformCatalogue.TmdbIdentity("Sample",2024,"movie",123,"tt1234567","Sample"),PlatformCatalogue.identity(item))
    }
    @Test fun verifiedProviderNamesDoNotTreatChannelsAsSubscription() {
        assertEquals("tmdb:apple tv channel",PlatformCatalogue.providerKey("Apple TV Channel"))
        assertEquals("netflix",PlatformCatalogue.providerKey("Netflix Standard with Ads"))
    }
    @Test fun onlyNonemptyPlatformsAreDisplayed() {
        val item=movie()
        val verified=mapOf(PlatformCatalogue.itemKey(item) to listOf("Netflix","New Stream"))
        val groups=PlatformCatalogue.group(listOf(item),verified,strict=true)
        assertEquals(listOf("netflix","tmdb:new stream"),PlatformCatalogue.availablePlatforms(groups,verified).map { it.key })
        assertEquals(mapOf("netflix" to "/brand.png"),PlatformCatalogue.logoPathsByPlatform(mapOf("Netflix" to "/brand.png","Netflix Standard with Ads" to "/variant.png","Other" to "https://unsafe.example/a.png")))
    }
    @Test fun allKindsExceptVodExcluded() {
        assertEquals(emptyMap<String, List<MediaItem>>(), PlatformCatalogue.group(listOf(movie().copy(kind = MediaKind.LIVE))))
    }
}
