package com.goldeniptv.player.ui.presentation

import java.text.Normalizer
import java.util.Locale

/** Presentation only: never changes provider item/category identity, order or names. */
internal object CatalogArtworkPolicy {
    private val marks = Regex("\\p{M}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    private val bracketCode = Regex("^\\s*[\\[({]([A-Za-z]{2,3})[\\])}]")
    private val prefixCode = Regex("^\\s*([A-Za-z]{2,3})\\s*[:|]")
    private fun normalize(value: String): String =
        separators.replace(marks.replace(Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD), "")
            .replace('ى', 'ي').replace('ة', 'ه').replace("ـ", ""), " ").trim()

    private val aliases = linkedMapOf(
        "eg" to "egypt|egyptian|مصر|مصري|المصريه",
        "sa" to "ksa|saudi arabia|saudi|السعوديه|سعودي",
        "ae" to "uae|united arab emirates|emirates|الامارات|امارات",
        "kw" to "kuwait|الكويت|كويتي",
        "qa" to "qatar|قطر|قطري",
        "bh" to "bahrain|البحرين|بحريني",
        "om" to "oman|سلطنه عمان|عماني|عمان",
        "ye" to "yemen|اليمن|يمني",
        "jo" to "jordan|الاردن|اردني",
        "ps" to "palestine|فلسطين|فلسطيني",
        "lb" to "lebanon|لبنان|لبناني",
        "sy" to "syria|سوريا|سوريه|سوري",
        "iq" to "iraq|العراق|عراقي",
        "ma" to "morocco|المغرب|مغربي|maroc",
        "dz" to "algeria|الجزائر|جزائري|algerie",
        "tn" to "tunisia|تونس|تونسي|tunisie",
        "ly" to "libya|ليبيا|ليبي",
        "sd" to "sudan|السودان|سوداني",
        "mr" to "mauritania|موريتانيا",
        "so" to "somalia|الصومال",
        "tr" to "turkey|turkiye|تركيا|تركي",
        "gb" to "uk|united kingdom|britain|england|بريطانيا|انجلترا|المملكه المتحده",
        "fr" to "france|french|فرنسا|فرنسي",
        "de" to "germany|deutschland|المانيا|الماني",
        "it" to "italy|italia|ايطاليا|ايطالي",
        "es" to "spain|espana|اسبانيا|اسباني",
        "pt" to "portugal|البرتغال|برتغالي",
        "nl" to "netherlands|holland|هولندا",
        "be" to "belgium|belgie|بلجيكا",
        "ch" to "switzerland|سويسرا",
        "at" to "austria|النمسا",
        "se" to "sweden|السويد",
        "no" to "norway|النرويج",
        "dk" to "denmark|الدنمارك",
        "fi" to "finland|فنلندا",
        "gr" to "greece|اليونان",
        "pl" to "poland|بولندا",
        "ro" to "romania|رومانيا",
        "ua" to "ukraine|اوكرانيا",
        "ru" to "russia|روسيا|روسي",
        "us" to "usa|united states|امريكا|الولايات المتحده",
        "ca" to "canada|كندا",
        "mx" to "mexico|المكسيك",
        "br" to "brazil|brasil|البرازيل",
        "ar" to "argentina|الارجنتين",
        "in" to "india|الهند|هندي",
        "pk" to "pakistan|باكستان",
        "bd" to "bangladesh|بنغلاديش",
        "af" to "afghanistan|افغانستان",
        "ir" to "iran|ايران",
        "cn" to "china|الصين",
        "jp" to "japan|اليابان",
        "kr" to "south korea|كوريا الجنوبيه",
        "id" to "indonesia|اندونيسيا",
        "my" to "malaysia|ماليزيا",
        "ph" to "philippines|الفلبين",
        "au" to "australia|استراليا",
        "nz" to "new zealand|نيوزيلندا",
        "za" to "south africa|جنوب افريقيا"
    ).mapValues { (_, names) -> names.split('|').map(::normalize) }

    /** Short ISO codes are accepted only in explicit tags or on their own.
     * AR is commonly 'Arabic' in IPTV; don't interpret AR alone as Argentina.
     * Mixed countries get a generic category icon rather than a misleading flag.
     */
    fun countryCode(label: String): String? {
        val normalized = normalize(label)
        if (normalized.isEmpty()) return null
        val padded = " $normalized "
        val matched = aliases.filterValues { names -> names.any { " $it " in padded } }.keys.toMutableSet()
        val tag = (bracketCode.find(label) ?: prefixCode.find(label))?.groupValues?.get(1)?.lowercase(Locale.ROOT)
            ?: normalized.takeIf { it.length == 2 }
        val mapped = when (tag) { "uk" -> "gb"; "ar" -> null; else -> tag }
        if (mapped != null && mapped in aliases) matched.add(mapped)
        return matched.singleOrNull()
    }

    private val quality = setOf("hd", "fhd", "uhd", "sd", "4k", "8k", "hevc", "h265", "tv", "live", "ar")
    fun logoLetters(title: String): String {
        val words = normalize(title).split(' ').filter { it.isNotBlank() && it !in quality }
        if (words.isEmpty()) return "TV"
        return (if (words.size == 1) words[0].take(2) else words[0].take(1) + words[1].take(1)).uppercase(Locale.ROOT)
    }

    fun logoColorIndex(title: String, paletteSize: Int): Int {
        require(paletteSize > 0)
        return Math.floorMod(normalize(title).hashCode(), paletteSize)
    }

    fun logoCandidates(logo: String, poster: String): List<String> =
        listOf(logo, poster).map(String::trim).filter {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }.distinct()

    enum class PackageBrand {
        MBC, OSN, NETFLIX, SHAHID, BEIN_SPORTS, BEIN_ENTERTAINMENT, ROTANA, ART,
        SSC, ABU_DHABI_SPORTS, DUBAI_SPORTS, PRIME_VIDEO
    }

    // Match whole normalized names, never substrings like ART in CARTOON.
    // Recognized brands outrank country flags (e.g. [QA] beIN Sports).
    private val brandAliases = linkedMapOf(
        PackageBrand.MBC to "mbc|mbc1|mbc2|mbc3|mbc4|mbc5|ام بي سي|ام بي سي",
        PackageBrand.OSN to "osn|osnplus|osn plus|او اس ان|اوربت شوتايم",
        PackageBrand.NETFLIX to "netflix|net flix|نتفليكس|نت فليكس|نت غليكس|نتفلكس|نيتفليكس",
        PackageBrand.SHAHID to "shahid|shahid vip|shahidvip|شاهد",
        PackageBrand.ROTANA to "rotana|روتانا",
        PackageBrand.ART to "art|اي ار تي|راديو وتلفزيون العرب",
        PackageBrand.SSC to "ssc|ssc1|ssc2|ssc3|اس اس سي|الرياضيه السعوديه",
        PackageBrand.ABU_DHABI_SPORTS to "abu dhabi sports|ad sports|ابوظبي الرياضيه|ابو ظبي الرياضيه",
        PackageBrand.DUBAI_SPORTS to "dubai sports|دبي الرياضيه",
        PackageBrand.PRIME_VIDEO to "prime video|amazon prime|primevideo|برايم فيديو|امازون برايم"
    ).mapValues { (_, names) -> names.split('|').map(::normalize) }

    fun packageBrand(label: String): PackageBrand? {
        val value = " ${normalize(label)} "
        fun has(vararg names: String) = names.any { " ${normalize(it)} " in value }
        val found = brandAliases.filterValues { names -> names.any { " $it " in value } }.keys.toMutableSet()
        // "MBC Shahid" is a single product, not a mixed package.
        if (PackageBrand.SHAHID in found) found.remove(PackageBrand.MBC)
        // ART as a generic arts category is not the television network.
        if (has("art and culture", "arts", "art culture", "art documentaries", "fine art"))
            found.remove(PackageBrand.ART)
        if (has("bein", "be in", "bein sports", "beinsport", "beinsports", "bein sport",
                "bein entertainment", "bein intartimt", "bein intartiment", "beinentertainment",
                "بي ان", "بي ان سبورت", "بين سبورت", "بين سبورتس", "بي إن سبورتس")) {
            val entertainment = has("entertainment", "intartimt", "intartiment", "entertainments",
                "beinentertainment", "ترفيه", "ترفيهي", "الترفيه", "افلام", "movies")
            val sports = has("sports", "sport", "beinsport", "beinsports", "سبورت", "سبورتس", "رياضه", "رياضيه")
            found.add(if (sports && !entertainment) PackageBrand.BEIN_SPORTS else PackageBrand.BEIN_ENTERTAINMENT)
        }
        return found.singleOrNull()
    }

    enum class CategoryKind { ALL, FAVORITE, RECENT, SPORT, NEWS, QURAN, KIDS, MOVIE, SERIES, GENERAL }
    fun categoryKind(label: String): CategoryKind {
        val value = " ${normalize(label)} "
        fun has(vararg labels: String) = labels.any { " ${normalize(it)} " in value }
        return when {
            has("all", "الجميع", "الكل", "جميع القنوات") -> CategoryKind.ALL
            has("favorite", "favorites", "المفضلة") -> CategoryKind.FAVORITE
            has("recent", "history", "استئناف المشاهدة", "شوهدت مؤخرا", "اكمل المشاهدة") -> CategoryKind.RECENT
            has("quran", "qur", "قرآن", "القرآن", "القران") -> CategoryKind.QURAN
            has("sports", "sport", "رياضة", "الرياضة", "رياضية", "الرياضية") -> CategoryKind.SPORT
            has("news", "اخبار", "الاخبار", "اخبارية", "الاخبارية") -> CategoryKind.NEWS
            has("kids", "children", "cartoon", "اطفال", "الاطفال", "كرتون") -> CategoryKind.KIDS
            has("movie", "movies", "films", "افلام", "الافلام") -> CategoryKind.MOVIE
            has("series", "مسلسلات", "المسلسلات") -> CategoryKind.SERIES
            else -> CategoryKind.GENERAL
        }
    }
}
