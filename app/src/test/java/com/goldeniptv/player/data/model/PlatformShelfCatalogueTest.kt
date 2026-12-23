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

    @Test fun sortsAllWorksByReleaseDateNotRecentBucket(){
        val old=item("old","Old (2020)")
        val middle=item("middle","Middle (2024)")
        val newest=item("new","Newest (2026)")
        val dates=mapOf(PlatformCatalogue.itemKey(old) to "2020-06-01",PlatformCatalogue.itemKey(newest) to "2026-03-01")
        val shelves=PlatformShelfCatalogue.build(listing(listOf(old),listOf(middle,newest)),activityDates=dates,now=1800000000000L)
        assertEquals(listOf("new","middle","old"),shelves.newestFirst.map{it.primary.id})
    }
    @Test fun latestEpisodeDateMovesReturningSeriesAhead(){
        val returning=item("returning","Returning (2018)",MediaKind.SERIES)
        val newer=item("newer","Newer (2025)",MediaKind.SERIES)
        val unknown=item("unknown","Unknown",MediaKind.SERIES)
        val dates=mapOf(PlatformCatalogue.itemKey(returning) to "2026-09-10",PlatformCatalogue.itemKey(newer) to "2025-11-01")
        val shelves=PlatformShelfCatalogue.build(listing(emptyList(),listOf(unknown,newer,returning)),activityDates=dates,now=1800000000000L)
        assertEquals(listOf("returning","newer","unknown"),shelves.newestFirst.map{it.primary.id})
    }

    @Test fun undatedEntriesFollowKnownClassicFilms(){
        val classic=item("classic","Classic (1952)")
        val unknown=item("unknown","Unknown")
        val shelves=PlatformShelfCatalogue.build(listing(listOf(unknown),listOf(classic)))
        assertEquals(listOf("classic","unknown"),shelves.newestFirst.map{it.primary.id})
    }
}
