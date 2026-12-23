package com.goldeniptv.player.data.model

import org.junit.Assert.*
import org.junit.Test

class CentralPlatformIndexTest {
    private fun item(title:String,year:String="",id:String="7",source:String="https://other.example|client",tmdb:Int?=null)=
        MediaItem(id,title,MediaKind.MOVIE,sourceKey=source,details=MediaDetails(year=year,tmdbId=tmdb))
    private fun row(title:String,year:Int,id:String="a",tmdb:Int=0,providers:List<String> = listOf("Netflix"),manual:Boolean=false)=
        CentralPlatformRow(id,"movie",title,year,tmdb,"","",providers,0,manual)
    @Test fun exactCrossServerTitleAndYear(){
        val movie=item("The Film (2025)")
        assertEquals(listOf("Netflix"),CentralPlatformIndex.match(listOf(movie),listOf(row("The Film",2025))).providers[PlatformCatalogue.itemKey(movie)])
        assertTrue(CentralPlatformIndex.match(listOf(movie),listOf(row("The Film 2",2025))).providers.isEmpty())
        assertTrue(CentralPlatformIndex.match(listOf(movie),listOf(row("The Film",2024))).providers.isEmpty())
    }
    @Test fun noGuessWithoutYearButSameServerIdAllowed(){
        val movie=item("A Film",source="https://source.example|different_user")
        val id=CentralPlatformIndex.sameSourceId(movie,"movie")!!
        assertTrue(CentralPlatformIndex.match(listOf(movie),listOf(row("A Film",0))).providers.isEmpty())
        assertEquals(listOf("Netflix"),CentralPlatformIndex.match(listOf(movie),listOf(row("A Film",0,id))).providers[PlatformCatalogue.itemKey(movie)])
        assertTrue(CentralPlatformIndex.match(listOf(movie),listOf(row("Other Film",0,id))).providers.isEmpty())
    }
    @Test fun authoritativeIdSupportsLocalizedTitle(){
        val movie=item("اسم عربي",tmdb=99)
        assertEquals(listOf("Netflix"),CentralPlatformIndex.match(listOf(movie),listOf(row("English title",2025,tmdb=99))).providers[PlatformCatalogue.itemKey(movie)])
    }
    @Test fun conflictAndManualRemoval(){
        val movie=item("A Film",year="2025")
        val rows=listOf(row("A Film",2025,id="a",tmdb=1),row("A Film",2025,id="b",tmdb=2))
        assertTrue(CentralPlatformIndex.match(listOf(movie),rows).providers.isEmpty())
        val manual=CentralPlatformIndex.match(listOf(movie),listOf(row("A Film",2025,providers=emptyList(),manual=true)))
        assertTrue(PlatformCatalogue.itemKey(movie) in manual.manual)
    }
    @Test fun localizedLabelDoesNotReplaceIdentity(){
        val movie=item("Rashash (2021)")
        val r=row("Rashash",2021).copy(displayTitle="رشاش")
        val match=CentralPlatformIndex.match(listOf(movie),listOf(r))
        assertEquals("رشاش",match.displayTitles[PlatformCatalogue.itemKey(movie)])
        assertEquals("Rashash (2021)",movie.title)
        assertTrue(CentralPlatformIndex.match(listOf(movie),listOf(r.copy(year=2020))).displayTitles.isEmpty())
    }

    @Test fun reviewedSeriesWithoutYearOnDifferentXtreamHost(){
        val series=item("كان يا مكان").copy(kind=MediaKind.SERIES)
        val r=row("كان يا مكان",0,providers=listOf("Shahid"),manual=true).copy(kind="tv")
        val key=PlatformCatalogue.itemKey(series)
        val result=CentralPlatformIndex.match(listOf(series),listOf(r))
        assertEquals(listOf("Shahid"),result.providers[key])
        assertTrue(key in result.manual)
        assertTrue(CentralPlatformIndex.match(listOf(series),listOf(r.copy(manual=false))).providers.isEmpty())
        assertTrue(CentralPlatformIndex.match(listOf(series),listOf(r.copy(title="كان يا مكان 2"))).providers.isEmpty())
        assertTrue(CentralPlatformIndex.match(listOf(series),listOf(r.copy(kind="movie"))).providers.isEmpty())
    }
    @Test fun noYearManualFallbackDoesNotGuessRemakesOrMultipleLocalWorks(){
        val movie=item("أسد")
        val r=row("أسد",0,providers=listOf("Yango Play"),manual=true)
        val other=movie.copy(id="other")
        val conflicted=listOf(r,row("أسد",2000,id="b",tmdb=1),row("أسد",2026,id="c",tmdb=2))
        assertTrue(CentralPlatformIndex.match(listOf(movie,other),listOf(r)).providers.isEmpty())
        assertTrue(CentralPlatformIndex.match(listOf(movie),conflicted).providers.isEmpty())
        assertTrue(CentralPlatformIndex.match(listOf(movie),listOf(r,r.copy(id="b",providers=listOf("Shahid")))).providers.isEmpty())
    }
    @Test fun exactManualDecisionOverridesSameSourceAutomaticVersion(){
        val movie=item("A Film (2025)",source="https://source.example|client")
        val same=CentralPlatformIndex.sameSourceId(movie,"movie")!!
        val auto=row("A Film",2025,id=same,providers=listOf("Netflix"))
        val manual=row("A Film",2025,id="manual",providers=listOf("Yango Play"),manual=true)
        val result=CentralPlatformIndex.match(listOf(movie),listOf(auto,manual))
        assertEquals(listOf("Yango Play"),result.providers[PlatformCatalogue.itemKey(movie)])
        assertTrue(PlatformCatalogue.itemKey(movie) in result.manual)
    }
    @Test fun noYearManualWithKnownConflictingYearDoesNotMatch(){
        val movie=item("أسد",year="2026")
        val manual=row("أسد",2025,manual=true)
        assertTrue(CentralPlatformIndex.match(listOf(movie),listOf(manual)).providers.isEmpty())
    }
}
