package com.goldeniptv.player.data.model

import org.junit.Assert.*
import org.junit.Test

class PlatformShelfCatalogueTest {
    private fun item(id:String,title:String,kind:MediaKind=MediaKind.MOVIE,year:String="",tmdb:Int?=null,source:String="server")=
        MediaItem(id,title,kind,sourceKey=source,details=MediaDetails(year=year,tmdbId=tmdb))
    private fun listing(recent:List<MediaItem>,older:List<MediaItem> = emptyList())=
        PlatformCatalogue.RecentListing(recent,older,recent.associate{PlatformCatalogue.itemKey(it) to "جديد"})
    @Test fun qualityVariantsShareCardButPreservePlaybackVersions(){
        val a=item("1","Example (2025) [4K]")
        val b=item("2","Example (2025) FHD")
        val result=PlatformShelfCatalogue.build(listing(listOf(a),listOf(b)))
        assertEquals(1,result.recent.size)
        assertTrue(result.remaining.isEmpty())
        assertEquals(listOf("1","2"),result.recent.single().versions.map{it.id})
        assertEquals("Example (2025)",result.recent.single().title)
        assertEquals("4K",PlatformShelfCatalogue.qualityLabel(a))
    }
    @Test fun moviesSeriesPartsAndRemakesAreSeparate(){
        val works=listOf(item("1","Example (2025)"),item("2","Example (2025)",MediaKind.SERIES),
            item("3","Example (2024)"),item("4","Example - Part 2 (2025)"))
        assertEquals(4,PlatformShelfCatalogue.build(listing(works)).recent.size)
    }
    @Test fun conflictingIdsAreNotCollapsed(){
        val a=item("1","Example (2025)",tmdb=101)
        val b=item("2","Example (2025) [HD]",tmdb=102)
        assertEquals(2,PlatformShelfCatalogue.build(listing(listOf(a,b))).recent.size)
    }
    @Test fun sameTitleWithoutYearAcrossSourcesIsNotGuessed(){
        assertEquals(2,PlatformShelfCatalogue.build(listing(listOf(item("1","Example",source="x"),item("2","Example [4K]",source="y")))).recent.size)
    }
    @Test fun exactIdenticalEntryOnlyOnce(){
        val a=item("1","Example")
        assertEquals(1,PlatformShelfCatalogue.build(listing(listOf(a,a),listOf(a))).recent.single().versions.size)
    }
    @Test fun arabicDisplayTitlePreservesOriginalPlaybackItem(){
        val a=item("1","Rashash (2021)",MediaKind.SERIES)
        val result=PlatformShelfCatalogue.build(listing(listOf(a)),mapOf(PlatformCatalogue.itemKey(a) to "رشاش"))
        assertEquals("رشاش (2021)",result.recent.single().title)
        assertEquals(a,result.recent.single().primary)
    }
}
