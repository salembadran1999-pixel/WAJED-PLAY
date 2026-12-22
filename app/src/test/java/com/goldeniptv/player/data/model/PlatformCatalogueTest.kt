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
    @Test fun categoryFirstPreservesPrimaryAndAddsVerifiedWithoutDuplicates() {
        val primary=movie(category="AR | NETFLIX | أفلام")
        val secondary=movie().copy(id="2",secondaryCategories=listOf("NETFLIX SERIES","NETFLIX"))
        val tmdb=movie().copy(id="3")
        val unverified=movie(category="شاهد مؤخراً").copy(id="4")
        val index=PlatformCatalogue.categoryIndex(listOf(secondary,tmdb,primary,unverified))
        val groups=PlatformCatalogue.categoryFirst(index,mapOf(PlatformCatalogue.itemKey(primary) to listOf("Netflix","Shahid"),PlatformCatalogue.itemKey(tmdb) to listOf("Netflix")))
        assertEquals(listOf(primary,secondary,tmdb),groups["netflix"])
        assertEquals(listOf(primary),groups["shahid"])
        assertEquals(emptySet<String>(),PlatformCatalogue.categoryKeys("شاهد مؤخراً"))
        assertEquals(emptySet<String>(),PlatformCatalogue.categoryKeys("Netflix vs Disney+"))
        assertEquals(setOf("shahid"),PlatformCatalogue.categoryKeys("مسلسلات شاهد VIP"))
        assertEquals(listOf("shahid","netflix"),PlatformCatalogue.availablePlatforms(groups,emptyMap()).map { it.key })
    }
    @Test fun allKindsExceptVodExcluded() {
        assertEquals(emptyMap<String, List<MediaItem>>(), PlatformCatalogue.group(listOf(movie().copy(kind = MediaKind.LIVE))))
    }
    @Test fun featuredPlatformsOnlyShowSixNonemptyBrands() {
        val item=movie()
        val groups=mapOf("netflix" to listOf(item),"yango" to listOf(item),"osn" to listOf(item),"shahid" to emptyList())
        assertEquals(listOf("netflix","yango"),PlatformCatalogue.featuredPlatforms(groups).map { it.key })
    }
    @Test fun recentListingKeepsOnlyLocalItemsAndNoDuplicates() {
        val now=java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.ROOT).apply {
            timeZone=java.util.TimeZone.getTimeZone("UTC")
        }.parse("2026-12-22")!!.time
        val old=movie().copy(id="old")
        val fresh=movie().copy(id="fresh")
        val updated=movie().copy(id="updated",catalogueTimestampMs=now-86_400_000L)
        val future=movie().copy(id="future")
        val list=PlatformCatalogue.recentListing(listOf(old,fresh,updated,fresh,future),
            mapOf(PlatformCatalogue.itemKey(fresh) to "2026-12-01",PlatformCatalogue.itemKey(future) to "2027-01-01","not-local" to "2026-12-21"),now)
        assertEquals(listOf(updated,fresh),list.recent)
        assertEquals(listOf(old,future),list.remaining)
    }
    @Test fun manualPlatformOverridesWrongCategoryAndCanHideAnItem() {
        val item=movie(category="NETFLIX")
        val key=PlatformCatalogue.itemKey(item)
        val index=PlatformCatalogue.categoryIndex(listOf(item))
        val moved=PlatformCatalogue.categoryFirst(index,mapOf(key to listOf("Shahid")),setOf(key))
        assertEquals(emptyList<MediaItem>(),moved["netflix"])
        assertEquals(listOf(item),moved["shahid"])
        val hidden=PlatformCatalogue.categoryFirst(index,mapOf(key to emptyList()),setOf(key))
        assertEquals(emptyList<MediaItem>(),hidden["netflix"])
    }
    @Test fun featuredGroupingSkipsUnrelatedProvidersAndHonorsManualOverride() {
        val primary=movie(category="NETFLIX")
        val unrelated=movie().copy(id="2")
        val key=PlatformCatalogue.itemKey(primary)
        val index=PlatformCatalogue.categoryIndex(listOf(primary,unrelated))
        val groups=PlatformCatalogue.featuredGroups(index,mapOf(key to listOf("Shahid","Other Service"),PlatformCatalogue.itemKey(unrelated) to listOf("OSN+")),setOf(key))
        assertEquals(setOf("shahid"),groups.keys)
        assertEquals(listOf(primary),groups["shahid"])
    }
    @Test fun panelCacheFingerprintMatchesExistingServerKey() {
        assertEquals("948aef3391cc3f93af4e8c681f78059c7071101b370f564085457b394073bc9c", PlatformCatalogue.sharedCacheKey(PlatformCatalogue.TmdbIdentity("Sample",2026,"movie",123,"tt1234567","Sample"),"ALL",true))
        assertEquals("d44928fa8d1e180926a2a38490c731a2e4fecb40763a22aad0515b45b26f1bd3", PlatformCatalogue.sharedCacheKey(PlatformCatalogue.TmdbIdentity("أَحمد",2025,"tv",0,"",""),"ALL",true))
    }
}

