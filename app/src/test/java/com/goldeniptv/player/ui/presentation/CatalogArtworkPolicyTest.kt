package com.goldeniptv.player.ui.presentation

import org.junit.Assert.*
import org.junit.Test

class CatalogArtworkPolicyTest {
    @Test fun arabicNamesWithDiacritics() {
        assertEquals("eg", CatalogArtworkPolicy.countryCode("قنوات مِصْر HD"))
        assertEquals("ae", CatalogArtworkPolicy.countryCode("الإمارات"))
        assertEquals("sa", CatalogArtworkPolicy.countryCode("السعودية"))
        assertEquals("dz", CatalogArtworkPolicy.countryCode("الجزائر"))
    }
    @Test fun englishAndTaggedCodes() {
        assertEquals("gb", CatalogArtworkPolicy.countryCode("UK | Sport"))
        assertEquals("eg", CatalogArtworkPolicy.countryCode("[EG] Local"))
        assertEquals("kw", CatalogArtworkPolicy.countryCode("KUWAIT"))
        assertEquals("tr", CatalogArtworkPolicy.countryCode("Türkiye"))
    }
    @Test fun arabicPrefixIsNotArgentina() {
        assertNull(CatalogArtworkPolicy.countryCode("AR: QURAN"))
        assertEquals("eg", CatalogArtworkPolicy.countryCode("AR: Egypt"))
        assertEquals("ar", CatalogArtworkPolicy.countryCode("ARGENTINA"))
    }
    @Test fun mixedCountriesDoNotMislabel() {
        assertNull(CatalogArtworkPolicy.countryCode("Egypt / Saudi Arabia"))
        assertNull(CatalogArtworkPolicy.countryCode("[NEWS] News"))
        assertNull(CatalogArtworkPolicy.countryCode("Movies on demand"))
    }
    @Test fun shortCodeMustBeExplicit() {
        assertEquals("fr", CatalogArtworkPolicy.countryCode("FR: Channels"))
        assertNull(CatalogArtworkPolicy.countryCode("Made in HD"))
        assertNull(CatalogArtworkPolicy.countryCode("Sports TV"))
    }
    @Test fun categoryFallbacks() {
        assertEquals(CatalogArtworkPolicy.CategoryKind.FAVORITE, CatalogArtworkPolicy.categoryKind("المفضلة"))
        assertEquals(CatalogArtworkPolicy.CategoryKind.QURAN, CatalogArtworkPolicy.categoryKind("[QUR] القرآن الكريم"))
        assertEquals(CatalogArtworkPolicy.CategoryKind.SPORT, CatalogArtworkPolicy.categoryKind("Sports"))
        assertEquals(CatalogArtworkPolicy.CategoryKind.NEWS, CatalogArtworkPolicy.categoryKind("أخبار"))
    }
    @Test fun placeholderFromTitle() {
        assertEquals("SE", CatalogArtworkPolicy.logoLetters("SPORT EXTRA HD"))
        assertEquals("MB", CatalogArtworkPolicy.logoLetters("MBC HD"))
        assertEquals("قت", CatalogArtworkPolicy.logoLetters("قناة تراث"))
        assertEquals("TV", CatalogArtworkPolicy.logoLetters("HD"))
    }
    @Test fun fallbackColorStable() {
        val color = CatalogArtworkPolicy.logoColorIndex("MBC 1 HD", 6)
        assertTrue(color in 0..5)
        assertEquals(color, CatalogArtworkPolicy.logoColorIndex("MBC 1 HD", 6))
    }
    @Test fun artworkUrlOrderAndDeduplication() {
        assertEquals(listOf("https://cdn.example/a.png", "http://cdn.example/b.jpg"),
            CatalogArtworkPolicy.logoCandidates("https://cdn.example/a.png", "http://cdn.example/b.jpg"))
        assertEquals(listOf("https://cdn.example/a.png"),
            CatalogArtworkPolicy.logoCandidates(" https://cdn.example/a.png ", "https://cdn.example/a.png"))
        assertTrue(CatalogArtworkPolicy.logoCandidates("null", "").isEmpty())
    }
}
