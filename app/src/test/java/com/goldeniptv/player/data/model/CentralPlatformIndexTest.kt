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
}
