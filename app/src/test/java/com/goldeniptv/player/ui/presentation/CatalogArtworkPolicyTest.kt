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
    @Test fun recognizesPackageBrands() {
        val examples = mapOf(
            "[AR] MBC HD" to CatalogArtworkPolicy.PackageBrand.MBC,
            "OSN+" to CatalogArtworkPolicy.PackageBrand.OSN,
            "نت فليكس" to CatalogArtworkPolicy.PackageBrand.NETFLIX,
            "MBC SHAHID VIP" to CatalogArtworkPolicy.PackageBrand.SHAHID,
            "[QA] beIN SPORTS 4K" to CatalogArtworkPolicy.PackageBrand.BEIN_SPORTS,
            "beIN intartimt" to CatalogArtworkPolicy.PackageBrand.BEIN_ENTERTAINMENT,
            "روتانا سينما" to CatalogArtworkPolicy.PackageBrand.ROTANA,
            "ART Hekayat" to CatalogArtworkPolicy.PackageBrand.ART,
            "SSC Sports" to CatalogArtworkPolicy.PackageBrand.SSC,
            "أبو ظبي الرياضية" to CatalogArtworkPolicy.PackageBrand.ABU_DHABI_SPORTS,
            "Dubai Sports" to CatalogArtworkPolicy.PackageBrand.DUBAI_SPORTS,
            "Prime Video" to CatalogArtworkPolicy.PackageBrand.PRIME_VIDEO
        )
        examples.forEach { (label, brand) -> assertEquals(label, brand, CatalogArtworkPolicy.packageBrand(label)) }
    }
    @Test fun avoidsFalseOrMixedBrands() {
        listOf("CARTOON", "ART AND CULTURE", "Egypt", "MBC / OSN", "Netflix / Shahid").forEach {
            assertNull(it, CatalogArtworkPolicy.packageBrand(it))
        }
    }
    @Test fun recognizesExpandedPackagesAndChannelFallbacks() {
        val b = mapOf(
            "[SPORT] THAMANYAH" to CatalogArtworkPolicy.PackageBrand.THMANYAH,
            "[SPORT] SOLO SPORT" to CatalogArtworkPolicy.PackageBrand.SOLO_SPORT,
            "TOD by beIN SPORTS" to CatalogArtworkPolicy.PackageBrand.TOD,
            "AR: SPOTIFY Iraq Top4K" to CatalogArtworkPolicy.PackageBrand.SPOTIFY,
            "AR: ANGHAMI FAIRUZ 4K" to CatalogArtworkPolicy.PackageBrand.ANGHAMI,
            "AL SHAARAWY" to CatalogArtworkPolicy.PackageBrand.SHAARAWY,
            "[NEWS] AL JAZEERA NEWS" to CatalogArtworkPolicy.PackageBrand.ALJAZEERA,
            "Al Arabiya Al Hadath" to CatalogArtworkPolicy.PackageBrand.ALHADATH,
            "شاشة" to null,
            "الرياضة العربية" to CatalogArtworkPolicy.PackageBrand.ARABC
        )
        b.forEach { (label, brand) -> assertEquals(label, brand, CatalogArtworkPolicy.packageBrand(label)) }
        assertEquals(CatalogArtworkPolicy.PackageBrand.MBC,
            CatalogArtworkPolicy.channelBrand("MBC 2", "Egypt"))
        assertEquals(CatalogArtworkPolicy.PackageBrand.BEIN_SPORTS,
            CatalogArtworkPolicy.channelBrand("Channel 1 FHD", "[SPORT] BEIN MAX"))
        assertEquals(CatalogArtworkPolicy.PackageBrand.CNN,
            CatalogArtworkPolicy.channelBrand("CNN", "Al Jazeera News"))
        assertNull(CatalogArtworkPolicy.channelBrand("Unknown", "Egypt"))
        assertNull(CatalogArtworkPolicy.packageBrand("TODAY TV"))
        assertEquals(CatalogArtworkPolicy.CategoryKind.DOCUMENTARY,
            CatalogArtworkPolicy.categoryKind("[DOC] DOCUMENTARY"))
        assertEquals(CatalogArtworkPolicy.CategoryKind.EDUCATION,
            CatalogArtworkPolicy.categoryKind("[EDU] LEARN CHANNEL"))
        assertEquals(CatalogArtworkPolicy.CategoryKind.QURAN,
            CatalogArtworkPolicy.categoryKind("HOLY QURAN"))
        assertEquals(CatalogArtworkPolicy.CategoryKind.KIDS,
            CatalogArtworkPolicy.categoryKind("[VOD] BOX OFFICE KIDS"))
    }
    @Test fun hungaryColombiaAndAmosArtwork() {
        for (label in listOf("Hungary", "Hungarian TV", "[HU] HD", "HU: channels", "المجر", "هنغاريا")) {
            assertEquals(label, "hu", CatalogArtworkPolicy.countryCode(label))
        }
        for (label in listOf("Colombia", "Colombian TV", "[CO] HD", "CO: channels", "كولومبيا", "كلومبيا")) {
            assertEquals(label, "co", CatalogArtworkPolicy.countryCode(label))
        }
        for (label in listOf("AMOS", "AMOS 4°W", "أموس", "[SAT] AMOS 4W")) {
            assertEquals(label, CatalogArtworkPolicy.PackageBrand.AMOS, CatalogArtworkPolicy.packageBrand(label))
        }
        assertEquals(CatalogArtworkPolicy.PackageBrand.AMOS,
            CatalogArtworkPolicy.channelBrand("Channel 1", "AMOS 4W"))
        assertNull(CatalogArtworkPolicy.countryCode("Hungary / Colombia"))
        assertNull(CatalogArtworkPolicy.packageBrand("FAMOUS TV"))
    }
    @Test fun individualChannelBadgeLabels() {
        val mbc = CatalogArtworkPolicy.PackageBrand.MBC
        assertEquals(mbc, CatalogArtworkPolicy.channelBrand("AR: MBC1 FHD", "All"))
        assertEquals(CatalogArtworkPolicy.PackageBrand.BEIN_SPORTS,
            CatalogArtworkPolicy.channelBrand("beINSPORTS3 HD", "All"))
        assertEquals("1", CatalogArtworkPolicy.channelBadgeLabel("AR: MBC1 FHD", mbc))
        assertEquals("2", CatalogArtworkPolicy.channelBadgeLabel("MBC 2 HD", mbc))
        assertEquals("MASR 2", CatalogArtworkPolicy.channelBadgeLabel("MBC MASR 2 4K", mbc))
        assertEquals("مصر", CatalogArtworkPolicy.channelBadgeLabel("MBC مصر HD", mbc))
        assertEquals("ACTION", CatalogArtworkPolicy.channelBadgeLabel("MBC Action", mbc))
        assertNull(CatalogArtworkPolicy.channelBadgeLabel("MBC HD", mbc))
        assertEquals("MAX 1", CatalogArtworkPolicy.channelBadgeLabel("beIN SPORTS MAX 1 HD",
            CatalogArtworkPolicy.PackageBrand.BEIN_SPORTS))
        assertEquals("CINEMA 2", CatalogArtworkPolicy.channelBadgeLabel("ROTANA CINEMA 2",
            CatalogArtworkPolicy.PackageBrand.ROTANA))
        assertEquals("CHANNEL 7", CatalogArtworkPolicy.channelBadgeLabel("Channel 7 HD", mbc))
        assertEquals("FAIRUZ", CatalogArtworkPolicy.channelBadgeLabel("AR: ANGHAMI FAIRUZ 4K",
            CatalogArtworkPolicy.PackageBrand.ANGHAMI))
        assertEquals("CINEMA", CatalogArtworkPolicy.channelBadgeLabel("Cinema HD", null))
    }
    @Test fun threeAdditionalPackageArtworkAliases() {
        val fajer = CatalogArtworkPolicy.PackageBrand.ALFAJER
        val alwan = CatalogArtworkPolicy.PackageBrand.ALWAN
        val kass = CatalogArtworkPolicy.PackageBrand.ALKASS
        for (label in listOf("[SHOW] ALFAJER - الفجر", "Fajer TV", "تلفزيون الفجر")) {
            assertEquals(label, fajer, CatalogArtworkPolicy.packageBrand(label))
        }
        for (label in listOf("[SPORT] ALWAN SPORTS - ألوان رياضة", "ألوان", "ALWAN SPORT")) {
            assertEquals(label, alwan, CatalogArtworkPolicy.packageBrand(label))
        }
        for (label in listOf("[SPORT] ALKASS - الكأس", "AL KAS", "قنوات الكأس")) {
            assertEquals(label, kass, CatalogArtworkPolicy.packageBrand(label))
        }
        assertEquals(fajer, CatalogArtworkPolicy.channelBrand("ALFAJER1 FHD", "All"))
        assertEquals(alwan, CatalogArtworkPolicy.channelBrand("ALWAN2 HD", "All"))
        assertEquals(kass, CatalogArtworkPolicy.channelBrand("ALKAS3 HD", "All"))
        assertEquals("2", CatalogArtworkPolicy.channelBadgeLabel("ALWAN2 HD", alwan))
        assertEquals("3", CatalogArtworkPolicy.channelBadgeLabel("ALKAS3 HD", kass))
    }
    @Test fun shashaSportsArtwork() {
        val shasha = CatalogArtworkPolicy.PackageBrand.SHASH
        for (label in listOf("[SPORT] SHASH | الدوري الإيطالي", "SHASHA SPORTS", "SHAASHA",
            "شاشا", "شاشا سبورت")) {
            assertEquals(label, shasha, CatalogArtworkPolicy.packageBrand(label))
        }
        assertEquals(shasha, CatalogArtworkPolicy.channelBrand("SHASHA2 FHD", "All"))
        assertEquals("2", CatalogArtworkPolicy.channelBadgeLabel("SHASHA2 FHD", shasha))
        assertEquals("1", CatalogArtworkPolicy.channelBadgeLabel("SHASHA SPORTS 1 HD", shasha))
        assertNull(CatalogArtworkPolicy.packageBrand("شاشة"))
    }
    @Test fun providerArtworkIsRestrictedToMatchingNamedPackages() {
        val box = CatalogArtworkPolicy.providerArtworkKey("[VOD] BOX OFFICE ARABIC")
        assertEquals("BOX_OFFICE", box)
        assertEquals("BOX_OFFICE", CatalogArtworkPolicy.providerArtworkKey("بوكس أوفيس أجنبي"))
        assertEquals("https://cdn.example/box.png",
            CatalogArtworkPolicy.representativeLogo("BOX_OFFICE", "Box Office 1 [AR]", "https://cdn.example/box.png", ""))
        assertNull(CatalogArtworkPolicy.representativeLogo("BOX_OFFICE", "Roya Drama 4K", "https://cdn.example/roya.png", ""))
        assertNull(CatalogArtworkPolicy.providerArtworkKey("[DOC] DOCUMENTARY"))
        assertNull(CatalogArtworkPolicy.providerArtworkKey("[EDU] LEARN CHANNEL"))
        assertNull(CatalogArtworkPolicy.providerArtworkKey("Christian TV"))
        assertNull(CatalogArtworkPolicy.providerArtworkKey("Islamic Channels"))
        assertEquals("ONC", CatalogArtworkPolicy.providerArtworkKey("ON Cinema"))
        assertEquals("POWER_CINEMA", CatalogArtworkPolicy.providerArtworkKey("POWER CINEMA 1"))
    }
}
